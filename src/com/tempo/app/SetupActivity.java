package com.tempo.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** One-time guided setup: walks through each permission, one tap each, and ticks them off. */
public class SetupActivity extends Activity {

    public static boolean done(Context c) {
        return c.getSharedPreferences("ui", 0).getBoolean("setupDone", false);
    }

    private static void markDone(Context c) {
        c.getSharedPreferences("ui", 0).edit().putBoolean("setupDone", true).apply();
    }

    public static boolean hasOverlay(Context c) { return Settings.canDrawOverlays(c); }

    public static boolean hasBattery(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    /** How many of the five permissions are granted. */
    public static int grantedCount(Context c) {
        int n = 0;
        if (Usage.hasUsageAccess(c)) n++;
        if (hasOverlay(c)) n++;
        if (Usage.hasAccessibility(c)) n++;
        if (Usage.hasNotifications(c)) n++;
        if (hasBattery(c)) n++;
        return n;
    }

    private LinearLayout list;
    private TextView cta;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Ui.window(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] r) { build(); }

    private void build() {
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.addView(new Widgets.Backdrop(this), new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout root = Ui.col(this);
        frame.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));

        ScrollView sv = new ScrollView(this);
        LinearLayout c = Ui.col(this);
        c.setPadding(Ui.dp(20), Ui.dp(28), Ui.dp(20), Ui.dp(16));
        sv.addView(c);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout hero = Ui.row(this);
        hero.setGravity(Gravity.BOTTOM);
        android.widget.FrameLayout catBox = new android.widget.FrameLayout(this);
        catBox.setBackground(Ui.glass(20));
        catBox.setPadding(Ui.dp(10), Ui.dp(10), Ui.dp(10), Ui.dp(10));
        catBox.addView(new Widgets.Cat(this, Widgets.Cat.HAPPY), new android.widget.FrameLayout.LayoutParams(-1, -1));
        hero.addView(catBox, Ui.lp(Ui.dp(96), Ui.dp(88)));
        TextView hi = Ui.text(this, "Hi, I'm Mochi!", 14, Ui.TEXT, true);
        hi.setBackground(Ui.glass(16));
        hi.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
        LinearLayout.LayoutParams hp0 = Ui.lp(-2, -2);
        hp0.setMargins(Ui.dp(8), 0, 0, Ui.dp(50));
        hero.addView(hi, hp0);
        c.addView(hero);
        TextView t = Ui.dots(this, "SET UP TEMPO", 32, Ui.TEXT, true);
        t.setPadding(0, Ui.dp(18), 0, Ui.dp(8));
        c.addView(t);
        c.addView(Ui.text(this, "Tap each step and switch Tempo on. Android opens the right page, and I'll wait right here. Everything stays on your phone.", 15, Ui.SUB, false));

        int n = grantedCount(this);
        TextView prog = Ui.dots(this, n + " OF 5 DONE", 14, Ui.TEXT, false);
        prog.setPadding(0, Ui.dp(18), 0, Ui.dp(8));
        c.addView(prog);
        Widgets.Line bar = new Widgets.Line(this, n / 5f, Ui.ACCENT);
        c.addView(bar, Ui.margins(0, 0, 0, 16));
        bar.getLayoutParams().height = Ui.dp(6);

        list = Ui.listCard(this);
        c.addView(list);

        final String pkg = getPackageName();
        addStep(1, "Usage access", "Required", "Measures how long you spend in each app, for limits and reports. Find Tempo in the list and switch it on.",
                Usage.hasUsageAccess(this), new Runnable() {
                    public void run() {
                        open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + pkg)),
                                new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    }
                });
        addStep(2, "Display over other apps", "Recommended", "Lets the block screen appear instantly over the app or website you're using.",
                hasOverlay(this), new Runnable() {
                    public void run() {
                        open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + pkg)),
                                new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
                    }
                });
        boolean acc = Usage.hasAccessibility(this);
        addStep(3, "Accessibility", "Required", "Lets Tempo see which app or website is on screen, so it can block apps, track websites and block Shorts. Open Installed (or Downloaded) apps → Tempo → On.",
                acc, new Runnable() {
                    public void run() { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), null); }
                });
        if ((!acc || !hasOverlay(this) || !Usage.hasUsageAccess(this)) && Build.VERSION.SDK_INT >= 33) {
            LinearLayout help = Ui.col(this);
            help.setBackground(Ui.glass(16));
            help.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
            help.addView(Ui.text(this, "Says \"denied\" or greyed out?", 14, Ui.TEXT, true));
            TextView ht = Ui.text(this, "Android blocks some permissions for apps installed from an APK file. Try the switch once so Android shows the warning, then open App info, tap ⋮ in the top right and choose Allow restricted settings. Come back and tap Allow again.", 13, Ui.SUB, false);
            ht.setPadding(0, Ui.dp(4), 0, Ui.dp(8));
            help.addView(ht);
            TextView ai = Ui.text(this, "OPEN APP INFO  >", 13, Ui.RED, true);
            ai.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)), null);
                }
            });
            help.addView(ai);
            LinearLayout.LayoutParams hp = Ui.margins(18, 0, 18, 12);
            list.addView(help, hp);
        }
        addStep(4, "Notifications", "Recommended", "For a heads-up 5 minutes before a limit, and alerts when one is reached.",
                Usage.hasNotifications(this), new Runnable() {
                    public void run() {
                        if (Build.VERSION.SDK_INT >= 33)
                            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                    }
                });
        addStep(5, "Run in the background", "Recommended", "Stops Android's battery saver from switching the blocker off. Choose Allow.",
                hasBattery(this), new Runnable() {
                    public void run() {
                        open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + pkg)),
                                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    }
                });

        // bottom bar
        LinearLayout bottom = Ui.col(this);
        bottom.setPadding(Ui.dp(20), Ui.dp(10), Ui.dp(20), Ui.dp(20));
        boolean required = Usage.hasUsageAccess(this) && acc;
        cta = Ui.button(this, n == 5 ? "All set, start using Tempo" : required ? "Continue" : "Finish the required steps",
                required, new View.OnClickListener() {
                    public void onClick(View v) {
                        if (!Usage.hasUsageAccess(SetupActivity.this) || !Usage.hasAccessibility(SetupActivity.this)) {
                            Ui.toast(SetupActivity.this, "Steps 1 and 3 are needed for limits to work");
                            return;
                        }
                        finishSetup();
                    }
                });
        bottom.addView(cta);
        TextView skip = Ui.text(this, "Skip for now", 14, Ui.SUB, false);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(0, Ui.dp(14), 0, 0);
        skip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finishSetup(); }
        });
        bottom.addView(skip);
        root.addView(bottom);
        setContentView(frame);
    }

    private void addStep(int num, String title, String tag, String why, boolean ok, final Runnable go) {
        if (list.getChildCount() > 0) list.addView(Ui.divider(this, 60));
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.TOP);
        r.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(16), Ui.dp(16));
        TextView badge = Ui.dots(this, ok ? "" : String.valueOf(num), 15, Ui.TEXT, false);
        badge.setGravity(Gravity.CENTER);
        if (ok) badge.setForeground(new android.graphics.drawable.InsetDrawable(
                new Widgets.Glyph(Widgets.Glyph.CHECK, 0xFFFFFFFF, 0, 18), Ui.dp(7)));
        badge.setBackground(ok ? Ui.rounded(Ui.RED, 15) : Ui.glass(15));
        LinearLayout.LayoutParams bp = Ui.lp(Ui.dp(30), Ui.dp(30));
        bp.setMargins(0, 0, Ui.dp(14), 0);
        r.addView(badge, bp);

        LinearLayout tx = Ui.col(this);
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, title, 16, Ui.TEXT, true));
        TextView tg = Ui.dots(this, (ok ? "Done" : tag).toUpperCase(), 12, ok ? Ui.SUB : ("Required".equals(tag) ? Ui.RED : Ui.SUB), false);
        tg.setPadding(Ui.dp(8), 0, 0, 0);
        head.addView(tg);
        tx.addView(head);
        TextView w = Ui.text(this, why, 13, Ui.SUB, false);
        w.setPadding(0, Ui.dp(3), 0, 0);
        w.setLineSpacing(0, 1.1f);
        tx.addView(w);
        r.addView(tx, Ui.weight(1));

        if (!ok) {
            TextView b = Ui.button(this, "Allow", true, new View.OnClickListener() {
                public void onClick(View v) { go.run(); }
            });
            b.setTextSize(14);
            b.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(10), 0, 0, 0);
            r.addView(b, lp);
            r.setBackground(Ui.pressable(Ui.CARD, 0));
            r.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { go.run(); }
            });
        }
        list.addView(r);
    }

    private void open(Intent first, Intent fallback) {
        try { startActivity(first); return; } catch (Exception ignored) { }
        try { if (fallback != null) { startActivity(fallback); return; } } catch (Exception ignored) { }
        try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { }
    }

    private void finishSetup() {
        markDone(this);
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    @Override
    public void onBackPressed() { finishSetup(); }
}
