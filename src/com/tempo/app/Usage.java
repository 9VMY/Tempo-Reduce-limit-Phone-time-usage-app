package com.tempo.app;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Screen time maths (from Android's usage events) plus app labels, icons and categories. */
public class Usage {

    public static final long DAY = 86400000L;

    public static class DayStats {
        public final HashMap<String, Long> apps = new HashMap<>();
        public int unlocks;
        public long[] hours = new long[24];

        public long total() {
            long t = 0;
            for (Long v : apps.values()) t += v;
            return t;
        }

        public void add(DayStats o) {
            for (Map.Entry<String, Long> e : o.apps.entrySet()) {
                Long v = apps.get(e.getKey());
                apps.put(e.getKey(), (v == null ? 0 : v) + e.getValue());
            }
            unlocks += o.unlocks;
        }
    }

    // ---------- permissions ----------

    public static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int mode;
            if (Build.VERSION.SDK_INT >= 29)
                mode = ao.unsafeCheckOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
            else
                mode = ao.checkOpNoThrow("android:get_usage_stats", Process.myUid(), c.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    public static boolean hasAccessibility(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    public static boolean hasNotifications(Context c) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    // ---------- time helpers ----------

    public static long dayStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Start of a Monday-based week; offset 0 = this week, -1 = last week. */
    public static long weekStart(int offset) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayStart(System.currentTimeMillis()));
        int idx = Store.dayIndex(c);
        c.add(Calendar.DAY_OF_YEAR, -idx + offset * 7);
        return c.getTimeInMillis();
    }

    public static long addDays(long dayStart, int n) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayStart);
        c.add(Calendar.DAY_OF_YEAR, n);
        return c.getTimeInMillis();
    }

    // ---------- ignored packages ----------

    private static Set<String> ignoredCache;
    private static long ignoredAt;

    public static synchronized Set<String> ignored(Context c) {
        if (ignoredCache != null && System.currentTimeMillis() - ignoredAt < 60000) return ignoredCache;
        HashSet<String> s = new HashSet<>();
        s.add(c.getPackageName());
        s.add("com.android.systemui");
        s.add("android");
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo ri : c.getPackageManager().queryIntentActivities(i, 0))
                s.add(ri.activityInfo.packageName);
        } catch (Exception ignored) { }
        ignoredCache = s;
        ignoredAt = System.currentTimeMillis();
        return s;
    }

    public static String launcherPackage(Context c) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = c.getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) return ri.activityInfo.packageName;
        } catch (Exception ignored) { }
        return "";
    }

    // ---------- computing usage ----------

    /** Foreground time per app between start and end, from raw usage events. */
    public static DayStats compute(Context c, long start, long end) {
        return compute(c, start, end, true);
    }

    /**
     * @param fallback when no events are found for a past window, use Android's whole-day buckets instead.
     *                 Must be false for partial-day windows ("by now yesterday"), since buckets cover the full day.
     */
    public static DayStats compute(Context c, long start, long end, boolean fallback) {
        DayStats ds = new DayStats();
        if (!hasUsageAccess(c)) return ds;
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        Set<String> ign = ignored(c);
        long now = System.currentTimeMillis();
        long stop = Math.min(end, now);
        HashMap<String, Long> open = new HashMap<>();
        HashMap<String, String> openCls = new HashMap<>();   // activity that opened each session
        HashSet<String> seen = new HashSet<>();
        try {
            UsageEvents ev = usm.queryEvents(start, stop);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                int type = e.getEventType();
                String p = e.getPackageName();
                String cls = e.getClassName();
                long t = e.getTimeStamp();
                if (type == 1) { // ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
                    // only one app is in the foreground at a time: close the others
                    for (Iterator<Map.Entry<String, Long>> it = open.entrySet().iterator(); it.hasNext(); ) {
                        Map.Entry<String, Long> o = it.next();
                        if (!o.getKey().equals(p)) { add(ds, o.getKey(), o.getValue(), t, ign); it.remove(); openCls.remove(o.getKey()); }
                    }
                    if (!open.containsKey(p)) open.put(p, t);
                    openCls.put(p, cls);
                    seen.add(p);
                } else if (type == 2 || type == 23) { // ACTIVITY_PAUSED / ACTIVITY_STOPPED
                    // A screen of the same app that was left earlier can report STOPPED after the new
                    // screen resumed. Only end the session if this event is for the screen that's showing.
                    String oc = openCls.get(p);
                    if (open.containsKey(p) && oc != null && cls != null && !oc.equals(cls)) { seen.add(p); continue; }
                    Long st = open.remove(p);
                    openCls.remove(p);
                    if (st != null) add(ds, p, st, t, ign);
                    else if (!seen.contains(p) && type == 2) add(ds, p, start, t, ign); // session began before window
                    seen.add(p);
                } else if (type == 16 || type == 26) { // SCREEN_NON_INTERACTIVE / DEVICE_SHUTDOWN
                    for (Map.Entry<String, Long> o : open.entrySet()) add(ds, o.getKey(), o.getValue(), t, ign);
                    open.clear();
                    openCls.clear();
                } else if (type == 18) { // KEYGUARD_HIDDEN = unlock
                    ds.unlocks++;
                }
            }
        } catch (Exception ignored) { }
        for (Map.Entry<String, Long> o : open.entrySet()) add(ds, o.getKey(), o.getValue(), stop, ign);

        if (fallback && ds.apps.isEmpty() && end < now) {
            // events no longer kept for this day: fall back to daily buckets
            try {
                List<UsageStats> l = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end);
                if (l != null) for (UsageStats u : l) {
                    if (u.getFirstTimeStamp() < start - DAY / 2 || u.getFirstTimeStamp() >= end) continue;
                    long v = u.getTotalTimeInForeground();
                    if (v <= 0 || ign.contains(u.getPackageName())) continue;
                    Long cur = ds.apps.get(u.getPackageName());
                    ds.apps.put(u.getPackageName(), (cur == null ? 0 : cur) + v);
                }
            } catch (Exception ignored) { }
        }
        return ds;
    }

    private static void add(DayStats ds, String p, long from, long to, Set<String> ign) {
        if (to <= from || ign.contains(p)) return;
        Long v = ds.apps.get(p);
        ds.apps.put(p, (v == null ? 0 : v) + (to - from));
        // split across hours
        Calendar c = Calendar.getInstance();
        long t = from;
        while (t < to) {
            c.setTimeInMillis(t);
            int h = c.get(Calendar.HOUR_OF_DAY);
            c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.HOUR_OF_DAY, 1);
            long next = Math.min(c.getTimeInMillis(), to);
            ds.hours[h] += next - t;
            t = next;
        }
    }

    /** One calendar day. Past days are cached once computed (hours are not cached). */
    public static DayStats day(Context c, long dayStart, boolean needHours) {
        long end = addDays(dayStart, 1);
        boolean past = end <= System.currentTimeMillis();
        Store s = Store.get(c);
        String key = Store.dayKey(dayStart);
        if (past && !needHours) {
            JSONObject o = s.histGet(key);
            if (o != null) {
                DayStats ds = new DayStats();
                for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                    String k = it.next();
                    if (k.equals("_unlocks")) ds.unlocks = o.optInt(k);
                    else ds.apps.put(k, o.optLong(k));
                }
                return ds;
            }
        }
        DayStats ds = compute(c, dayStart, end);
        if (past && !ds.apps.isEmpty()) {
            try {
                JSONObject o = new JSONObject();
                for (Map.Entry<String, Long> e : ds.apps.entrySet()) o.put(e.getKey(), (long) e.getValue());
                o.put("_unlocks", ds.unlocks);
                s.histPut(key, o);
            } catch (Exception ignored) { }
        }
        return ds;
    }

    public static DayStats today(Context c) {
        return compute(c, dayStart(System.currentTimeMillis()), System.currentTimeMillis() + 1000);
    }

    /**
     * Screen time on the day before dayStart, up to the same clock time as now.
     * Uses calendar maths so it stays right across clock changes, and never falls back to whole-day totals.
     */
    public static DayStats sameTimeDayBefore(Context c, long dayStart) {
        long now = System.currentTimeMillis();
        Calendar n = Calendar.getInstance();
        n.setTimeInMillis(now);
        Calendar y = Calendar.getInstance();
        y.setTimeInMillis(addDays(dayStart, -1));
        y.set(Calendar.HOUR_OF_DAY, n.get(Calendar.HOUR_OF_DAY));
        y.set(Calendar.MINUTE, n.get(Calendar.MINUTE));
        y.set(Calendar.SECOND, n.get(Calendar.SECOND));
        long y0 = addDays(dayStart, -1);
        return compute(c, y0, Math.min(y.getTimeInMillis(), dayStart), false);
    }

    /** "+12%" style change, or "–" when there's nothing to compare with. */
    public static String trend(long now, long before) {
        if (before < 60000) return "–";
        long pct = Math.round((now - before) * 100.0 / before);
        if (pct == 0) return "0%";
        return (pct > 0 ? "+" : "-") + Math.abs(pct) + "%";
    }

    /** Average daily screen time for the 7 days starting at weekStart (days in the future are excluded). */
    public static long weekAverage(Context c, long weekStart) {
        long total = 0;
        int days = 0;
        long now = System.currentTimeMillis();
        for (int i = 0; i < 7; i++) {
            long d = addDays(weekStart, i);
            if (d > now) break;
            total += day(c, d, false).total();
            days++;
        }
        return days == 0 ? 0 : total / days;
    }

    /** The daily screen time goal in ms, or 0 when no goal is set. */
    public static long dailyGoal(Context c) {
        return Store.get(c).goalMin * 60000L;
    }

    // ---------- app info ----------

    private static final HashMap<String, String> labels = new HashMap<>();
    private static final HashMap<String, Drawable> icons = new HashMap<>();

    public static synchronized String label(Context c, String pkg) {
        String l = labels.get(pkg);
        if (l != null) return l;
        try {
            PackageManager pm = c.getPackageManager();
            l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            l = pkg;
        }
        labels.put(pkg, l);
        return l;
    }

    public static synchronized Drawable icon(Context c, String pkg) {
        if (icons.containsKey(pkg)) return icons.get(pkg);
        Drawable d = null;
        try { d = c.getPackageManager().getApplicationIcon(pkg); } catch (Exception ignored) { }
        icons.put(pkg, d);
        return d;
    }

    public static boolean installed(Context c, String pkg) {
        try { c.getPackageManager().getApplicationInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }

    /** Apps with a launcher icon, sorted by name. */
    public static List<String> launchable(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        HashSet<String> set = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(i, 0)) set.add(ri.activityInfo.packageName);
        set.remove(c.getPackageName());
        final ArrayList<String> out = new ArrayList<>(set);
        final Context ctx = c;
        for (String p : out) label(ctx, p);
        Collections.sort(out, new Comparator<String>() {
            public int compare(String a, String b) {
                return label(ctx, a).compareToIgnoreCase(label(ctx, b));
            }
        });
        return out;
    }

    private static final String[][] KNOWN = {
            {"com.instagram.", "Social"}, {"com.facebook.katana", "Social"}, {"com.facebook.orca", "Social"},
            {"com.zhiliaoapp.musically", "Social"}, {"com.ss.android.ugc", "Social"}, {"com.snapchat.", "Social"},
            {"com.twitter.", "Social"}, {"com.reddit.", "Social"}, {"com.pinterest", "Social"},
            {"com.linkedin.", "Social"}, {"com.tumblr", "Social"}, {"org.telegram.", "Social"},
            {"com.whatsapp", "Social"}, {"com.discord", "Social"}, {"com.bereal.", "Social"},
            {"com.instagram.barcelona", "Social"}, {"com.bsky.", "Social"}, {"xyz.blueskyweb.", "Social"},
            {"com.google.android.youtube", "Entertainment"}, {"com.netflix.", "Entertainment"},
            {"com.spotify.", "Entertainment"}, {"tv.twitch.", "Entertainment"}, {"com.disney.", "Entertainment"},
            {"com.amazon.avod", "Entertainment"}, {"com.hbo.", "Entertainment"}, {"com.wbd.", "Entertainment"},
            {"bbc.iplayer", "Entertainment"}, {"com.google.android.apps.youtube.music", "Entertainment"},
            {"com.roblox.", "Games"}, {"com.supercell.", "Games"}, {"com.king.", "Games"},
            {"com.epicgames.", "Games"}, {"com.mojang.", "Games"}, {"com.miHoYo.", "Games"},
            {"com.google.android.apps.magazines", "News"}, {"bbc.mobile.news", "News"}, {"com.guardian", "News"},
    };

    public static String category(Context c, String pkg) {
        Store s = Store.get(c);
        String o = s.catOverride.get(pkg);
        if (o != null) return o;
        synchronized (catCache) {
            String cached = catCache.get(pkg);
            if (cached != null) return cached;
        }
        String r = baseCategory(c, pkg);
        synchronized (catCache) { catCache.put(pkg, r); }
        return r;
    }

    private static final HashMap<String, String> catCache = new HashMap<>();

    private static String baseCategory(Context c, String pkg) {
        for (String[] k : KNOWN) if (pkg.startsWith(k[0])) return k[1];
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            switch (ai.category) {
                case ApplicationInfo.CATEGORY_GAME: return "Games";
                case ApplicationInfo.CATEGORY_AUDIO:
                case ApplicationInfo.CATEGORY_VIDEO: return "Entertainment";
                case ApplicationInfo.CATEGORY_SOCIAL: return "Social";
                case ApplicationInfo.CATEGORY_NEWS: return "News";
                case ApplicationInfo.CATEGORY_PRODUCTIVITY: return "Productivity";
            }
            if ((ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return "Games";
        } catch (Exception ignored) { }
        return "Other";
    }

    /** Sort a usage map by time, descending. */
    public static List<Map.Entry<String, Long>> sorted(Map<String, Long> m) {
        ArrayList<Map.Entry<String, Long>> l = new ArrayList<>(m.entrySet());
        Collections.sort(l, new Comparator<Map.Entry<String, Long>>() {
            public int compare(Map.Entry<String, Long> a, Map.Entry<String, Long> b) {
                return Long.compare(b.getValue(), a.getValue());
            }
        });
        return l;
    }

    public static HashMap<String, Long> byCategory(Context c, Map<String, Long> apps) {
        HashMap<String, Long> m = new HashMap<>();
        for (Map.Entry<String, Long> e : apps.entrySet()) {
            String cat = category(c, e.getKey());
            Long v = m.get(cat);
            m.put(cat, (v == null ? 0 : v) + e.getValue());
        }
        return m;
    }

    public static String fmt(long ms) {
        long m = ms / 60000;
        if (m < 1) return ms > 0 ? "<1m" : "0m";
        long h = m / 60;
        m %= 60;
        if (h == 0) return m + "m";
        return h + "h " + (m < 10 ? "0" : "") + m + "m";
    }

    public static String fmtMin(int min) {
        if (min < 0) return "No limit";
        if (min == 0) return "Blocked";
        return fmt(min * 60000L);
    }
}
