package com.tempo.app;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Watches what is on screen and enforces limits, downtime and blocks. */
public class GuardService extends AccessibilityService {

    public static volatile boolean running = false;

    private static final String YT = "com.google.android.youtube";
    private static final String STORE = "com.android.vending";
    private static final String IG = "com.instagram.android";
    private static final String[] REELS_IDS = {
            IG + ":id/clips_viewer_view_pager", IG + ":id/clips_viewer_pager", IG + ":id/clips_video_container"};
    private static final String[] SHORTS_IDS = {
            YT + ":id/reel_recycler", YT + ":id/reel_player_page_container",
            YT + ":id/reel_watch_player"};

    private static final HashMap<String, String[]> URL_IDS = new HashMap<>();
    static {
        String[] chromeLike = {"url_bar"};
        for (String p : new String[]{"com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
                "com.brave.browser", "com.microsoft.emmx", "com.vivaldi.browser", "com.kiwibrowser.browser",
                "org.chromium.chrome"})
            URL_IDS.put(p, chromeLike);
        URL_IDS.put("org.mozilla.firefox", new String[]{"mozac_browser_toolbar_url_view", "url_bar_title"});
        URL_IDS.put("org.mozilla.fenix", new String[]{"mozac_browser_toolbar_url_view"});
        URL_IDS.put("org.mozilla.focus", new String[]{"display_url", "mozac_browser_toolbar_url_view"});
        URL_IDS.put("com.sec.android.app.sbrowser", new String[]{"location_bar_edit_text"});
        URL_IDS.put("com.opera.browser", new String[]{"url_field"});
        URL_IDS.put("com.opera.mini.native", new String[]{"url_field"});
        URL_IDS.put("com.duckduckgo.mobile.android", new String[]{"omnibarTextInput"});
        URL_IDS.put("com.mi.globalbrowser", new String[]{"url"});
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final HashMap<String, Boolean> activityCache = new HashMap<>();

    private Store s;
    private volatile Map<String, Long> today = new HashMap<>();
    private long todayAt = 0;

    private String curPkg;
    private String curHost;
    private long hostSince;
    private String lastBlockKey = "";
    private long lastBlockAt = 0, lastBackAt = 0, lastContent = 0;
    private boolean contentPending = false;
    private BroadcastReceiver pkgReceiver;

    private final Runnable tick = new Runnable() {
        public void run() {
            onTick();
            h.postDelayed(this, 5000);
        }
    };

    private final Runnable contentRun = new Runnable() {
        public void run() {
            contentPending = false;
            lastContent = System.currentTimeMillis();
            if (curPkg != null) contentCheck(curPkg);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        s = Store.get(this);
        running = true;
        ensureChannel(this);
        pkgReceiver = new BroadcastReceiver() {
            public void onReceive(Context c, Intent i) { onPackageAdded(i); }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(pkgReceiver, f, 2 /* RECEIVER_EXPORTED */);
        else registerReceiver(pkgReceiver, f);
        refreshToday();
        h.post(tick);
    }

    @Override
    public void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) { }
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onInterrupt() { }

    // ---------- events ----------

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (s == null || e == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        int type = e.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence cls = e.getClassName();
            if (isActivity(pkg, cls == null ? null : cls.toString()) || Usage.ignored(this).contains(pkg)) {
                if (!pkg.equals(curPkg)) {
                    flushHost();
                    curHost = null;
                    curPkg = pkg;
                }
                evaluate();
            }
            if (pkg.equals(curPkg) || needsContent(pkg)) scheduleContent(pkg, true);
        } else if (pkg.equals(curPkg) || (needsContent(pkg) && curPkg == null)) {
            if (curPkg == null) curPkg = pkg;
            scheduleContent(pkg, false);
        }
    }

    private boolean needsContent(String pkg) {
        return pkg.equals(YT) || pkg.equals(IG) || pkg.equals(STORE) || URL_IDS.containsKey(pkg)
                || (s.tamper && s.pinSet() && isTamperPkg(pkg));
    }

    private void scheduleContent(String pkg, boolean now) {
        if (!needsContent(pkg)) return;
        long t = System.currentTimeMillis();
        if (now || t - lastContent > 450) {
            h.removeCallbacks(contentRun);
            contentPending = false;
            lastContent = t;
            contentCheck(pkg);
        } else if (!contentPending) {
            contentPending = true;
            h.postDelayed(contentRun, 500);
        }
    }

    private boolean isActivity(String pkg, String cls) {
        if (cls == null) return false;
        String k = pkg + "/" + cls;
        Boolean b = activityCache.get(k);
        if (b == null) {
            try {
                getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
                b = true;
            } catch (Exception ex) {
                b = false;
            }
            activityCache.put(k, b);
        }
        return b;
    }

    private void onTick() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) {
            flushHost();
            return;
        }
        flushHost();
        if (System.currentTimeMillis() - todayAt > 15000) refreshToday();
        evaluate();
        if (curPkg != null && URL_IDS.containsKey(curPkg)) contentCheck(curPkg);
    }

    private void refreshToday() {
        todayAt = System.currentTimeMillis();
        try {
            worker.execute(new Runnable() {
                public void run() {
                    final Map<String, Long> m = Usage.today(GuardService.this).apps;
                    checkGoal(m);
                    h.post(new Runnable() {
                        public void run() {
                            today = m;
                            evaluate();
                        }
                    });
                }
            });
        } catch (Exception ignored) { }
    }

    private void evaluate() {
        if (curPkg == null) return;
        Rules.Decision d = Rules.checkApp(this, curPkg, today);
        if (d.block) act(d, false);
        else warn(d);
    }

    // ---------- content: shorts, websites, play store, tamper ----------

    private void contentCheck(String pkg) {
        AccessibilityNodeInfo root;
        try { root = getRootInActiveWindow(); } catch (Exception e) { return; }
        if (root == null || root.getPackageName() == null || !pkg.equals(root.getPackageName().toString())) return;

        if (pkg.equals(YT) && s.shorts && !s.paused() && !s.allowed("shorts") && onFeed(root, SHORTS_IDS, "Shorts")) {
            shortsHit(YT, "YouTube", "Shorts");
            return;
        }
        if (pkg.equals(IG) && s.reels && !s.paused() && !s.allowed("shorts") && onFeed(root, REELS_IDS, "Reels")) {
            shortsHit(IG, "Instagram", "Reels");
            return;
        }

        String[] ids = URL_IDS.get(pkg);
        if (ids != null) {
            String host = readHost(root, pkg, ids);
            if (host != null && !host.equals(curHost)) {
                flushHost();
                curHost = host;
                hostSince = System.currentTimeMillis();
            }
            if (curHost != null) {
                Rules.Decision d = Rules.checkSite(this, curHost, s.siteUsage(Store.today()));
                if (d.block) act(d, true);
                else warn(d);
            }
            return;
        }

        if (pkg.equals(STORE) && !s.storeTerms.isEmpty() && !s.paused()) {
            String hit = storeHit(root);
            if (hit != null && !s.allowed("store:" + hit)) {
                Rules.Decision d = new Rules.Decision();
                d.block = true; d.kind = Rules.K_STORE; d.key = "store:" + hit; d.action = Store.ACT_STRICT;
                d.title = "Installing " + hit + " is blocked";
                d.msg = "You added " + hit + " to your Play Store block list.";
                act(d, false);
            }
            return;
        }

        if (s.tamper && s.pinSet() && isTamperPkg(pkg) && !s.allowed("tamper") && mentionsUs(root, pkg)) {
            Rules.Decision d = new Rules.Decision();
            d.block = true; d.kind = Rules.K_TAMPER; d.key = "tamper"; d.action = Store.ACT_STRICT;
            d.title = "Tempo settings are protected";
            d.msg = "Enter your PIN to change, disable or uninstall Tempo.";
            act(d, false);
        }
    }

    private boolean onFeed(AccessibilityNodeInfo root, String[] feedIds, String tabName) {
        for (String id : feedIds) {
            try {
                List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(id);
                if (l != null) for (AccessibilityNodeInfo n : l) if (n.isVisibleToUser()) return true;
            } catch (Exception ignored) { }
        }
        try {
            List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText(tabName);
            if (l != null) for (AccessibilityNodeInfo n : l) {
                CharSequence cd = n.getContentDescription();
                CharSequence tx = n.getText();
                boolean exact = (cd != null && cd.toString().equals(tabName)) || (tx != null && tx.toString().equals(tabName));
                if (exact && n.isSelected()) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private String readHost(AccessibilityNodeInfo root, String pkg, String[] ids) {
        for (String id : ids) {
            try {
                List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + id);
                if (l == null) continue;
                for (AccessibilityNodeInfo n : l) {
                    if (n.isFocused()) return null; // user is typing
                    CharSequence t = n.getText();
                    if (t != null) {
                        String hst = Rules.host(t.toString());
                        if (hst != null) return hst;
                    }
                }
            } catch (Exception ignored) { }
        }
        return null;
    }

    private List<String> texts(AccessibilityNodeInfo root, int max) {
        ArrayList<String> out = new ArrayList<>();
        ArrayDeque<AccessibilityNodeInfo> q = new ArrayDeque<>();
        q.add(root);
        int seen = 0;
        while (!q.isEmpty() && seen < max) {
            AccessibilityNodeInfo n = q.poll();
            seen++;
            if (n == null) continue;
            CharSequence t = n.getText();
            if (t != null && t.length() > 0) out.add(t.toString());
            CharSequence cd = n.getContentDescription();
            if (cd != null && cd.length() > 0) out.add(cd.toString());
            for (int i = 0; i < n.getChildCount(); i++) {
                try { q.add(n.getChild(i)); } catch (Exception ignored) { }
            }
        }
        return out;
    }

    private static final String[] INSTALL_WORDS = {"install", "installer", "instalar", "installieren", "installa",
            "update", "pre-register", "get"};

    private String storeHit(AccessibilityNodeInfo root) {
        List<String> t = texts(root, 600);
        boolean hasButton = false;
        for (String x : t) {
            String l = x.trim().toLowerCase();
            for (String w : INSTALL_WORDS) if (l.equals(w)) { hasButton = true; break; }
            if (hasButton) break;
        }
        if (!hasButton) return null;
        for (String x : t) {
            String l = x.trim().toLowerCase();
            for (String term : s.storeTerms) {
                String tl = term.toLowerCase();
                if (l.equals(tl) || l.startsWith(tl + " ") || l.startsWith(tl + ":") || l.startsWith(tl + ",")
                        || l.startsWith(tl + "-") || l.startsWith(tl + " -") || l.startsWith(tl + " –"))
                    return term;
            }
        }
        return null;
    }

    private static boolean isTamperPkg(String pkg) {
        return pkg.equals("com.android.settings") || pkg.contains("packageinstaller")
                || pkg.equals("com.google.android.permissioncontroller");
    }

    private boolean mentionsUs(AccessibilityNodeInfo root, String pkg) {
        String name = getString(R.string.app_name);
        boolean installer = pkg.contains("packageinstaller");
        for (String x : texts(root, 500)) {
            String t = x.trim();
            if (t.equals(name)) return true;
            if (installer && t.contains(name)) return true;
        }
        return false;
    }

    // ---------- site time ----------

    private void flushHost() {
        long now = System.currentTimeMillis();
        if (curHost != null && hostSince > 0) {
            long d = Math.min(now - hostSince, 12000);
            if (d > 0) s.addSiteUsage(curHost, d);
        }
        hostSince = now;
    }

    // ---------- actions ----------

    private void act(Rules.Decision d, boolean site) {
        long now = System.currentTimeMillis();
        if (d.key.equals(lastBlockKey) && now - lastBlockAt < 2500) return;
        lastBlockKey = d.key;
        lastBlockAt = now;

        if (d.action == Store.ACT_NOTIFY) {
            if (s.firstToday("n:" + d.key)) notify(this, d.key, d.title, "Limit reached — you chose to be notified only.");
            return;
        }
        if (d.action == Store.ACT_HOME) {
            if (site) performGlobalAction(GLOBAL_ACTION_BACK);
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, d.title, Toast.LENGTH_LONG).show();
            return;
        }
        // Show the block screen straight over the app. (Pressing Home first could cover it.)
        if (d.kind == Rules.K_STORE || site) performGlobalAction(GLOBAL_ACTION_BACK);

        launchBlock(d, site);
    }

    /** Shorts/Reels opened: show Mochi's warning over the app, then close the app behind it. */
    private void shortsHit(final String pkg, String app, String feed) {
        long t = System.currentTimeMillis();
        if (t - lastBackAt < 3000) return;
        lastBackAt = t;
        int n = s.dodge();
        Rules.Decision d = new Rules.Decision();
        d.block = true; d.kind = Rules.K_SHORTS; d.key = "shorts"; d.action = Store.ACT_STRICT; d.target = pkg;
        d.title = "No " + feed + "!";
        d.msg = feed + " are designed to keep you swiping, and every swipe makes it harder to stop. "
                + "I closed " + app + " so you stay in control, not the feed."
                + (n > 1 ? "\n\nYou've dodged " + feed + " " + n + " times today. Proud of you!" : "");
        launchBlock(d, false);
        h.postDelayed(new Runnable() {
            public void run() {
                try {
                    android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    am.killBackgroundProcesses(pkg);
                } catch (Exception ignored) { }
            }
        }, 2000);
    }

    private void launchBlock(Rules.Decision d, boolean site) {
        Intent i = new Intent(this, BlockActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("kind", d.kind);
        i.putExtra("key", d.key);
        i.putExtra("title", d.title);
        i.putExtra("msg", d.msg);
        i.putExtra("action", d.action);
        i.putExtra("target", d.target);
        i.putExtra("site", site);
        try { startActivity(i); } catch (Exception ignored) { }
    }

    /** One notification a day when screen time goes over the daily goal. */
    private void checkGoal(Map<String, Long> m) {
        if (s.goalMin <= 0) return;
        long t = 0;
        for (Long v : m.values()) t += v;
        long goal = s.goalMin * 60000L;
        if (s.warn5 && t >= goal - 15 * 60000L && t < goal && s.firstToday("goal15"))
            notify(this, "goal15", "15 minutes left", "You're close to your daily goal of " + Usage.fmtMin(s.goalMin) + ".");
        if (t >= goal && s.firstToday("goal"))
            notify(this, "goal", "Over your daily goal", "You've passed " + Usage.fmtMin(s.goalMin) + " of screen time today.");
    }

    private void warn(Rules.Decision d) {
        if (!s.warn5 || d.remainingMs > 5 * 60000L || d.remainingMs <= 0 || d.remainingKey.isEmpty()) return;
        if (s.firstToday("w:" + d.remainingKey))
            notify(this, "w:" + d.remainingKey, "5 minutes left",
                    "Your daily limit for " + d.remainingLabel + " is almost up.");
    }

    private void onPackageAdded(Intent i) {
        Uri u = i.getData();
        if (u == null || i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
        String pkg = u.getSchemeSpecificPart();
        String label = Usage.label(this, pkg).toLowerCase();
        for (String term : s.storeTerms) {
            String t = term.toLowerCase();
            if (label.equals(t) || label.startsWith(t + " ") || label.startsWith(t + ":")) {
                s.blockedApps.add(pkg);
                s.save();
                notify(this, "inst:" + pkg, Usage.label(this, pkg) + " was blocked",
                        "It's on your install block list, so Tempo blocked it.");
                return;
            }
        }
    }

    // ---------- notifications ----------

    public static void ensureChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel("alerts") == null) {
            NotificationChannel ch = new NotificationChannel("alerts", "Limit alerts", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Warnings before a limit and when one is reached");
            nm.createNotificationChannel(ch);
        }
    }

    public static void notify(Context c, String key, String title, String text) {
        try {
            ensureChannel(c);
            NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
            PendingIntent pi = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(c, "alerts")
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setColor(0xFF0F9488)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify(key.hashCode(), n);
        } catch (Exception ignored) { }
    }
}
