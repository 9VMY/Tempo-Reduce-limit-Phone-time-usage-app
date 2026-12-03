package com.tempo.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Nothing-style design system: monochrome panels with screws and glowing light strips,
 * a dot-matrix display face (Doto) for titles and numbers, Space Grotesk for body text, and a single red accent.
 */
public class Ui {

    // Kept names from the earlier themes so the rest of the app keeps working.
    public static int BG, BG_BOTTOM, CARD, TEXT, SUB, LINE, ACCENT, ACCENT_SOFT, ACCENT_MID, DANGER, DANGER_MID, WARN, GOOD;
    public static int G1, G2, ON_G, GLASS_TOP, GLASS_BOT, GLASS_STROKE, COLLAR, BELL, DLG;
    // Nothing palette
    public static int PANEL, PANEL2, STROKE, DIM, GLOW, GLOW_HALO;
    public static final int RED = 0xFFD71921;
    public static int[] BLOBS = new int[4];
    public static final int PLUM = 0xFF111111;
    public static final int T_AUTO = 0, T_BLACK = 1, T_WHITE = 2;
    public static final String[] THEMES = {"Auto", "Black", "White"};
    public static boolean dark;
    /** Marks views that are mechanical panels, so the rig can link them together. */
    public static final Object PANEL_TAG = new Object();
    private static float density = 3, scaled = 3;
    public static long unlockedUntil = 0;
    private static Typeface dot, f400, f500, f700;

    public static int[] CAT_COLORS = new int[6];

    public static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        scaled = c.getResources().getDisplayMetrics().scaledDensity;
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (dot == null) {
            try {
                dot = Typeface.createFromAsset(c.getAssets(), "fonts/doto.ttf");
                f400 = Typeface.createFromAsset(c.getAssets(), "fonts/grotesk_400.ttf");
                f500 = Typeface.createFromAsset(c.getAssets(), "fonts/grotesk_500.ttf");
                f700 = Typeface.createFromAsset(c.getAssets(), "fonts/grotesk_700.ttf");
            } catch (Exception e) {
                dot = Typeface.MONOSPACE; f400 = Typeface.DEFAULT; f500 = Typeface.DEFAULT; f700 = Typeface.DEFAULT_BOLD;
            }
        }
        int theme = Store.get(c).theme;
        dark = theme == T_BLACK || (theme == T_AUTO && night);
        CARD = 0x00FFFFFF;
        if (dark) {
            BG = 0xFF000000; BG_BOTTOM = 0xFF000000;
            PANEL = 0xFF0D0D0D; PANEL2 = 0xFF161616; STROKE = 0xFF2B2B2B; DIM = 0xFF1F1F1F;
            TEXT = 0xFFF2F2F2; SUB = 0xFF8C8C8C; LINE = 0xFF222222;
            GLOW = 0xFFFFFFFF; GLOW_HALO = 0xFFFFFFFF;
            ACCENT = 0xFFF2F2F2; ACCENT_SOFT = 0xFF1A1A1A; ACCENT_MID = 0x80F2F2F2;
            ON_G = 0xFF000000; DLG = R.style.DlgDark;
            CAT_COLORS = new int[]{RED, 0xFFF2F2F2, 0xFFB0B0B0, 0xFF7A7A7A, 0xFF525252, 0xFF363636};
        } else {
            BG = 0xFFE9E9E6; BG_BOTTOM = 0xFFE9E9E6;
            PANEL = 0xFFF6F6F4; PANEL2 = 0xFFEDEDEA; STROKE = 0xFFCFCFCA; DIM = 0xFFDCDCD8;
            TEXT = 0xFF0F0F0F; SUB = 0xFF6F6F6B; LINE = 0xFFD6D6D2;
            GLOW = 0xFFFFFFFF; GLOW_HALO = 0xFF9A9A96;
            ACCENT = 0xFF0F0F0F; ACCENT_SOFT = 0xFFEDEDEA; ACCENT_MID = 0x800F0F0F;
            ON_G = 0xFFF6F6F4; DLG = R.style.DlgLight;
            CAT_COLORS = new int[]{RED, 0xFF0F0F0F, 0xFF555555, 0xFF8A8A86, 0xFFB0B0AC, 0xFFCACAC6};
        }
        G1 = TEXT; G2 = TEXT;
        DANGER = RED; DANGER_MID = 0x80D71921; WARN = RED; GOOD = TEXT;
        GLASS_TOP = PANEL2; GLASS_BOT = PANEL2; GLASS_STROKE = STROKE;
        COLLAR = TEXT; BELL = RED;
        BLOBS = new int[]{BG, BG, BG, BG};
    }

    /** Applies theme colours to an activity window. */
    public static void window(Activity a) {
        a.getWindow().setStatusBarColor(BG);
        a.getWindow().setNavigationBarColor(BG);
        a.getWindow().getDecorView().setSystemUiVisibility(dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    /** 0 = dot-matrix display face; otherwise Space Grotesk weights. */
    public static Typeface font(int weight) {
        if (weight == 0) return dot;
        return weight >= 700 ? f700 : weight >= 500 ? f500 : f400;
    }

    public static Typeface dotFont() { return dot; }

    public static int catColor(String cat) {
        for (int i = 0; i < Store.CATS.length; i++) if (Store.CATS[i].equals(cat)) return CAT_COLORS[i];
        return CAT_COLORS[5];
    }

    public static int alpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    /** Solid panel used for the bottom bar and floating buttons. */
    public static GradientDrawable frosted(float rDp) {
        GradientDrawable g = rounded(PANEL, rDp);
        g.setStroke(Math.max(1, dp(1)), STROKE);
        return g;
    }

    public static int dp(float v) { return Math.round(v * density); }
    public static float dpf(float v) { return v * density; }
    public static float sp(float v) { return v * scaled; }

    // ---------- builders ----------

    public static GradientDrawable rounded(int color, float rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(rDp));
        return g;
    }

    public static GradientDrawable outlined(int fill, int stroke, float rDp) {
        GradientDrawable g = rounded(fill, rDp);
        g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    /** Kept for old call sites: now a flat fill (Nothing has no gradients). */
    public static GradientDrawable gradient(int c1, int c2, float rDp) {
        return rounded(c1, rDp);
    }

    /** Inset sub-panel: slightly raised fill with a hairline edge. */
    public static GradientDrawable glass(float rDp) {
        return outlined(PANEL2, STROKE, rDp);
    }

    public static Drawable pressable(int color, float rDp) {
        return withRipple(rounded(color, rDp), rDp);
    }

    public static Drawable withRipple(Drawable content, float rDp) {
        int ripple = dark ? 0x22FFFFFF : 0x1A000000;
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, rounded(0xFF000000, rDp));
    }

    public static TextView text(Context c, CharSequence s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(font(bold ? 700 : 400));
        t.setIncludeFontPadding(true);
        return t;
    }

    /** Dot-matrix text, optionally glowing like the Glyph lights. */
    public static TextView dots(Context c, CharSequence s, float size, int color, boolean glow) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(dot);
        t.setIncludeFontPadding(false);
        t.setLetterSpacing(0.04f);
        if (glow && dark) t.setShadowLayer(dpf(size > 24 ? 9 : 5), 0, 0, alpha(color, 0x99));
        return t;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout.LayoutParams margins(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    /** Page title in the dot face with a red status pixel, like the camera dot on the phone. */
    public static View header(Context c, String title, String sub) {
        LinearLayout l = col(c);
        l.setPadding(dp(4), dp(22), dp(4), dp(14));
        LinearLayout tr = row(c);
        tr.setGravity(Gravity.BOTTOM);
        tr.addView(dots(c, title.toUpperCase(), 34, TEXT, true));
        View px = new View(c);
        px.setBackgroundColor(RED);
        LinearLayout.LayoutParams pp = lp(dp(7), dp(7));
        pp.setMargins(dp(8), 0, 0, dp(6));
        tr.addView(px, pp);
        l.addView(tr);
        if (sub != null) {
            TextView s = text(c, sub, 14, SUB, false);
            s.setPadding(0, dp(6), 0, 0);
            l.addView(s);
        }
        return l;
    }

    /** Section label in dots with a dotted rule running off to the right. */
    public static View section(Context c, String s) {
        LinearLayout r = row(c);
        r.setPadding(dp(6), dp(18), dp(6), dp(10));
        TextView t = dots(c, s.toUpperCase(), 14, SUB, false);
        t.setLetterSpacing(0.08f);
        r.addView(t);
        Widgets.Rule rule = new Widgets.Rule(c);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, dp(4), 1f);
        rp.setMargins(dp(12), 0, 0, 0);
        r.addView(rule, rp);
        return r;
    }

    private static LinearLayout panel(Context c, boolean pad) {
        LinearLayout l = col(c);
        l.setBackground(new Widgets.Panel());
        if (pad) l.setPadding(dp(20), dp(20), dp(20), dp(18));
        else l.setPadding(0, dp(8), 0, dp(6));
        l.setLayoutParams(margins(0, 0, 0, 14));
        l.setTag(PANEL_TAG);
        l.setClipToOutline(true);
        return l;
    }

    public static LinearLayout card(Context c) { return panel(c, true); }

    /** A panel with no padding; rows supply their own. */
    public static LinearLayout listCard(Context c) { return panel(c, false); }

    public static TextView button(Context c, String label, boolean primary, View.OnClickListener cl) {
        TextView b = text(c, label.toUpperCase(), 13, primary ? ON_G : TEXT, true);
        b.setLetterSpacing(0.08f);
        b.setGravity(Gravity.CENTER);
        b.setBackground(withRipple(primary ? rounded(TEXT, 26) : outlined(0x00000000, STROKE, 26), 26));
        b.setPadding(dp(20), dp(14), dp(20), dp(14));
        b.setOnClickListener(cl);
        return b;
    }

    public static TextView linkButton(Context c, String label, View.OnClickListener cl) {
        String l = label.startsWith("+") ? "+  " + label.substring(1).trim() : label;
        TextView b = text(c, l.toUpperCase(), 13, TEXT, true);
        b.setLetterSpacing(0.08f);
        b.setPadding(dp(20), dp(15), dp(20), dp(15));
        b.setBackground(pressable(CARD, 0));
        b.setOnClickListener(cl);
        return b;
    }

    /** Hairline divider made of fine dots. */
    public static View divider(Context c, int insetDp) {
        Widgets.Rule v = new Widgets.Rule(c);
        v.fine = true;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(2, dp(2)));
        p.setMargins(dp(Math.max(insetDp, 18)), 0, dp(18), 0);
        v.setLayoutParams(p);
        return v;
    }

    /** Row: [icon] title / subtitle ... value  > */
    public static LinearLayout listRow(Context c, Drawable icon, String title, String sub, String value, View.OnClickListener cl) {
        LinearLayout r = row(c);
        r.setPadding(dp(20), dp(13), dp(16), dp(13));
        r.setMinimumHeight(dp(58));
        if (icon != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ip = lp(dp(34), dp(34));
            ip.setMargins(0, 0, dp(14), 0);
            r.addView(iv, ip);
        }
        LinearLayout tx = col(c);
        tx.addView(text(c, title, 16, TEXT, false));
        if (sub != null && !sub.isEmpty()) {
            TextView st = text(c, sub, 13, SUB, false);
            st.setPadding(0, dp(2), 0, 0);
            tx.addView(st);
        }
        r.addView(tx, weight(1));
        if (value != null) {
            TextView v = dots(c, value.toUpperCase(), 15, SUB, false);
            v.setPadding(dp(8), 0, 0, 0);
            r.addView(v);
        }
        if (cl != null) {
            ImageView chev = new ImageView(c);
            chev.setImageDrawable(new Widgets.Glyph(Widgets.Glyph.CHEVRON, SUB, 0, 14));
            LinearLayout.LayoutParams cp = lp(dp(14), dp(14));
            cp.setMargins(dp(10), 0, 0, 0);
            r.addView(chev, cp);
            r.setBackground(pressable(CARD, 0));
            r.setOnClickListener(cl);
        }
        return r;
    }

    public static LinearLayout switchRow(Context c, String title, String sub, boolean on, final CompoundButton.OnCheckedChangeListener l) {
        return switchRow(c, null, title, sub, on, null, l);
    }

    /** Switch row with an optional icon and an optional extra view before the switch. */
    public static LinearLayout switchRow(Context c, Drawable icon, String title, String sub, boolean on, View extra,
                                         final CompoundButton.OnCheckedChangeListener l) {
        LinearLayout r = row(c);
        r.setPadding(dp(20), dp(12), dp(14), dp(12));
        r.setMinimumHeight(dp(58));
        if (icon != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ip = lp(dp(32), dp(32));
            ip.setMargins(0, 0, dp(14), 0);
            r.addView(iv, ip);
        }
        LinearLayout tx = col(c);
        tx.addView(text(c, title, 16, TEXT, false));
        if (sub != null) {
            TextView st = text(c, sub, 13, SUB, false);
            st.setPadding(0, dp(2), dp(8), 0);
            tx.addView(st);
        }
        r.addView(tx, weight(1));
        if (extra != null) r.addView(extra);
        final Switch sw = new Switch(c);
        tint(sw);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener(l);
        r.addView(sw);
        r.setBackground(pressable(CARD, 0));
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { sw.toggle(); }
        });
        return r;
    }

    public static View chip(Context c, String label, boolean on, View.OnClickListener cl) {
        TextView t = dots(c, label.toUpperCase(), 14, on ? ON_G : SUB, false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(withRipple(on ? rounded(TEXT, 20) : outlined(0x00000000, STROKE, 20), 20));
        t.setPadding(dp(4), dp(10), dp(4), dp(10));
        t.setOnClickListener(cl);
        return t;
    }

    /** Small outlined pill used for inline actions like "MOVE". */
    public static TextView pill(Context c, String label, View.OnClickListener cl) {
        TextView t = dots(c, label.toUpperCase(), 12, SUB, false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(withRipple(outlined(0x00000000, STROKE, 14), 14));
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setOnClickListener(cl);
        return t;
    }

    public static void tint(Switch sw) {
        int[][] st = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(st, new int[]{0xFFFFFFFF, dark ? 0xFF9A9A9A : 0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(st, new int[]{RED, dark ? 0xFF2E2E2E : 0xFFC9C9C5}));
        sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
    }

    public static TextView empty(Context c, String s) {
        TextView t = text(c, s, 14, SUB, false);
        t.setPadding(dp(20), dp(14), dp(20), dp(14));
        return t;
    }

    public static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }

    // ---------- dialogs ----------

    public interface Done { void run(String value); }
    public interface AppsDone { void run(List<String> pkgs); }
    public interface LimitDone { void save(int wd, int we, int action); void remove(); }

    /** Builder whose dialogs pick up the dot title and grotesk buttons. */
    public static AlertDialog.Builder dlg(Context c) {
        return new AlertDialog.Builder(c, DLG) {
            @Override
            public AlertDialog create() {
                final AlertDialog d = super.create();
                d.setOnShowListener(new DialogInterface.OnShowListener() {
                    public void onShow(DialogInterface di) { styleDialog(d); }
                });
                return d;
            }
        };
    }

    public static void styleDialog(AlertDialog d) {
        try {
            TextView title = d.findViewById(d.getContext().getResources().getIdentifier("alertTitle", "id", "android"));
            if (title != null) {
                title.setTypeface(dot);
                title.setTextSize(22);
                title.setTextColor(TEXT);
            }
            TextView msg = d.findViewById(android.R.id.message);
            if (msg != null) { msg.setTypeface(f400); msg.setTextColor(SUB); }
            int[] ids = {AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL};
            for (int id : ids) {
                android.widget.Button b = d.getButton(id);
                if (b == null) continue;
                b.setTypeface(f700);
                b.setLetterSpacing(0.08f);
                b.setTextColor(id == AlertDialog.BUTTON_POSITIVE ? RED : TEXT);
            }
        } catch (Exception ignored) { }
    }

    private static LinearLayout pad(Context c) {
        LinearLayout l = col(c);
        l.setPadding(dp(24), dp(8), dp(24), dp(4));
        return l;
    }

    public static void showKeyboard(AlertDialog d) {
        if (d.getWindow() != null)
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    public static EditText pinField(Context c) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        e.setGravity(Gravity.CENTER);
        e.setTextSize(28);
        e.setTypeface(dot);
        e.setLetterSpacing(0.4f);
        e.setTextColor(TEXT);
        e.setBackgroundTintList(ColorStateList.valueOf(RED));
        return e;
    }

    private static EditText field(Context c) {
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setTextColor(TEXT);
        e.setHintTextColor(SUB);
        e.setTypeface(f500);
        e.setBackgroundTintList(ColorStateList.valueOf(RED));
        return e;
    }

    /** Asks for the PIN, then runs onOk. Runs straight away if no PIN is set. */
    public static void askPin(final Activity a, String why, final Runnable onOk) {
        final Store s = Store.get(a);
        if (!s.pinSet()) { onOk.run(); return; }
        LinearLayout l = pad(a);
        l.addView(text(a, why, 14, SUB, false));
        final EditText e = pinField(a);
        l.addView(e);
        final AlertDialog d = dlg(a).setTitle("Enter PIN").setView(l)
                .setPositiveButton("Unlock", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            public void onShow(DialogInterface di) {
                styleDialog(d);
                d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (s.checkPin(e.getText().toString())) {
                            unlockedUntil = System.currentTimeMillis() + 5 * 60000L;
                            d.dismiss();
                            onOk.run();
                        } else {
                            e.setText("");
                            e.setError("Wrong PIN");
                        }
                    }
                });
            }
        });
        showKeyboard(d);
        d.show();
    }

    /** Runs r, asking for the PIN first if changes are protected. */
    public static void guard(Activity a, Runnable r) {
        Store s = Store.get(a);
        if (s.pinSet() && s.pinChanges && System.currentTimeMillis() > unlockedUntil)
            askPin(a, "Your settings are PIN protected.", r);
        else r.run();
    }

    public static void newPin(final Activity a, final Runnable done) {
        LinearLayout l = pad(a);
        l.addView(text(a, "Choose a 4–8 digit PIN. Whoever knows it can change limits, extend time and pause Tempo.", 14, SUB, false));
        final EditText e1 = pinField(a);
        e1.setHint("New PIN");
        final EditText e2 = pinField(a);
        e2.setHint("Repeat PIN");
        l.addView(e1);
        l.addView(e2);
        final AlertDialog d = dlg(a).setTitle("Set PIN").setView(l)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            public void onShow(DialogInterface di) {
                styleDialog(d);
                d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        String p1 = e1.getText().toString(), p2 = e2.getText().toString();
                        if (p1.length() < 4) { e1.setError("At least 4 digits"); return; }
                        if (!p1.equals(p2)) { e2.setError("PINs don't match"); return; }
                        Store.get(a).setPin(p1);
                        unlockedUntil = System.currentTimeMillis() + 5 * 60000L;
                        d.dismiss();
                        toast(a, "PIN saved");
                        done.run();
                    }
                });
            }
        });
        showKeyboard(d);
        d.show();
    }

    public static void input(Activity a, String title, String msg, String hint, final Done done) {
        LinearLayout l = pad(a);
        if (msg != null) l.addView(text(a, msg, 14, SUB, false));
        final EditText e = field(a);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        l.addView(e);
        AlertDialog d = dlg(a).setTitle(title).setView(l)
                .setPositiveButton("Add", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface di, int w) {
                        String v = e.getText().toString().trim();
                        if (!v.isEmpty()) done.run(v);
                    }
                }).setNegativeButton("Cancel", null).create();
        showKeyboard(d);
        d.show();
    }

    public static void choose(Activity a, String title, String[] items, int checked, final Done done) {
        dlg(a).setTitle(title).setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                d.dismiss();
                done.run(String.valueOf(which));
            }
        }).setNegativeButton("Cancel", null).show();
    }

    public interface ActionDone { void run(int action); }

    /** Picks what happens when a limit is reached, strictest option first. */
    public static void chooseAction(final Activity a, String title, int current, boolean withDefault, final ActionDone done) {
        final int n = Store.ACTION_ORDER.length + (withDefault ? 1 : 0);
        final int[] vals = new int[n];
        String[] items = new String[n];
        int i = 0, sel = -1;
        if (withDefault) {
            vals[0] = Store.ACT_DEFAULT;
            items[0] = "Use default (" + Store.ACTION_SHORT[Store.get(a).defaultAction] + ")";
            i = 1;
        }
        for (int act : Store.ACTION_ORDER) {
            vals[i] = act;
            items[i] = Store.ACTION_NAMES[act];
            i++;
        }
        for (int k = 0; k < n; k++) if (vals[k] == current) sel = k;
        choose(a, title, items, sel, new Done() {
            public void run(String v) { done.run(vals[Integer.parseInt(v)]); }
        });
    }

    public static void confirm(Activity a, String title, String msg, String yes, final Runnable r) {
        dlg(a).setTitle(title).setMessage(msg).setPositiveButton(yes, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int w) { r.run(); }
        }).setNegativeButton("Cancel", null).show();
    }

    public static void info(Activity a, String title, String msg) {
        dlg(a).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show();
    }

    // ---------- duration picker ----------

    public static class Duration extends LinearLayout {
        final NumberPicker hp, mp;

        public Duration(Context c, int minutes) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            hp = new NumberPicker(c);
            hp.setMinValue(0);
            hp.setMaxValue(16);
            mp = new NumberPicker(c);
            String[] mins = new String[12];
            for (int i = 0; i < 12; i++) mins[i] = String.format("%02d", i * 5);
            mp.setMinValue(0);
            mp.setMaxValue(11);
            mp.setDisplayedValues(mins);
            int m = Math.max(0, minutes);
            hp.setValue(Math.min(16, m / 60));
            mp.setValue(Math.min(11, (m % 60) / 5));
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                hp.setTextColor(TEXT); mp.setTextColor(TEXT);
            }
            addView(hp);
            addView(dots(c, "H", 18, SUB, false));
            TextView gap = new TextView(c);
            gap.setWidth(dp(18));
            addView(gap);
            addView(mp);
            addView(dots(c, "M", 18, SUB, false));
        }

        public int minutes() { return hp.getValue() * 60 + mp.getValue() * 5; }
    }

    /** "Keep it under" picker for the daily screen time goal. 0 = off. */
    public static void editGoal(Activity a, int current, final ActionDone done) {
        LinearLayout l = pad(a);
        l.addView(text(a, "Pick the most screen time you want in a day. Tempo shows how close you are and lets you know when you go over.", 14, SUB, false));
        final Duration d = new Duration(a, current > 0 ? current : 180);
        LinearLayout.LayoutParams dp0 = margins(0, 10, 0, 0);
        l.addView(d, dp0);
        AlertDialog.Builder b = dlg(a).setTitle("Keep it under").setView(l)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface di, int w) { done.run(Math.max(5, d.minutes())); }
                }).setNegativeButton("Cancel", null);
        if (current > 0) b.setNeutralButton("Turn off", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface di, int w) { done.run(0); }
        });
        b.show();
    }

    /** Edits weekday + weekend minutes and the action. Pass wd/we = -1 for "no limit". */
    public static void editLimit(final Activity a, String title, int wd, int we, int action, boolean canRemove,
                                 boolean showAction, final LimitDone done) {
        LinearLayout l = pad(a);
        final boolean[] same = {wd == we};
        final Switch sameSw = new Switch(a);
        sameSw.setText("Same limit every day");
        sameSw.setTextColor(TEXT);
        sameSw.setTextSize(15);
        sameSw.setChecked(same[0]);
        tint(sameSw);
        sameSw.setTypeface(f500);
        sameSw.setPadding(0, dp(8), 0, dp(8));
        l.addView(sameSw);

        final TextView wdLabel = dots(a, same[0] ? "EVERY DAY" : "WEEKDAYS", 14, SUB, false);
        wdLabel.setPadding(0, dp(12), 0, 0);
        l.addView(wdLabel);
        final Duration wdP = new Duration(a, wd < 0 ? 60 : wd);
        l.addView(wdP);
        final TextView weLabel = dots(a, "WEEKENDS", 14, SUB, false);
        weLabel.setPadding(0, dp(12), 0, 0);
        final Duration weP = new Duration(a, we < 0 ? (wd < 0 ? 120 : wd) : we);
        l.addView(weLabel);
        l.addView(weP);
        weLabel.setVisibility(same[0] ? View.GONE : View.VISIBLE);
        weP.setVisibility(same[0] ? View.GONE : View.VISIBLE);
        sameSw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                same[0] = on;
                wdLabel.setText(on ? "EVERY DAY" : "WEEKDAYS");
                weLabel.setVisibility(on ? View.GONE : View.VISIBLE);
                weP.setVisibility(on ? View.GONE : View.VISIBLE);
            }
        });
        TextView hint = text(a, "Set 0h 00m to block it completely on those days.", 12, SUB, false);
        hint.setPadding(0, dp(6), 0, 0);
        l.addView(hint);

        final int[] act = {action};
        if (showAction) {
            final LinearLayout box = col(a);
            box.setBackground(withRipple(outlined(0x00000000, STROKE, 16), 16));
            box.setPadding(dp(14), dp(12), dp(14), dp(12));
            final TextView actT = dots(a, "", 14, TEXT, false);
            final TextView actS = text(a, "", 12, SUB, false);
            actS.setPadding(0, dp(3), 0, 0);
            box.addView(dots(a, "WHEN REACHED", 11, SUB, false));
            box.addView(actT);
            box.addView(actS);
            final Runnable upd = new Runnable() {
                public void run() {
                    int eff = act[0] < 0 ? Store.get(a).defaultAction : act[0];
                    actT.setText(((act[0] < 0 ? "DEFAULT · " : "") + Store.ACTION_SHORT[eff]).toUpperCase());
                    actT.setTextColor(eff == Store.ACT_LOCKED ? RED : TEXT);
                    actS.setText(Store.ACTION_HELP[eff]);
                }
            };
            upd.run();
            box.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    chooseAction(a, "When this limit is reached", act[0], true, new ActionDone() {
                        public void run(int v2) { act[0] = v2; upd.run(); }
                    });
                }
            });
            l.addView(box, margins(0, 16, 0, 8));
        }

        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(l);
        AlertDialog.Builder b = dlg(a).setTitle(title).setView(sv)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        int m1 = wdP.minutes();
                        int m2 = same[0] ? m1 : weP.minutes();
                        done.save(m1, m2, act[0]);
                    }
                }).setNegativeButton("Cancel", null);
        if (canRemove) b.setNeutralButton("Remove", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int w) { done.remove(); }
        });
        b.show();
    }

    // ---------- app picker ----------

    public static void pickApps(final Activity a, String title, final Set<String> preselected, final boolean multi,
                                final Set<String> hide, final AppsDone done) {
        final LinearLayout l = col(a);
        l.setPadding(dp(16), dp(4), dp(16), 0);
        final EditText search = field(a);
        search.setHint("Search apps");
        l.addView(search);
        final ProgressBar pb = new ProgressBar(a);
        pb.setIndeterminateTintList(ColorStateList.valueOf(RED));
        l.addView(pb);
        final ListView lv = new ListView(a);
        lv.setDivider(null);
        l.addView(lv, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));

        final LinkedHashSet<String> chosen = new LinkedHashSet<>(preselected == null ? new HashSet<String>() : preselected);
        final List<String> all = new ArrayList<>();
        final List<String> shown = new ArrayList<>();

        final BaseAdapter ad = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) {
                String p = shown.get(i);
                LinearLayout r = row(a);
                r.setPadding(dp(4), dp(9), dp(4), dp(9));
                ImageView iv = new ImageView(a);
                iv.setImageDrawable(Usage.icon(a, p));
                LinearLayout.LayoutParams ip = lp(dp(32), dp(32));
                ip.setMargins(0, 0, dp(14), 0);
                r.addView(iv, ip);
                r.addView(text(a, Usage.label(a, p), 16, TEXT, false), weight(1));
                if (multi) {
                    Widgets.Check cb = new Widgets.Check(a);
                    cb.on = chosen.contains(p);
                    r.addView(cb, lp(dp(22), dp(22)));
                }
                return r;
            }
        };
        lv.setAdapter(ad);

        final Runnable filter = new Runnable() {
            public void run() {
                String q = search.getText().toString().trim().toLowerCase();
                shown.clear();
                for (String p : all) if (q.isEmpty() || Usage.label(a, p).toLowerCase().contains(q)) shown.add(p);
                ad.notifyDataSetChanged();
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { }
            public void afterTextChanged(Editable e) { filter.run(); }
        });

        AlertDialog.Builder b = dlg(a).setTitle(title).setView(l).setNegativeButton("Cancel", null);
        if (multi) b.setPositiveButton("Done", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int w) { done.run(new ArrayList<>(chosen)); }
        });
        final AlertDialog d = b.create();
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int pos, long id) {
                String p = shown.get(pos);
                if (multi) {
                    if (!chosen.remove(p)) chosen.add(p);
                    ad.notifyDataSetChanged();
                } else {
                    d.dismiss();
                    ArrayList<String> one = new ArrayList<>();
                    one.add(p);
                    done.run(one);
                }
            }
        });
        d.show();

        new Thread(new Runnable() {
            public void run() {
                final List<String> apps = Usage.launchable(a);
                for (String p : apps) Usage.icon(a, p);
                a.runOnUiThread(new Runnable() {
                    public void run() {
                        all.clear();
                        for (String p : apps) if (hide == null || !hide.contains(p)) all.add(p);
                        pb.setVisibility(View.GONE);
                        filter.run();
                    }
                });
            }
        }).start();
    }
}
