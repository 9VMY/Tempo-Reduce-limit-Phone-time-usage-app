package com.tempo.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen "time's up" screen shown over a blocked app or site. */
public class BlockActivity extends Activity {

    private Store s;
    private int kind, action;
    private String key, target;
    private boolean site;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        s = Store.get(this);
        build(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        build(i);
    }

    private void build(Intent in) {
        kind = in.getIntExtra("kind", 0);
        action = in.getIntExtra("action", Store.ACT_STRICT);
        key = in.getStringExtra("key");
        target = in.getStringExtra("target");
        site = in.getBooleanExtra("site", false);
        if (key == null) key = "";
        String title = in.getStringExtra("title");
        String msg = in.getStringExtra("msg");

        Ui.window(this);
        handler.removeCallbacksAndMessages(null);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.addView(new Widgets.Backdrop(this), new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout root = Ui.col(this);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(Ui.dp(24), Ui.dp(28), Ui.dp(24), Ui.dp(28));
        frame.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));

        boolean shortsKind = kind == Rules.K_SHORTS;
        boolean limitKind = kind == Rules.K_APP_LIMIT || kind == Rules.K_CAT_LIMIT || kind == Rules.K_SITE_LIMIT;
        int mood = kind == Rules.K_DOWNTIME || kind == Rules.K_SESSION || limitKind ? Widgets.Cat.SLEEPY
                : kind == Rules.K_TAMPER ? Widgets.Cat.NORMAL : Widgets.Cat.OOPS;
        String bigTitle = limitKind ? "Time for a break~" : title;
        String body = limitKind ? title + ". " + msg : msg;

        View spacerTop = new View(this);
        root.addView(spacerTop, new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout panel = Ui.col(this);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        Widgets.Panel pbg = new Widgets.Panel();
        pbg.redPixel = true;
        panel.setBackground(pbg);
        panel.setPadding(Ui.dp(22), Ui.dp(30), Ui.dp(22), Ui.dp(26));
        android.widget.FrameLayout catBox = new android.widget.FrameLayout(this);
        catBox.setBackground(Ui.glass(22));
        catBox.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        catBox.addView(new Widgets.Cat(this, mood), new android.widget.FrameLayout.LayoutParams(-1, -1));
        panel.addView(catBox, Ui.lp(Ui.dp(132), Ui.dp(118)));
        TextView t = Ui.dots(this, (bigTitle == null ? "Time's up" : bigTitle).replace("~", "").toUpperCase(), 26, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(12), 0, Ui.dp(8));
        panel.addView(t);
        TextView m = Ui.text(this, body == null ? "" : body, 15, Ui.SUB, false);
        m.setGravity(Gravity.CENTER);
        m.setLineSpacing(0, 1.2f);
        panel.addView(m);
        if (shortsKind) {
            TextView tip = Ui.text(this, "Try instead: a glass of water, a stretch, or texting a friend", 13, Ui.RED, true);
            tip.setGravity(Gravity.CENTER);
            tip.setPadding(0, Ui.dp(14), 0, 0);
            panel.addView(tip);
        }
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        // the panel drops in and clunks into place
        panel.setTranslationY(Ui.dp(80));
        panel.setAlpha(0);
        panel.animate().translationY(0).alpha(1).setDuration(560).setStartDelay(60)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.3f)).start();

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1.2f));

        boolean isLimit = kind == Rules.K_APP_LIMIT || kind == Rules.K_CAT_LIMIT || kind == Rules.K_SITE_LIMIT;
        LinearLayout buttons = Ui.col(this);
        root.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (isLimit && action == Store.ACT_LOCKED) {
            TextView sn = Ui.text(this, "No extensions on this limit. It unlocks at midnight.", 13, Ui.SUB, false);
            sn.setGravity(Gravity.CENTER);
            sn.setPadding(0, 0, 0, Ui.dp(14));
            buttons.addView(sn);
        } else if (isLimit && action == Store.ACT_EXTEND) {
            LinearLayout r = Ui.row(this);
            TextView b5 = Ui.button(this, "+5 min", false, new View.OnClickListener() {
                public void onClick(View v) { extend(5); }
            });
            TextView b15 = Ui.button(this, "+15 min", false, new View.OnClickListener() {
                public void onClick(View v) { extend(15); }
            });
            LinearLayout.LayoutParams p1 = Ui.weight(1);
            p1.setMargins(0, 0, Ui.dp(6), 0);
            LinearLayout.LayoutParams p2 = Ui.weight(1);
            p2.setMargins(Ui.dp(6), 0, 0, 0);
            r.addView(b5, p1);
            r.addView(b15, p2);
            buttons.addView(r, Ui.margins(0, 0, 0, 12));
        } else if (isLimit && s.pinSet()) {
            buttons.addView(Ui.button(this, "Extend 15 minutes with PIN", false, new View.OnClickListener() {
                public void onClick(View v) {
                    Ui.askPin(BlockActivity.this, "A PIN is needed to extend this limit.", new Runnable() {
                        public void run() { extend(15); }
                    });
                }
            }), Ui.margins(0, 0, 0, 12));
        } else if (!isLimit && s.pinSet()) {
            final boolean tamper = kind == Rules.K_TAMPER;
            buttons.addView(Ui.button(this, tamper ? "Unlock for 10 minutes" : "Allow 15 minutes with PIN", false,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            Ui.askPin(BlockActivity.this, "Enter your PIN to continue.", new Runnable() {
                                public void run() {
                                    s.allowFor(key, (tamper ? 10 : 15) * 60000L);
                                    reopen();
                                }
                            });
                        }
                    }), Ui.margins(0, 0, 0, 12));
        } else if (kind == Rules.K_DOWNTIME) {
            buttons.addView(Ui.button(this, "15 more minutes", false, new View.OnClickListener() {
                public void onClick(View v) { s.allowFor("downtime", 15 * 60000L); reopen(); }
            }), Ui.margins(0, 0, 0, 12));
        } else if (isLimit && action == Store.ACT_STRICT) {
            TextView sn = Ui.text(this, "Strict limit. Set a PIN in Tempo if you want to be able to extend it.", 13, Ui.SUB, false);
            sn.setGravity(Gravity.CENTER);
            sn.setPadding(0, 0, 0, Ui.dp(14));
            buttons.addView(sn);
        }

        if (kind == Rules.K_DOWNTIME || kind == Rules.K_SESSION || kind == Rules.K_APP_LIMIT || kind == Rules.K_CAT_LIMIT) {
            TextView note = Ui.text(this, "Exempt apps still work", 12, Ui.SUB, false);
            note.setGravity(Gravity.CENTER);
            note.setPadding(0, Ui.dp(6), 0, 0);
            buttons.addView(note);
        }
        // close (x) in the top corner: the screen stays until you tap it
        android.widget.ImageView x = new android.widget.ImageView(this);
        x.setImageDrawable(new Widgets.Glyph(Widgets.Glyph.CLOSE, Ui.TEXT, 0, 16));
        x.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        x.setBackground(Ui.withRipple(Ui.frosted(24), 24));
        x.setElevation(Ui.dp(6));
        x.setContentDescription("Close");
        x.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { goHome(); }
        });
        android.widget.FrameLayout.LayoutParams xp = new android.widget.FrameLayout.LayoutParams(Ui.dp(48), Ui.dp(48), Gravity.TOP | Gravity.END);
        xp.setMargins(0, Ui.dp(40), Ui.dp(18), 0);
        frame.addView(x, xp);
        setContentView(frame);
    }

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean closeReady = true;

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void extend(int min) {
        s.addExt(key, min);
        Ui.toast(this, "+" + min + " minutes added");
        reopen();
    }

    /** Return to what the person was doing. */
    private void reopen() {
        if (!site && kind != Rules.K_TAMPER && kind != Rules.K_STORE && target != null) {
            Intent li = getPackageManager().getLaunchIntentForPackage(target);
            if (li != null) {
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(li); } catch (Exception ignored) { }
            }
        }
        finish();
    }

    private void goHome() {
        Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(h); } catch (Exception ignored) { }
        finish();
    }

    @Override
    public void onBackPressed() { goHome(); }
}
