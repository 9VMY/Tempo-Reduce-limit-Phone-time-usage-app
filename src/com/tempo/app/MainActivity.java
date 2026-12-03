package com.tempo.app;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private Store s;
    private FrameLayout content;
    private Widgets.NavBar nav;
    private Widgets.Icon[] navIcons;
    private TextView[] navLabels;
    private Widgets.ScrollRail rail;
    private Widgets.Rig rig;
    private int tab = 0;
    private int reportMode = 0, dayOffset = 0, weekOffset = 0;
    private int gen = 0;
    private ScrollView scroll;
    private final HashSet<String> openCats = new HashSet<>();
    private static HashMap<String, List<String>> catApps;
    private static long catAppsAt = 0;

    private static final String[] TABS = {"Home", "Reports", "Limits", "Blocks", "Settings"};
    private static final String[] POPULAR = {"TikTok", "Instagram", "Snapchat", "Facebook", "Roblox", "Reddit", "X", "Discord"};

    // ---------- lifecycle ----------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        s = Store.get(this);
        Ui.window(this);
        FrameLayout root = new FrameLayout(this);
        root.addView(new Widgets.Backdrop(this), new FrameLayout.LayoutParams(-1, -1));
        content = new FrameLayout(this);
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        rail = new Widgets.ScrollRail(this);
        rail.setAlpha(0);
        root.addView(rail, new FrameLayout.LayoutParams(Ui.dp(10), -1, Gravity.END));
        nav = new Widgets.NavBar(this);
        nav.setBackground(Ui.frosted(30));
        nav.setPadding(Ui.dp(6), 0, Ui.dp(6), 0);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-1, Ui.dp(72), Gravity.BOTTOM);
        np.setMargins(Ui.dp(14), 0, Ui.dp(14), Ui.dp(12));
        root.addView(nav, np);
        nav.setElevation(Ui.dp(12));
        nav.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        buildNav();
        setContentView(root);
        GuardService.ensureChannel(this);
        if (!SetupActivity.done(this)) startActivity(new Intent(this, SetupActivity.class));
    }

    private boolean firstResume = true;

    @Override
    protected void onResume() {
        super.onResume();
        render(false, 0, firstResume);
        firstResume = false;
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] r) { refresh(); }

    @Override
    public void onBackPressed() {
        if (tab != 0) go(0); else super.onBackPressed();
    }

    // ---------- navigation ----------

    private void buildNav() {
        nav.removeAllViews();
        navIcons = new Widgets.Icon[TABS.length];
        navLabels = new TextView[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(0, Ui.dp(17), 0, 0);
            item.setBackground(Ui.pressable(Ui.CARD, 26));
            Widgets.Icon ic = new Widgets.Icon(this, i);
            navIcons[i] = ic;
            item.addView(ic, Ui.lp(Ui.dp(20), Ui.dp(20)));
            TextView t = Ui.dots(this, TABS[i].toUpperCase(), 11, Ui.SUB, false);
            t.setSingleLine(true);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 11);
            navLabels[i] = t;
            LinearLayout.LayoutParams tp = Ui.lp(-1, Ui.dp(16));
            tp.setMargins(0, Ui.dp(6), 0, 0);
            item.addView(t, tp);
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { if (tab != idx) go(idx); }
            });
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        paintNav();
        nav.setActive(tab, false);
    }

    private void paintNav() {
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == tab;
            navIcons[i].color = on ? Ui.TEXT : Ui.SUB;
            navIcons[i].glow = on;
            navIcons[i].invalidate();
            navLabels[i].setTextColor(on ? Ui.TEXT : Ui.SUB);
        }
    }

    /** Switch tab: the carriage slides across and the new page's panels slide in from that side. */
    private void go(int idx) {
        int dir = idx > tab ? 1 : -1;
        tab = idx;
        nav.setActive(idx, true);
        render(false, dir, true);
    }

    /** Rebuilds the current tab. keepScroll keeps the scroll position after an edit. */
    private void render(boolean keepScroll, int dir, boolean animate) {
        gen++;
        final int y = keepScroll && scroll != null ? scroll.getScrollY() : 0;
        paintNav();
        content.removeAllViews();
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rig = new Widgets.Rig(this);
        rig.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(112));
        scroll.addView(rig);
        content.addView(scroll);
        LinearLayout c = rig;
        switch (tab) {
            case 0: home(c); break;
            case 1: reports(c); break;
            case 2: limits(c); break;
            case 3: blocks(c); break;
            default: settings(c); break;
        }
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int x, int sy, int ox, int oy) { onScrolled(sy); }
        });
        scroll.post(new Runnable() {
            public void run() {
                scroll.scrollTo(0, y);
                onScrolled(scroll.getScrollY());
            }
        });
        if (animate) rig.enter(dir);
    }

    private void onScrolled(int y) {
        if (rig == null) return;
        rig.setScroll(y);
        int range = rig.getHeight() - scroll.getHeight();
        rail.set(range <= 0 ? 0 : y / (float) range, range > Ui.dp(40));
    }

    private void refresh() { render(true, 0, false); }

    // ---------- background work ----------

    private interface Job<T> { T bg(); void ui(T r); }

    private <T> void async(final Job<T> j) {
        final int g = gen;
        new Thread(new Runnable() {
            public void run() {
                final T r = j.bg();
                runOnUiThread(new Runnable() {
                    public void run() { if (g == gen && !isFinishing()) j.ui(r); }
                });
            }
        }).start();
    }

    // ---------- shared bits ----------

    private String limitDesc(Store.Limit l) {
        if (l.wd == l.we) return "Every day · " + Usage.fmtMin(l.wd);
        return "Weekdays " + Usage.fmtMin(l.wd) + " · Weekends " + Usage.fmtMin(l.we);
    }

    private String actionSuffix(Store.Limit l) {
        return l.action == Store.ACT_DEFAULT ? "" : " · " + Store.ACTION_SHORT[l.action];
    }

    private boolean locked() {
        return s.pinSet() && s.pinChanges && System.currentTimeMillis() > Ui.unlockedUntil;
    }

    private interface Setter { void set(boolean on); }

    private CompoundButton.OnCheckedChangeListener guardedToggle(final Setter setter) {
        return new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(final CompoundButton b, final boolean isOn) {
                if (locked()) {
                    b.setOnCheckedChangeListener(null);
                    b.setChecked(!isOn);
                    b.setOnCheckedChangeListener(this);
                    Ui.askPin(MainActivity.this, "Your settings are PIN protected.", new Runnable() {
                        public void run() { setter.set(isOn); s.save(); refresh(); }
                    });
                } else {
                    setter.set(isOn);
                    s.save();
                }
            }
        };
    }

    /** A switch row whose change is PIN-guarded. */
    private View gSwitch(String title, String sub, boolean on, final Setter setter) {
        return Ui.switchRow(this, title, sub, on, guardedToggle(setter));
    }

    private void guard(Runnable r) { Ui.guard(this, r); }

    private View.OnClickListener guarded(final Runnable r) {
        return new View.OnClickListener() {
            public void onClick(View v) { guard(r); }
        };
    }

    private TextView note(String t) {
        TextView n = Ui.text(this, t, 13, Ui.SUB, false);
        n.setPadding(Ui.dp(6), 0, Ui.dp(6), Ui.dp(6));
        n.setLineSpacing(0, 1.15f);
        return n;
    }

    private void addRows(LinearLayout card, List<View> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) card.addView(Ui.divider(this, 18));
            card.addView(rows.get(i));
        }
    }

    private TextView label(String t) {
        TextView l = Ui.dots(this, t.toUpperCase(), 13, Ui.SUB, false);
        l.setLetterSpacing(0.08f);
        return l;
    }

    // ======================================================================
    // HOME
    // ======================================================================

    private void home(LinearLayout c) {
        LinearLayout hr = Ui.row(this);
        hr.setPadding(Ui.dp(2), Ui.dp(14), Ui.dp(4), Ui.dp(14));
        FrameLayout catBox = new FrameLayout(this);
        catBox.setBackground(Ui.glass(18));
        final Widgets.Cat mochi = new Widgets.Cat(this, Widgets.Cat.NORMAL);
        catBox.addView(mochi, new FrameLayout.LayoutParams(-1, -1));
        catBox.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
        hr.addView(catBox, Ui.lp(Ui.dp(72), Ui.dp(66)));
        LinearLayout ht = Ui.col(this);
        ht.setPadding(Ui.dp(14), 0, 0, 0);
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        ht.addView(Ui.dots(this, hour < 12 ? "GOOD MORNING" : hour < 18 ? "GOOD AFTERNOON" : "GOOD EVENING", 22, Ui.TEXT, true));
        final TextView bubble = Ui.text(this, "Let me check your day…", 13, Ui.SUB, false);
        bubble.setPadding(0, Ui.dp(6), 0, 0);
        ht.addView(bubble);
        hr.addView(ht, Ui.weight(1));
        c.addView(hr);

        if (SetupActivity.grantedCount(this) < 5) setupCard(c);

        // hero: round dot-matrix display
        final LinearLayout today = Ui.card(this);
        ((Widgets.Panel) today.getBackground()).redPixel = true;
        today.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView tl = label("Screen time · today");
        tl.setGravity(Gravity.CENTER);
        today.addView(tl, Ui.margins(0, 6, 0, 4));
        final Widgets.DotDisplay disp = new Widgets.DotDisplay(this);
        disp.placeholder();
        today.addView(disp, Ui.lp(Ui.dp(250), Ui.dp(250)));
        final TextView cap = Ui.dots(this, "…", 16, Ui.TEXT, false);
        cap.setGravity(Gravity.CENTER);
        today.addView(cap, Ui.margins(0, 2, 0, 0));
        final LinearLayout stats = Ui.row(this);
        stats.setPadding(0, Ui.dp(18), 0, Ui.dp(2));
        today.addView(stats, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        c.addView(today);

        statusCard(c);

        final LinearLayout goal = Ui.card(this);
        goal.addView(label("Daily goal"));
        final TextView goalSub = Ui.text(this, "Loading…", 14, Ui.SUB, false);
        goal.addView(goalSub, Ui.margins(0, 6, 0, 0));
        goal.setOnClickListener(guarded(new Runnable() { public void run() { editGoal(); } }));
        c.addView(goal);

        c.addView(Ui.section(this, "Most used today"));
        final LinearLayout apps = Ui.listCard(this);
        apps.addView(Ui.empty(this, "Loading…"));
        c.addView(apps);

        class HomeData {
            Usage.DayStats today; long yesterday; long[] week = new long[7]; int todayIdx;
        }
        async(new Job<HomeData>() {
            public HomeData bg() {
                HomeData d = new HomeData();
                MainActivity a = MainActivity.this;
                long now = System.currentTimeMillis();
                long d0 = Usage.dayStart(now);
                d.today = Usage.today(a);
                d.yesterday = Usage.sameTimeDayBefore(a, d0).total();
                long ws = Usage.weekStart(0);
                d.todayIdx = Store.dayIndex(java.util.Calendar.getInstance());
                for (int i = 0; i < d.todayIdx; i++) d.week[i] = Usage.day(a, Usage.addDays(ws, i), false).total();
                d.week[d.todayIdx] = d.today.total();
                return d;
            }

            public void ui(HomeData d) {
                long total = d.today.total();
                long goalMs = Usage.dailyGoal(MainActivity.this);
                if (s.paused()) { mochi.setMood(Widgets.Cat.NORMAL); bubble.setText("Limits are paused for now"); }
                else if (Rules.downtimeActive(s, java.util.Calendar.getInstance())) { mochi.setMood(Widgets.Cat.SLEEPY); bubble.setText("Sleepy time, put me down"); }
                else if (goalMs > 0 && total > goalMs) { mochi.setMood(Widgets.Cat.OOPS); bubble.setText("Over your goal today"); }
                else if (total == 0) { mochi.setMood(Widgets.Cat.NORMAL); bubble.setText("A fresh day"); }
                else { mochi.setMood(Widgets.Cat.HAPPY); bubble.setText("You're doing great today"); }

                if (goalMs > 0) {
                    disp.show(total, total / (float) goalMs);
                    cap.setText(total > goalMs ? (Usage.fmt(total - goalMs) + " over goal").toUpperCase()
                            : ("of " + Usage.fmtMin(s.goalMin) + " goal").toUpperCase());
                    cap.setTextColor(total > goalMs ? Ui.RED : Ui.TEXT);
                } else {
                    disp.show(total, total / (float) (4 * 3600000L));
                    cap.setText(Usage.fmt(total).toUpperCase());
                }
                stats.addView(stat(String.valueOf(d.today.unlocks), "Unlocks"), Ui.weight(1));
                stats.addView(stat(d.yesterday < 60000 && total < 60000 ? "–" : Usage.fmt(d.yesterday), "By now yesterday"), Ui.weight(1));
                stats.addView(stat(Usage.trend(total, d.yesterday), "vs yesterday"), Ui.weight(1));

                fillGoal(goal, goalSub, d.week, d.todayIdx, total);

                apps.removeAllViews();
                List<Map.Entry<String, Long>> l = Usage.sorted(d.today.apps);
                if (l.isEmpty()) {
                    apps.addView(Ui.empty(MainActivity.this, Usage.hasUsageAccess(MainActivity.this)
                            ? "Nothing yet today." : "Allow usage access to see your screen time."));
                    return;
                }
                List<View> rows = new ArrayList<>();
                for (int i = 0; i < Math.min(6, l.size()); i++) rows.add(appUsageRow(l.get(i).getKey(), l.get(i).getValue(), true));
                addRows(apps, rows);
                apps.addView(Ui.divider(MainActivity.this, 0));
                apps.addView(Ui.linkButton(MainActivity.this, "See full report", new View.OnClickListener() {
                    public void onClick(View v) { reportMode = 0; dayOffset = 0; go(1); }
                }));
            }
        });
    }

    private void fillGoal(LinearLayout goal, TextView goalSub, long[] week, int todayIdx, long total) {
        if (s.goalMin <= 0) {
            goalSub.setText("No goal yet. Pick an amount of screen time to keep each day under.");
            TextView b = Ui.button(this, "Set a goal", true, guarded(new Runnable() { public void run() { editGoal(); } }));
            goal.addView(b, Ui.margins(0, 14, 0, 0));
            return;
        }
        long g = s.goalMin * 60000L;
        goalSub.setVisibility(View.GONE);
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.BOTTOM);
        TextView kt = Ui.text(this, "Keep it under", 15, Ui.SUB, false);
        top.addView(kt, Ui.weight(1));
        top.addView(Ui.dots(this, Usage.fmtMin(s.goalMin).toUpperCase(), 26, Ui.TEXT, true));
        goal.addView(top, Ui.margins(0, 8, 0, 0));
        boolean over = total > g;
        Widgets.Line line = new Widgets.Line(this, total / (float) g, over ? Ui.RED : Ui.ACCENT);
        goal.addView(line, Ui.margins(0, 12, 0, 0));
        line.getLayoutParams().height = Ui.dp(7);
        TextView st = Ui.text(this, over ? Usage.fmt(total - g) + " over today" : Usage.fmt(g - total) + " left today",
                14, over ? Ui.RED : Ui.TEXT, true);
        st.setPadding(0, Ui.dp(10), 0, Ui.dp(14));
        goal.addView(st);
        Widgets.WeekDots wd = new Widgets.WeekDots(this);
        int under = 0, counted = 0;
        for (int i = 0; i < 7; i++) {
            if (i > todayIdx) wd.state[i] = Widgets.WeekDots.FUTURE;
            else if (i == todayIdx) wd.state[i] = over ? Widgets.WeekDots.OVER : Widgets.WeekDots.TODAY;
            else if (week[i] <= 0) wd.state[i] = Widgets.WeekDots.NODATA;
            else {
                counted++;
                if (week[i] <= g) { under++; wd.state[i] = Widgets.WeekDots.UNDER; } else wd.state[i] = Widgets.WeekDots.OVER;
            }
        }
        goal.addView(wd, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(40)));
        if (counted > 0) {
            TextView wt = Ui.text(this, "Under your goal on " + under + " of " + counted + (counted == 1 ? " day" : " days") + " so far this week",
                    13, Ui.SUB, false);
            wt.setPadding(0, Ui.dp(10), 0, 0);
            goal.addView(wt);
        }
    }

    private void editGoal() {
        Ui.editGoal(this, s.goalMin, new Ui.ActionDone() {
            public void run(int m) { s.goalMin = m; s.save(); refresh(); }
        });
    }

    private View stat(String big, String small) {
        LinearLayout l = Ui.col(this);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView b = Ui.dots(this, big.toUpperCase(), 20, Ui.TEXT, true);
        b.setSingleLine(true);
        l.addView(b);
        TextView t = Ui.text(this, small.toUpperCase(), 10, Ui.SUB, true);
        t.setLetterSpacing(0.06f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(6), 0, 0);
        l.addView(t);
        return l;
    }

    private View appUsageRow(final String pkg, long ms, boolean showLimit) {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(20), Ui.dp(13), Ui.dp(20), Ui.dp(13));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(Usage.icon(this, pkg));
        LinearLayout.LayoutParams ip = Ui.lp(Ui.dp(34), Ui.dp(34));
        ip.setMargins(0, 0, Ui.dp(14), 0);
        r.addView(iv, ip);
        LinearLayout tx = Ui.col(this);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, Usage.label(this, pkg), 16, Ui.TEXT, false), Ui.weight(1));
        top.addView(Ui.dots(this, Usage.fmt(ms).toUpperCase(), 15, Ui.SUB, false));
        tx.addView(top);
        Store.Limit l = s.appLimits.get(pkg);
        if (showLimit && l != null && l.minutesToday() >= 0) {
            int ext = Rules.effectiveAction(s, l) == Store.ACT_LOCKED ? 0 : s.extMinutes("lim:" + pkg);
            long budget = (l.minutesToday() + ext) * 60000L;
            float f = budget == 0 ? 1 : ms / (float) budget;
            Widgets.Line line = new Widgets.Line(this, f, f >= 1 ? Ui.RED : Ui.ACCENT);
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(5));
            lp.setMargins(0, Ui.dp(8), 0, Ui.dp(4));
            tx.addView(line, lp);
            long left = budget - ms;
            tx.addView(Ui.text(this, left > 0 ? Usage.fmt(left) + " left of " + Usage.fmtMin(l.minutesToday()) : "Limit reached",
                    12, left > 0 ? Ui.SUB : Ui.RED, false));
        } else if (showLimit) {
            tx.addView(Ui.text(this, Usage.category(this, pkg), 12, Ui.SUB, false));
        }
        r.addView(tx, Ui.weight(1));
        r.setBackground(Ui.pressable(Ui.CARD, 0));
        r.setOnClickListener(guarded(new Runnable() {
            public void run() { editAppLimit(pkg); }
        }));
        return r;
    }

    private void setupCard(LinearLayout c) {
        int n = SetupActivity.grantedCount(this);
        boolean required = Usage.hasUsageAccess(this) && Usage.hasAccessibility(this);
        LinearLayout card = Ui.card(this);
        card.addView(label(required ? "Finish setting up" : "Tempo isn't active yet"));
        TextView sub = Ui.text(this, n + " of 5 permissions granted. " + (required
                ? "A couple of optional steps make blocking more reliable."
                : "Limits and blocks need usage access and accessibility."), 14, Ui.TEXT, false);
        sub.setPadding(0, Ui.dp(8), 0, Ui.dp(14));
        card.addView(sub);
        card.addView(Ui.button(this, "Continue setup", true, new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, SetupActivity.class)); }
        }));
        c.addView(card);
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { }
        }
    }

    private void statusCard(LinearLayout c) {
        LinearLayout card = Ui.card(this);
        if (s.paused()) {
            card.addView(label("Limits paused"));
            card.addView(Ui.text(this, "Until " + new SimpleDateFormat(DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm a", Locale.getDefault()).format(s.pauseUntil)
                    + ". Blocks and downtime are off until then. Limits set to block without extensions still apply.", 14, Ui.TEXT, false), Ui.margins(0, 8, 0, 0));
            TextView b = Ui.button(this, "Resume now", true, new View.OnClickListener() {
                public void onClick(View v) { s.pauseUntil = 0; s.save(); refresh(); }
            });
            card.addView(b, Ui.margins(0, 14, 0, 0));
        } else {
            LinearLayout r = Ui.row(this);
            LinearLayout tx = Ui.col(this);
            boolean active = Rules.downtimeActive(s, java.util.Calendar.getInstance());
            tx.addView(label(active ? "Downtime is on" : "Downtime"));
            TextView dt = Ui.dots(this, s.dtOn ? Rules.hm(s.dtStart) + " – " + Rules.hm(s.dtEnd) : "OFF", 22, Ui.TEXT, false);
            dt.setPadding(0, Ui.dp(6), 0, Ui.dp(2));
            tx.addView(dt);
            tx.addView(Ui.text(this, s.dtOn ? (active ? "Only exempt apps work" : "Scheduled") : "Set it up in Blocks", 13, Ui.SUB, false));
            r.addView(tx, Ui.weight(1));
            View dot = new View(this);
            dot.setBackground(Ui.rounded(active ? Ui.RED : (s.dtOn ? Ui.TEXT : Ui.DIM), 1));
            r.addView(dot, Ui.lp(Ui.dp(10), Ui.dp(10)));
            card.addView(r);
            TextView b = Ui.button(this, "Pause limits for a while", false, new View.OnClickListener() {
                public void onClick(View v) { pauseFlow(); }
            });
            card.addView(b, Ui.margins(0, 16, 0, 0));
        }
        c.addView(card);
    }

    private void pauseFlow() {
        final String[] items = {"15 minutes", "30 minutes", "1 hour", "2 hours"};
        final int[] mins = {15, 30, 60, 120};
        Runnable ask = new Runnable() {
            public void run() {
                Ui.choose(MainActivity.this, "Pause limits for", items, -1, new Ui.Done() {
                    public void run(String v) {
                        s.pauseUntil = System.currentTimeMillis() + mins[Integer.parseInt(v)] * 60000L;
                        s.save();
                        refresh();
                    }
                });
            }
        };
        if (s.pinSet() && s.pinPause && System.currentTimeMillis() > Ui.unlockedUntil)
            Ui.askPin(this, "A PIN is needed to pause limits.", ask);
        else ask.run();
    }

    // ======================================================================
    // REPORTS
    // ======================================================================

    private void reports(LinearLayout c) {
        c.addView(Ui.header(this, "Reports", null));
        LinearLayout seg = Ui.row(this);
        seg.setBackground(Ui.outlined(Ui.PANEL, Ui.STROKE, 24));
        seg.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
        String[] modes = {"Day", "Week"};
        for (int i = 0; i < 2; i++) {
            final int m = i;
            seg.addView(Ui.chip(this, modes[i], reportMode == i, new View.OnClickListener() {
                public void onClick(View v) { if (reportMode != m) { reportMode = m; render(false, m == 1 ? 1 : -1, true); } }
            }), Ui.weight(1));
        }
        c.addView(seg, Ui.margins(0, 0, 0, 12));

        LinearLayout dn = Ui.row(this);
        dn.setPadding(0, Ui.dp(2), 0, Ui.dp(8));
        final boolean day = reportMode == 0;
        int off = day ? dayOffset : weekOffset;
        TextView prev = Ui.dots(this, "<", 24, Ui.TEXT, false);
        prev.setPadding(Ui.dp(18), Ui.dp(6), Ui.dp(18), Ui.dp(6));
        prev.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (day) { if (dayOffset > -27) dayOffset--; } else { if (weekOffset > -3) weekOffset--; }
                render(false, -1, true);
            }
        });
        TextView next = Ui.dots(this, ">", 24, off < 0 ? Ui.TEXT : Ui.DIM, false);
        next.setPadding(Ui.dp(18), Ui.dp(6), Ui.dp(18), Ui.dp(6));
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean moved = false;
                if (day) { if (dayOffset < 0) { dayOffset++; moved = true; } } else { if (weekOffset < 0) { weekOffset++; moved = true; } }
                if (moved) render(false, 1, true);
            }
        });
        String lbl;
        if (day) {
            long ds = Usage.addDays(Usage.dayStart(System.currentTimeMillis()), dayOffset);
            lbl = dayOffset == 0 ? "Today" : dayOffset == -1 ? "Yesterday"
                    : new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(ds);
        } else {
            long ws = Usage.weekStart(weekOffset);
            SimpleDateFormat f = new SimpleDateFormat("d MMM", Locale.getDefault());
            lbl = weekOffset == 0 ? "This week" : weekOffset == -1 ? "Last week"
                    : f.format(ws) + " – " + f.format(Usage.addDays(ws, 6));
        }
        TextView lt = Ui.dots(this, lbl.toUpperCase(), 17, Ui.TEXT, false);
        lt.setGravity(Gravity.CENTER);
        dn.addView(prev);
        dn.addView(lt, Ui.weight(1));
        dn.addView(next);
        c.addView(dn);

        final LinearLayout body = Ui.col(this);
        body.addView(Ui.empty(this, Usage.hasUsageAccess(this) ? "Crunching numbers…" : "Allow usage access on the Home tab to see reports."));
        c.addView(body);
        if (!Usage.hasUsageAccess(this)) return;
        if (day) dayReport(body); else weekReport(body);
    }

    /** Moves the report's freshly built panels up into the rig so they link and animate like the rest. */
    private void mount(LinearLayout body, List<View> views) {
        int idx = rig.indexOfChild(body);
        rig.removeView(body);
        for (View v : views) rig.addView(v, idx++);
        rig.invalidate();
    }

    private void dayReport(final LinearLayout body) {
        final long ds = Usage.addDays(Usage.dayStart(System.currentTimeMillis()), dayOffset);
        final int off = dayOffset;
        class D { Usage.DayStats st; long prev; HashMap<String, Long> sites; }
        async(new Job<D>() {
            public D bg() {
                D d = new D();
                MainActivity a = MainActivity.this;
                d.st = off == 0 ? Usage.today(a) : Usage.compute(a, ds, Usage.addDays(ds, 1));
                // today is compared with yesterday up to the same time; past days with the whole day before
                d.prev = off == 0 ? Usage.sameTimeDayBefore(a, ds).total()
                        : Usage.day(a, Usage.addDays(ds, -1), false).total();
                d.sites = s.siteUsage(Store.dayKey(ds));
                return d;
            }

            public void ui(D d) {
                List<View> out = new ArrayList<>();
                long total = d.st.total();
                LinearLayout card = Ui.card(MainActivity.this);
                ((Widgets.Panel) card.getBackground()).redPixel = true;
                card.addView(label("Screen time"));
                card.addView(Ui.dots(MainActivity.this, Usage.fmt(total).toUpperCase(), 40, Ui.TEXT, true), Ui.margins(0, 8, 0, 4));
                String cmp = "";
                String tr = Usage.trend(total, d.prev);
                if (!tr.equals("–")) cmp = tr + (off == 0 ? " vs this time yesterday · " : " vs the day before · ");
                card.addView(Ui.text(MainActivity.this, cmp + d.st.unlocks + " unlocks", 14, Ui.SUB, false));
                Widgets.Bars bars = new Widgets.Bars(MainActivity.this);
                bars.values = d.st.hours;
                bars.labels = new String[24];
                bars.labels[0] = "00"; bars.labels[6] = "06"; bars.labels[12] = "12"; bars.labels[18] = "18";
                if (off == 0) bars.highlight = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
                bars.labelEvery = 6;
                card.addView(bars, Ui.margins(0, 18, 0, 0));
                bars.getLayoutParams().height = Ui.dp(180);
                out.add(card);
                breakdown(out, d.st.apps, d.sites, 1);
                mount(body, out);
            }
        });
    }

    private void weekReport(final LinearLayout body) {
        final long ws = Usage.weekStart(weekOffset);
        final int off = weekOffset;
        class W { long[] days = new long[7]; Usage.DayStats sum = new Usage.DayStats(); long prevAvg; int counted;
            HashMap<String, Long> sites = new HashMap<>(); }
        async(new Job<W>() {
            public W bg() {
                W w = new W();
                MainActivity a = MainActivity.this;
                long now = System.currentTimeMillis();
                for (int i = 0; i < 7; i++) {
                    long d = Usage.addDays(ws, i);
                    if (d > now) break;
                    Usage.DayStats st = Usage.dayStart(now) == d ? Usage.today(a) : Usage.day(a, d, false);
                    w.days[i] = st.total();
                    w.sum.add(st);
                    w.counted++;
                    for (Map.Entry<String, Long> e : s.siteUsage(Store.dayKey(d)).entrySet()) {
                        Long v = w.sites.get(e.getKey());
                        w.sites.put(e.getKey(), (v == null ? 0 : v) + e.getValue());
                    }
                }
                w.prevAvg = Usage.weekAverage(a, Usage.addDays(ws, -7));
                return w;
            }

            public void ui(W w) {
                List<View> out = new ArrayList<>();
                long total = w.sum.total();
                long avg = w.counted == 0 ? 0 : total / w.counted;
                long goal = Usage.dailyGoal(MainActivity.this);
                LinearLayout card = Ui.card(MainActivity.this);
                ((Widgets.Panel) card.getBackground()).redPixel = true;
                card.addView(label("Daily average"));
                card.addView(Ui.dots(MainActivity.this, Usage.fmt(avg).toUpperCase(), 40, Ui.TEXT, true), Ui.margins(0, 8, 0, 4));
                String cmp = "Total " + Usage.fmt(total);
                String tr = Usage.trend(avg, w.prevAvg);
                if (!tr.equals("–")) cmp += " · " + tr + " vs previous week";
                card.addView(Ui.text(MainActivity.this, cmp, 14, Ui.SUB, false));
                Widgets.Bars bars = new Widgets.Bars(MainActivity.this);
                bars.values = w.days;
                bars.labels = new String[]{"M", "T", "W", "T", "F", "S", "S"};
                if (off == 0) bars.highlight = Store.dayIndex(java.util.Calendar.getInstance());
                if (goal > 0) bars.target = goal;
                card.addView(bars, Ui.margins(0, 18, 0, 0));
                bars.getLayoutParams().height = Ui.dp(190);
                if (goal > 0 && w.counted > 0) {
                    int under = 0;
                    for (int i = 0; i < w.counted; i++) if (w.days[i] <= goal) under++;
                    boolean ok = avg <= goal;
                    TextView g = Ui.text(MainActivity.this, "Under your " + Usage.fmtMin(s.goalMin) + " goal on " + under + " of "
                            + w.counted + (w.counted == 1 ? " day" : " days"), 13, ok ? Ui.TEXT : Ui.RED, true);
                    g.setPadding(0, Ui.dp(12), 0, 0);
                    card.addView(g);
                }
                out.add(card);
                breakdown(out, w.sum.apps, w.sites, w.counted);
                mount(body, out);
            }
        });
    }

    /** Categories, apps and websites sections shared by day & week reports. */
    private void breakdown(List<View> out, Map<String, Long> apps, Map<String, Long> sites, int days) {
        out.add(Ui.section(this, "Categories"));
        LinearLayout cc = Ui.card(this);
        HashMap<String, Long> cats = Usage.byCategory(this, apps);
        List<Map.Entry<String, Long>> cl = Usage.sorted(cats);
        if (cl.isEmpty()) cc.addView(Ui.text(this, "No usage recorded.", 14, Ui.SUB, false));
        else {
            LinearLayout stack = Ui.row(this);
            stack.setBackground(Ui.rounded(Ui.DIM, 3));
            stack.setClipToOutline(true);
            for (Map.Entry<String, Long> e : cl) {
                View seg = new View(this);
                seg.setBackgroundColor(Ui.catColor(e.getKey()));
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, e.getValue());
                sp.setMargins(0, 0, Ui.dp(2), 0);
                stack.addView(seg, sp);
            }
            cc.addView(stack, Ui.margins(0, 6, 0, 4));
            stack.getLayoutParams().height = Ui.dp(10);
            for (Map.Entry<String, Long> e : cl) {
                LinearLayout r = Ui.row(this);
                r.setPadding(0, Ui.dp(14), 0, 0);
                View dot = new View(this);
                dot.setBackgroundColor(Ui.catColor(e.getKey()));
                LinearLayout.LayoutParams dp = Ui.lp(Ui.dp(8), Ui.dp(8));
                dp.setMargins(0, 0, Ui.dp(12), 0);
                r.addView(dot, dp);
                r.addView(Ui.text(this, e.getKey(), 15, Ui.TEXT, false), Ui.weight(1));
                String v = Usage.fmt(e.getValue());
                if (days > 1) v += "  " + Usage.fmt(e.getValue() / days) + "/day";
                r.addView(Ui.dots(this, v.toUpperCase(), 14, Ui.SUB, false));
                cc.addView(r);
            }
        }
        out.add(cc);

        out.add(Ui.section(this, "Apps"));
        LinearLayout ac = Ui.listCard(this);
        List<Map.Entry<String, Long>> al = Usage.sorted(apps);
        if (al.isEmpty()) ac.addView(Ui.empty(this, "No usage recorded."));
        else {
            List<View> rows = new ArrayList<>();
            long max = al.get(0).getValue();
            for (int i = 0; i < Math.min(25, al.size()); i++) {
                Map.Entry<String, Long> e = al.get(i);
                if (e.getValue() < 30000) break;
                rows.add(barRow(Usage.icon(this, e.getKey()), Usage.label(this, e.getKey()), e.getValue(), max,
                        i == 0 ? Ui.RED : Ui.ACCENT));
            }
            if (rows.isEmpty()) ac.addView(Ui.empty(this, "No usage recorded."));
            addRows(ac, rows);
        }
        out.add(ac);

        out.add(Ui.section(this, "Websites"));
        LinearLayout sc = Ui.listCard(this);
        List<Map.Entry<String, Long>> sl = Usage.sorted(sites);
        if (sl.isEmpty()) sc.addView(Ui.empty(this, "No website time recorded. Tempo tracks sites in Chrome, Firefox, Samsung Internet, Edge, Brave, Opera and DuckDuckGo."));
        else {
            List<View> rows = new ArrayList<>();
            long max = sl.get(0).getValue();
            for (int i = 0; i < Math.min(15, sl.size()); i++)
                rows.add(barRow(null, sl.get(i).getKey(), sl.get(i).getValue(), max, Ui.ACCENT));
            addRows(sc, rows);
        }
        out.add(sc);
    }

    private View barRow(Drawable icon, String name, long ms, long max, int color) {
        LinearLayout r = Ui.row(this);
        r.setPadding(Ui.dp(20), Ui.dp(12), Ui.dp(20), Ui.dp(12));
        if (icon != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ip = Ui.lp(Ui.dp(30), Ui.dp(30));
            ip.setMargins(0, 0, Ui.dp(14), 0);
            r.addView(iv, ip);
        }
        LinearLayout tx = Ui.col(this);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, name, 15, Ui.TEXT, false), Ui.weight(1));
        top.addView(Ui.dots(this, Usage.fmt(ms).toUpperCase(), 14, Ui.SUB, false));
        tx.addView(top);
        Widgets.Line line = new Widgets.Line(this, ms / (float) Math.max(1, max), color);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(5));
        lp.setMargins(0, Ui.dp(8), 0, 0);
        tx.addView(line, lp);
        r.addView(tx, Ui.weight(1));
        return r;
    }

    // ======================================================================
    // LIMITS
    // ======================================================================

    private void limits(LinearLayout c) {
        c.addView(Ui.header(this, "Limits", "Daily time budgets. Weekends can be different."));
        if (locked()) lockedBanner(c);

        c.addView(Ui.section(this, "Apps"));
        LinearLayout ac = Ui.listCard(this);
        List<View> rows = new ArrayList<>();
        for (final Store.Limit l : new ArrayList<>(s.appLimits.values())) {
            rows.add(Ui.listRow(this, Usage.icon(this, l.key), Usage.label(this, l.key), limitDesc(l) + actionSuffix(l), null,
                    guarded(new Runnable() { public void run() { editAppLimit(l.key); } })));
        }
        addRows(ac, rows);
        if (!rows.isEmpty()) ac.addView(Ui.divider(this, 0));
        ac.addView(Ui.linkButton(this, "+  Add app limit", guarded(new Runnable() {
            public void run() {
                Ui.pickApps(MainActivity.this, "Limit an app", null, false, s.appLimits.keySet(), new Ui.AppsDone() {
                    public void run(List<String> p) { if (!p.isEmpty()) editAppLimit(p.get(0)); }
                });
            }
        })));
        c.addView(ac);

        // categories: one drawer per category, listing its apps with switches
        c.addView(Ui.section(this, "Categories"));
        final HashMap<String, LinearLayout> bodies = new HashMap<>();
        final HashMap<String, TextView> counts = new HashMap<>();
        for (final String cat : Store.CATS) {
            final LinearLayout card = Ui.listCard(this);
            Store.Limit l = s.catLimits.get(cat);
            LinearLayout head = Ui.row(this);
            head.setPadding(Ui.dp(20), Ui.dp(14), Ui.dp(18), Ui.dp(14));
            ImageView gi = new ImageView(this);
            gi.setImageDrawable(catIcon(cat));
            LinearLayout.LayoutParams gp = Ui.lp(Ui.dp(36), Ui.dp(36));
            gp.setMargins(0, 0, Ui.dp(14), 0);
            head.addView(gi, gp);
            LinearLayout tx = Ui.col(this);
            tx.addView(Ui.dots(this, cat.toUpperCase(), 18, Ui.TEXT, false));
            TextView sub = Ui.text(this, l == null ? "No limit" : limitDesc(l) + actionSuffix(l), 13, l == null ? Ui.SUB : Ui.TEXT, false);
            sub.setPadding(0, Ui.dp(3), 0, 0);
            tx.addView(sub);
            head.addView(tx, Ui.weight(1));
            TextView cnt = Ui.dots(this, "", 13, Ui.SUB, false);
            cnt.setPadding(Ui.dp(8), 0, Ui.dp(10), 0);
            counts.put(cat, cnt);
            head.addView(cnt);
            final ImageView chev = new ImageView(this);
            chev.setImageDrawable(new Widgets.Glyph(Widgets.Glyph.CHEVRON_DOWN, Ui.SUB, 0, 14));
            chev.setRotation(openCats.contains(cat) ? 180 : 0);
            head.addView(chev, Ui.lp(Ui.dp(14), Ui.dp(14)));
            head.setBackground(Ui.pressable(Ui.CARD, 0));
            card.addView(head);

            final LinearLayout body = Ui.col(this);
            body.setVisibility(openCats.contains(cat) ? View.VISIBLE : View.GONE);
            body.addView(Ui.divider(this, 0));
            body.addView(Ui.listRow(this, null, "Daily limit", "Shared by all the switched-on apps below",
                    l == null ? "Off" : Usage.fmtMin(l.minutesToday()),
                    guarded(new Runnable() { public void run() { editCatLimit(cat); } })));
            body.addView(Ui.divider(this, 0));
            body.addView(Ui.empty(this, "Finding apps…"));
            bodies.put(cat, body);
            card.addView(body);
            head.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean open = !openCats.contains(cat);
                    if (open) openCats.add(cat); else openCats.remove(cat);
                    chev.animate().rotation(open ? 180 : 0).setDuration(300).setInterpolator(new android.view.animation.OvershootInterpolator(1.5f)).start();
                    Widgets.slide(body, open);
                }
            });
            c.addView(card);
        }
        c.addView(note("A category limit covers all of its switched-on apps combined. Switch an app off to leave it out of the limit, or tap MOVE to put it in a different category."));

        async(new Job<HashMap<String, List<String>>>() {
            public HashMap<String, List<String>> bg() { return categoryApps(); }
            public void ui(HashMap<String, List<String>> m) {
                for (String cat : Store.CATS) {
                    List<String> apps = m.get(cat);
                    int n = apps == null ? 0 : apps.size(), on = 0;
                    if (apps != null) for (String p : apps) if (!s.catExcluded.contains(p)) on++;
                    counts.get(cat).setText(n == 0 ? "0" : (on == n ? String.valueOf(n) : on + "/" + n));
                    LinearLayout body = bodies.get(cat);
                    body.removeViewAt(body.getChildCount() - 1);
                    if (n == 0) { body.addView(Ui.empty(MainActivity.this, "No apps in this category.")); continue; }
                    for (int i = 0; i < apps.size(); i++) {
                        if (i > 0) body.addView(Ui.divider(MainActivity.this, 66));
                        body.addView(catAppRow(apps.get(i)));
                    }
                }
                rig.requestLayout();
            }
        });

        c.addView(Ui.section(this, "Websites"));
        LinearLayout wc = Ui.listCard(this);
        rows = new ArrayList<>();
        for (final Store.Limit l : new ArrayList<>(s.siteLimits.values())) {
            rows.add(Ui.listRow(this, null, l.key, limitDesc(l) + actionSuffix(l), null,
                    guarded(new Runnable() { public void run() { editSiteLimit(l.key); } })));
        }
        addRows(wc, rows);
        if (!rows.isEmpty()) wc.addView(Ui.divider(this, 0));
        wc.addView(Ui.linkButton(this, "+  Add website limit", guarded(new Runnable() {
            public void run() {
                Ui.input(MainActivity.this, "Limit a website", "Time on this site is counted in supported browsers.", "e.g. youtube.com", new Ui.Done() {
                    public void run(String v) {
                        String h = Rules.host(v.contains(".") ? v : v + ".com");
                        if (h == null) { Ui.toast(MainActivity.this, "That doesn't look like a website"); return; }
                        editSiteLimit(h);
                    }
                });
            }
        })));
        c.addView(wc);
        c.addView(note("When a limit is reached: " + Store.ACTION_NAMES[s.defaultAction].toLowerCase() + ". Change the default in Settings, or per limit."));
    }

    /** Installed apps grouped by category (cached for a minute). */
    private HashMap<String, List<String>> categoryApps() {
        synchronized (MainActivity.class) {
            if (catApps != null && System.currentTimeMillis() - catAppsAt < 60000) return catApps;
        }
        HashMap<String, List<String>> m = new HashMap<>();
        for (String cat : Store.CATS) m.put(cat, new ArrayList<String>());
        for (String p : Usage.launchable(this)) {
            Usage.icon(this, p);
            String cat = Usage.category(this, p);
            List<String> l = m.get(cat);
            if (l == null) l = m.get("Other");
            l.add(p);
        }
        synchronized (MainActivity.class) { catApps = m; catAppsAt = System.currentTimeMillis(); }
        return m;
    }

    private View catAppRow(final String pkg) {
        final boolean on = !s.catExcluded.contains(pkg);
        TextView move = Ui.pill(this, "Move", guarded(new Runnable() { public void run() { chooseCategory(pkg); } }));
        LinearLayout.LayoutParams mp = Ui.lp(-2, -2);
        move.setLayoutParams(mp);
        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(0, 0, Ui.dp(6), 0);
        wrap.addView(move);
        final TextView[] sub = new TextView[1];
        LinearLayout row = Ui.switchRow(this, Usage.icon(this, pkg), Usage.label(this, pkg),
                on ? "Counts towards the limit" : "Not counted", on, wrap,
                guardedToggle(new Setter() {
                    public void set(boolean v) {
                        if (v) s.catExcluded.remove(pkg); else s.catExcluded.add(pkg);
                        if (sub[0] != null) {
                            sub[0].setText(v ? "Counts towards the limit" : "Not counted");
                            sub[0].setTextColor(v ? Ui.SUB : Ui.RED);
                        }
                    }
                }));
        sub[0] = (TextView) ((LinearLayout) row.getChildAt(1)).getChildAt(1);
        if (!on) sub[0].setTextColor(Ui.RED);
        return row;
    }

    private Drawable catIcon(String cat) {
        return new Widgets.Glyph(Widgets.Glyph.forCategory(cat), cat.equals("Social") ? Ui.RED : Ui.TEXT, Ui.PANEL2, 36);
    }

    private void lockedBanner(LinearLayout c) {
        LinearLayout card = Ui.card(this);
        LinearLayout r = Ui.row(this);
        LinearLayout tx = Ui.col(this);
        tx.addView(label("Locked with PIN"));
        tx.addView(Ui.text(this, "You'll be asked for the PIN before changing anything.", 13, Ui.TEXT, false), Ui.margins(0, 6, 8, 0));
        r.addView(tx, Ui.weight(1));
        TextView b = Ui.button(this, "Unlock", true, new View.OnClickListener() {
            public void onClick(View v) {
                Ui.askPin(MainActivity.this, "Unlock settings for 5 minutes.", new Runnable() {
                    public void run() { refresh(); }
                });
            }
        });
        b.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(10));
        r.addView(b);
        card.addView(r);
        c.addView(card);
    }

    /** "Block without extensions" limits that are already used up can't be loosened until midnight. */
    private void ifNotLocked(final Store.Limit l, final Job<Long> usage, final Runnable go) {
        if (l == null || Rules.effectiveAction(s, l) != Store.ACT_LOCKED) { go.run(); return; }
        async(new Job<Long>() {
            public Long bg() { return usage.bg(); }
            public void ui(Long used) {
                if (Rules.lockedToday(MainActivity.this, l, used))
                    Ui.info(MainActivity.this, "Locked until midnight",
                            "This limit blocks without extensions and it's used up for today, so it can't be changed or removed until tomorrow.");
                else go.run();
            }
        });
    }

    private void editAppLimit(final String pkg) {
        final Store.Limit l = s.appLimits.get(pkg);
        ifNotLocked(l, new Job<Long>() {
            public Long bg() { Long v = Usage.today(MainActivity.this).apps.get(pkg); return v == null ? 0L : v; }
            public void ui(Long r) { }
        }, new Runnable() {
            public void run() {
                Ui.editLimit(MainActivity.this, Usage.label(MainActivity.this, pkg), l == null ? -1 : l.wd, l == null ? -1 : l.we,
                        l == null ? Store.ACT_DEFAULT : l.action, l != null, true, new Ui.LimitDone() {
                            public void save(int wd, int we, int action) {
                                s.appLimits.put(pkg, new Store.Limit(pkg, wd, we, action));
                                s.save(); refresh();
                            }
                            public void remove() { s.appLimits.remove(pkg); s.save(); refresh(); }
                        });
            }
        });
    }

    private void editCatLimit(final String cat) {
        final Store.Limit l = s.catLimits.get(cat);
        ifNotLocked(l, new Job<Long>() {
            public Long bg() { return Rules.categoryUsage(MainActivity.this, cat, Usage.today(MainActivity.this).apps); }
            public void ui(Long r) { }
        }, new Runnable() {
            public void run() {
                Ui.editLimit(MainActivity.this, cat + " apps", l == null ? -1 : l.wd, l == null ? -1 : l.we,
                        l == null ? Store.ACT_DEFAULT : l.action, l != null, true, new Ui.LimitDone() {
                            public void save(int wd, int we, int action) {
                                s.catLimits.put(cat, new Store.Limit(cat, wd, we, action));
                                s.save(); refresh();
                            }
                            public void remove() { s.catLimits.remove(cat); s.save(); refresh(); }
                        });
            }
        });
    }

    private void editSiteLimit(final String host) {
        final Store.Limit l = s.siteLimits.get(host);
        ifNotLocked(l, new Job<Long>() {
            public Long bg() {
                long u = 0;
                for (Map.Entry<String, Long> e : s.siteUsage(Store.today()).entrySet())
                    if (Rules.domainMatches(e.getKey(), host)) u += e.getValue();
                return u;
            }
            public void ui(Long r) { }
        }, new Runnable() {
            public void run() {
                Ui.editLimit(MainActivity.this, host, l == null ? -1 : l.wd, l == null ? -1 : l.we,
                        l == null ? Store.ACT_DEFAULT : l.action, l != null, true, new Ui.LimitDone() {
                            public void save(int wd, int we, int action) {
                                s.siteLimits.put(host, new Store.Limit(host, wd, we, action));
                                s.save(); refresh();
                            }
                            public void remove() { s.siteLimits.remove(host); s.save(); refresh(); }
                        });
            }
        });
    }

    // ======================================================================
    // BLOCKS
    // ======================================================================

    private void blocks(LinearLayout c) {
        c.addView(Ui.header(this, "Blocks", "Downtime, Shorts, and apps or sites that are always off."));
        if (locked()) lockedBanner(c);

        // downtime
        c.addView(Ui.section(this, "Downtime"));
        LinearLayout dc = Ui.listCard(this);
        dc.addView(gSwitch("Downtime", "Only exempt apps, calls and Settings work during this time", s.dtOn, new Setter() {
            public void set(boolean on) { s.dtOn = on; }
        }));
        dc.addView(Ui.divider(this, 18));
        dc.addView(Ui.listRow(this, null, "Starts", null, Rules.hm(s.dtStart), guarded(new Runnable() {
            public void run() { pickTime(true); }
        })));
        dc.addView(Ui.divider(this, 18));
        dc.addView(Ui.listRow(this, null, "Ends", null, Rules.hm(s.dtEnd), guarded(new Runnable() {
            public void run() { pickTime(false); }
        })));
        dc.addView(Ui.divider(this, 18));
        LinearLayout days = Ui.row(this);
        days.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(14));
        String[] dn = {"M", "T", "W", "T", "F", "S", "S"};
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(Ui.dp(3), 0, Ui.dp(3), 0);
            days.addView(Ui.chip(this, dn[i], (s.dtDays & bit) != 0, guarded(new Runnable() {
                public void run() { s.dtDays ^= bit; s.save(); refresh(); }
            })), p);
        }
        dc.addView(days);
        c.addView(dc);
        c.addView(note("Days mark when downtime starts, so an overnight downtime set for Friday runs into Saturday morning."));

        // focus
        c.addView(Ui.section(this, "Focus"));
        LinearLayout fc = Ui.listCard(this);
        fc.addView(gSwitch("Block YouTube Shorts", "Closes YouTube the moment Shorts opens, with a gentle warning. Regular videos still work.", s.shorts, new Setter() {
            public void set(boolean on) { s.shorts = on; }
        }));
        fc.addView(Ui.divider(this, 18));
        fc.addView(gSwitch("Block Instagram Reels", "Closes Instagram when Reels opens. Posts, stories and messages still work.", s.reels, new Setter() {
            public void set(boolean on) { s.reels = on; }
        }));
        c.addView(fc);

        // blocked apps
        c.addView(Ui.section(this, "Always-blocked apps"));
        LinearLayout bc = Ui.listCard(this);
        List<View> rows = new ArrayList<>();
        for (final String p : new ArrayList<>(s.blockedApps)) {
            rows.add(Ui.listRow(this, Usage.icon(this, p), Usage.label(this, p), Usage.installed(this, p) ? null : "Not installed", "Remove",
                    guarded(new Runnable() {
                        public void run() {
                            Ui.confirm(MainActivity.this, "Unblock " + Usage.label(MainActivity.this, p) + "?", "It will follow your normal limits again.", "Unblock", new Runnable() {
                                public void run() { s.blockedApps.remove(p); s.save(); refresh(); }
                            });
                        }
                    })));
        }
        addRows(bc, rows);
        if (!rows.isEmpty()) bc.addView(Ui.divider(this, 0));
        bc.addView(Ui.linkButton(this, "+  Choose apps to block", guarded(new Runnable() {
            public void run() {
                Ui.pickApps(MainActivity.this, "Block apps", s.blockedApps, true, null, new Ui.AppsDone() {
                    public void run(List<String> p) {
                        // keep blocked apps that aren't installed (e.g. auto-blocked installs)
                        ArrayList<String> keep = new ArrayList<>();
                        for (String x : s.blockedApps) if (!Usage.installed(MainActivity.this, x)) keep.add(x);
                        s.blockedApps.clear();
                        s.blockedApps.addAll(keep);
                        s.blockedApps.addAll(p);
                        s.save(); refresh();
                    }
                });
            }
        })));
        c.addView(bc);

        // blocked sites
        c.addView(Ui.section(this, "Blocked websites"));
        LinearLayout wc = Ui.listCard(this);
        rows = new ArrayList<>();
        for (final String d : new ArrayList<>(s.blockedSites)) {
            rows.add(Ui.listRow(this, null, d, "Includes all subdomains", "Remove", guarded(new Runnable() {
                public void run() { s.blockedSites.remove(d); s.save(); refresh(); }
            })));
        }
        addRows(wc, rows);
        if (!rows.isEmpty()) wc.addView(Ui.divider(this, 0));
        wc.addView(Ui.linkButton(this, "+  Block a website", guarded(new Runnable() {
            public void run() {
                Ui.input(MainActivity.this, "Block a website", null, "e.g. reddit.com", new Ui.Done() {
                    public void run(String v) {
                        String h = Rules.host(v.contains(".") ? v : v + ".com");
                        if (h == null) { Ui.toast(MainActivity.this, "That doesn't look like a website"); return; }
                        s.blockedSites.add(h); s.save(); refresh();
                    }
                });
            }
        })));
        c.addView(wc);

        // play store
        c.addView(Ui.section(this, "Block installs from Play Store"));
        LinearLayout pc = Ui.listCard(this);
        rows = new ArrayList<>();
        for (final String t : new ArrayList<>(s.storeTerms)) {
            rows.add(Ui.listRow(this, null, t, null, "Remove", guarded(new Runnable() {
                public void run() { s.storeTerms.remove(t); s.save(); refresh(); }
            })));
        }
        addRows(pc, rows);
        if (!rows.isEmpty()) pc.addView(Ui.divider(this, 0));
        pc.addView(Ui.linkButton(this, "+  Add an app name", guarded(new Runnable() {
            public void run() {
                Ui.input(MainActivity.this, "Block installing", "Type the app's name as it appears in the Play Store.", "e.g. TikTok", new Ui.Done() {
                    public void run(String v) { s.storeTerms.add(v.trim()); s.save(); refresh(); }
                });
            }
        })));
        c.addView(pc);
        LinearLayout chips = Ui.row(this);
        chips.setPadding(0, 0, 0, Ui.dp(8));
        int added = 0;
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        for (final String p : POPULAR) {
            boolean has = false;
            for (String t : s.storeTerms) if (t.equalsIgnoreCase(p)) has = true;
            if (has) continue;
            View ch = Ui.chip(this, "+ " + p, false, guarded(new Runnable() {
                public void run() { s.storeTerms.add(p); s.save(); refresh(); }
            }));
            ch.setPadding(Ui.dp(14), Ui.dp(8), Ui.dp(14), Ui.dp(8));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, Ui.dp(8), 0);
            chips.addView(ch, lp);
            added++;
        }
        if (added > 0) { hs.addView(chips); c.addView(hs); }
        c.addView(note("Tempo backs out of a blocked app's Play Store page. If the app gets installed some other way, Tempo blocks it as soon as it's installed."));
    }

    private void pickTime(final boolean start) {
        int m = start ? s.dtStart : s.dtEnd;
        new TimePickerDialog(this, Ui.DLG, new TimePickerDialog.OnTimeSetListener() {
            public void onTimeSet(TimePicker v, int h, int min) {
                if (start) s.dtStart = h * 60 + min; else s.dtEnd = h * 60 + min;
                s.save(); refresh();
            }
        }, m / 60, m % 60, DateFormat.is24HourFormat(this)).show();
    }

    // ======================================================================
    // SETTINGS
    // ======================================================================

    private void settings(LinearLayout c) {
        c.addView(Ui.header(this, "Settings", null));
        if (locked()) lockedBanner(c);

        c.addView(Ui.section(this, "Theme"));
        LinearLayout th = Ui.card(this);
        LinearLayout tr = Ui.row(this);
        for (int i = 0; i < Ui.THEMES.length; i++) {
            final int idx = i;
            boolean on = s.theme == i;
            LinearLayout opt = Ui.col(this);
            opt.setGravity(Gravity.CENTER);
            opt.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
            opt.setBackground(Ui.withRipple(on ? Ui.outlined(Ui.PANEL2, Ui.TEXT, 16) : Ui.rounded(0x00FFFFFF, 16), 16));
            View sw = new View(this);
            if (i == Ui.T_AUTO) {
                sw.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{0xFF000000, 0xFF000000, 0xFFF0F0EE, 0xFFF0F0EE}));
                ((android.graphics.drawable.GradientDrawable) sw.getBackground()).setCornerRadius(Ui.dp(10));
            } else sw.setBackground(Ui.outlined(i == Ui.T_BLACK ? 0xFF000000 : 0xFFF0F0EE, Ui.STROKE, 10));
            opt.addView(sw, Ui.lp(Ui.dp(40), Ui.dp(40)));
            TextView tl = Ui.dots(this, Ui.THEMES[i].toUpperCase(), 13, on ? Ui.TEXT : Ui.SUB, false);
            tl.setPadding(0, Ui.dp(8), 0, 0);
            opt.addView(tl);
            opt.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (s.theme == idx) return;
                    s.theme = idx; s.save();
                    recreate();
                }
            });
            LinearLayout.LayoutParams op = Ui.weight(1);
            op.setMargins(Ui.dp(3), 0, Ui.dp(3), 0);
            tr.addView(opt, op);
        }
        th.addView(tr);
        th.setPadding(Ui.dp(12), Ui.dp(18), Ui.dp(12), Ui.dp(12));
        c.addView(th);

        c.addView(Ui.section(this, "When a limit is reached"));
        LinearLayout lc = Ui.listCard(this);
        lc.addView(Ui.listRow(this, null, "Default: " + Store.ACTION_NAMES[s.defaultAction], Store.ACTION_HELP[s.defaultAction], null, guarded(new Runnable() {
            public void run() {
                Ui.chooseAction(MainActivity.this, "When a limit is reached", s.defaultAction, false, new Ui.ActionDone() {
                    public void run(int v) { s.defaultAction = v; s.save(); refresh(); }
                });
            }
        })));
        lc.addView(Ui.divider(this, 18));
        lc.addView(gSwitch("Warn before time runs out", "5 minutes before a limit, and 15 minutes before your daily goal", s.warn5, new Setter() {
            public void set(boolean on) { s.warn5 = on; }
        }));
        c.addView(lc);

        c.addView(Ui.section(this, "Daily goal"));
        LinearLayout gc = Ui.listCard(this);
        gc.addView(Ui.listRow(this, null, "Keep screen time under", "Shown on Home and in your reports. You get a heads-up when you're close.",
                s.goalMin <= 0 ? "Off" : Usage.fmtMin(s.goalMin), guarded(new Runnable() {
                    public void run() { editGoal(); }
                })));
        c.addView(gc);

        c.addView(Ui.section(this, "Exempt apps"));
        LinearLayout ec = Ui.listCard(this);
        List<View> rows = new ArrayList<>();
        for (final String p : new ArrayList<>(s.exempt)) {
            rows.add(Ui.listRow(this, Usage.icon(this, p), Usage.label(this, p), null, "Remove", guarded(new Runnable() {
                public void run() { s.exempt.remove(p); s.save(); refresh(); }
            })));
        }
        addRows(ec, rows);
        if (!rows.isEmpty()) ec.addView(Ui.divider(this, 0));
        ec.addView(Ui.linkButton(this, "+  Choose exempt apps", guarded(new Runnable() {
            public void run() {
                Ui.pickApps(MainActivity.this, "Exempt apps", s.exempt, true, null, new Ui.AppsDone() {
                    public void run(List<String> p) { s.exempt.clear(); s.exempt.addAll(p); s.save(); refresh(); }
                });
            }
        })));
        c.addView(ec);
        c.addView(note("Exempt apps are never limited or blocked, even in downtime. Phone calls and Settings are always allowed. To change which category an app is in, open Limits → Categories."));

        c.addView(Ui.section(this, "PIN protection"));
        LinearLayout pc = Ui.listCard(this);
        if (!s.pinSet()) {
            pc.addView(Ui.listRow(this, null, "Set a PIN", "Stop limits being changed without permission", null, new View.OnClickListener() {
                public void onClick(View v) { Ui.newPin(MainActivity.this, new Runnable() { public void run() { refresh(); } }); }
            }));
        } else {
            pc.addView(gSwitch("Require PIN to change settings", "Limits, blocks, downtime and these settings", s.pinChanges, new Setter() {
                public void set(boolean on) { s.pinChanges = on; }
            }));
            pc.addView(Ui.divider(this, 18));
            pc.addView(gSwitch("Require PIN to pause limits", null, s.pinPause, new Setter() {
                public void set(boolean on) { s.pinPause = on; }
            }));
            pc.addView(Ui.divider(this, 18));
            pc.addView(gSwitch("Tamper protection", "Ask for the PIN before Tempo can be turned off or uninstalled through Settings", s.tamper, new Setter() {
                public void set(boolean on) { s.tamper = on; }
            }));
            pc.addView(Ui.divider(this, 18));
            pc.addView(Ui.listRow(this, null, "Change PIN", null, null, new View.OnClickListener() {
                public void onClick(View v) {
                    Ui.askPin(MainActivity.this, "Enter your current PIN.", new Runnable() {
                        public void run() { Ui.newPin(MainActivity.this, new Runnable() { public void run() { refresh(); } }); }
                    });
                }
            }));
            pc.addView(Ui.divider(this, 18));
            LinearLayout rm = Ui.listRow(this, null, "Remove PIN", null, null, new View.OnClickListener() {
                public void onClick(View v) {
                    Ui.askPin(MainActivity.this, "Enter your PIN to remove it.", new Runnable() {
                        public void run() { s.setPin(null); Ui.toast(MainActivity.this, "PIN removed"); refresh(); }
                    });
                }
            });
            ((TextView) ((LinearLayout) rm.getChildAt(0)).getChildAt(0)).setTextColor(Ui.RED);
            pc.addView(rm);
        }
        c.addView(pc);
        c.addView(note("If you forget the PIN, the only way back is to clear Tempo's data or uninstall it (with tamper protection off)."));

        c.addView(Ui.section(this, "Permissions"));
        LinearLayout perm = Ui.listCard(this);
        perm.addView(Ui.listRow(this, null, "Usage access", null, Usage.hasUsageAccess(this) ? "On" : "Off", new View.OnClickListener() {
            public void onClick(View v) { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        }));
        perm.addView(Ui.divider(this, 18));
        perm.addView(Ui.listRow(this, null, "Accessibility service", "Needed for blocking", Usage.hasAccessibility(this) ? "On" : "Off", new View.OnClickListener() {
            public void onClick(View v) { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        }));
        perm.addView(Ui.divider(this, 18));
        perm.addView(Ui.listRow(this, null, "Notifications", null, Usage.hasNotifications(this) ? "On" : "Off", new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                open(i);
            }
        }));
        perm.addView(Ui.divider(this, 18));
        perm.addView(Ui.listRow(this, null, "Display over other apps", "Shows the block screen instantly", SetupActivity.hasOverlay(this) ? "On" : "Off", new View.OnClickListener() {
            public void onClick(View v) {
                open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        }));
        perm.addView(Ui.divider(this, 18));
        perm.addView(Ui.listRow(this, null, "Run in the background", "Keeps the blocker running", SetupActivity.hasBattery(this) ? "On" : "Off", new View.OnClickListener() {
            public void onClick(View v) {
                open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            }
        }));
        perm.addView(Ui.divider(this, 0));
        perm.addView(Ui.linkButton(this, "Run setup again", new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, SetupActivity.class)); }
        }));
        c.addView(perm);

        TextView about = Ui.dots(this, "TEMPO 3.3 · EVERYTHING STAYS ON THIS DEVICE", 12, Ui.SUB, false);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, Ui.dp(22), 0, 0);
        c.addView(about);
    }

    private void chooseCategory(final String pkg) {
        String cur = Usage.category(this, pkg);
        int sel = 0;
        for (int i = 0; i < Store.CATS.length; i++) if (Store.CATS[i].equals(cur)) sel = i;
        Ui.choose(this, Usage.label(this, pkg) + " counts as", Store.CATS, sel, new Ui.Done() {
            public void run(String v) {
                String to = Store.CATS[Integer.parseInt(v)];
                s.catOverride.put(pkg, to);
                s.save();
                synchronized (MainActivity.class) { catApps = null; }
                openCats.add(to);
                refresh();
            }
        });
    }
}
