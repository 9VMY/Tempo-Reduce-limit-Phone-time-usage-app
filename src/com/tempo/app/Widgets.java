package com.tempo.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;

import java.util.HashMap;

/**
 * Hand-drawn views in the Nothing style: dot-matrix everything, panels held together by
 * rivets and linkage rods, and narrow glowing light strips.
 */
public class Widgets {

    // =====================================================================
    // dot matrix helpers
    // =====================================================================

    /** 5x7 dot font for the round display. */
    static final HashMap<Character, String[]> FONT = new HashMap<>();
    static {
        FONT.put('0', new String[]{".XXX.", "X...X", "X..XX", "X.X.X", "XX..X", "X...X", ".XXX."});
        FONT.put('1', new String[]{"..X..", ".XX..", "..X..", "..X..", "..X..", "..X..", ".XXX."});
        FONT.put('2', new String[]{".XXX.", "X...X", "....X", "...X.", "..X..", ".X...", "XXXXX"});
        FONT.put('3', new String[]{"XXXXX", "...X.", "..X..", "...X.", "....X", "X...X", ".XXX."});
        FONT.put('4', new String[]{"...X.", "..XX.", ".X.X.", "X..X.", "XXXXX", "...X.", "...X."});
        FONT.put('5', new String[]{"XXXXX", "X....", "XXXX.", "....X", "....X", "X...X", ".XXX."});
        FONT.put('6', new String[]{"..XX.", ".X...", "X....", "XXXX.", "X...X", "X...X", ".XXX."});
        FONT.put('7', new String[]{"XXXXX", "....X", "...X.", "..X..", ".X...", ".X...", ".X..."});
        FONT.put('8', new String[]{".XXX.", "X...X", "X...X", ".XXX.", "X...X", "X...X", ".XXX."});
        FONT.put('9', new String[]{".XXX.", "X...X", "X...X", ".XXXX", "....X", "...X.", ".XX.."});
        FONT.put('H', new String[]{"X...X", "X...X", "X...X", "XXXXX", "X...X", "X...X", "X...X"});
        FONT.put('M', new String[]{"X...X", "XX.XX", "X.X.X", "X.X.X", "X...X", "X...X", "X...X"});
        FONT.put(':', new String[]{"...", ".X.", ".X.", "...", ".X.", ".X.", "..."});
        FONT.put('-', new String[]{"....", "....", "....", "XXXX", "....", "....", "...."});
        FONT.put('<', new String[]{"...X", "..X.", ".X..", "X...", ".X..", "..X.", "...X"});
        FONT.put(' ', new String[]{"..", "..", "..", "..", "..", "..", ".."});
    }

    /** Lays a string out as a grid of lit cells. Returns [rows][cols]. */
    static boolean[][] render(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            String[] g = FONT.get(s.charAt(i));
            if (g == null) continue;
            w += g[0].length() + (i < s.length() - 1 ? 1 : 0);
        }
        boolean[][] out = new boolean[7][Math.max(1, w)];
        int x = 0;
        for (int i = 0; i < s.length(); i++) {
            String[] g = FONT.get(s.charAt(i));
            if (g == null) continue;
            for (int r = 0; r < 7; r++)
                for (int c = 0; c < g[r].length(); c++)
                    if (g[r].charAt(c) == 'X') out[r][x + c] = true;
            x += g[0].length() + 1;
        }
        return out;
    }

    /** Draws a lit dot with a soft halo, like a Glyph LED. */
    static void led(Canvas c, Paint p, float x, float y, float r, int color, boolean halo) {
        if (halo && Ui.dark) {
            p.setColor(Ui.alpha(color, 0x2A));
            c.drawCircle(x, y, r * 2.1f, p);
            p.setColor(Ui.alpha(color, 0x40));
            c.drawCircle(x, y, r * 1.5f, p);
        }
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    /** Narrow glowing light strip (horizontal if w > h). */
    static void strip(Canvas c, Paint p, RectF r, float alpha) {
        int a = Math.round(255 * alpha);
        if (a <= 0) return;
        float rad = Math.min(r.width(), r.height()) / 2f;
        float g = Ui.dpf(1.6f);
        for (int k = 3; k >= 1; k--) {
            p.setColor(Ui.alpha(Ui.GLOW_HALO, Math.round((Ui.dark ? 0x22 : 0x1C) * alpha * (4 - k) / 2f)));
            RectF o = new RectF(r.left - g * k, r.top - g * k, r.right + g * k, r.bottom + g * k);
            c.drawRoundRect(o, rad + g * k, rad + g * k, p);
        }
        p.setColor(Ui.alpha(Ui.GLOW, a));
        c.drawRoundRect(r, rad, rad, p);
        if (!Ui.dark) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, Ui.dpf(0.7f)));
            p.setColor(Ui.alpha(Ui.STROKE, a));
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    /** A screw head with a slot, turned by the given angle. */
    static void screw(Canvas c, Paint p, float x, float y, float r, float angle) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.PANEL2);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, Ui.dpf(0.9f)));
        p.setColor(Ui.STROKE);
        c.drawCircle(x, y, r, p);
        double a = Math.toRadians(angle);
        float dx = (float) Math.cos(a) * r * 0.62f, dy = (float) Math.sin(a) * r * 0.62f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1, Ui.dpf(1.1f)));
        p.setColor(Ui.SUB);
        c.drawLine(x - dx, y - dy, x + dx, y + dy, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Global screw angle, turned in ratchet steps as you scroll. */
    static float screwAngle = 20;

    // =====================================================================
    // Panel: the card background
    // =====================================================================

    public static class Panel extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float r = Ui.dpf(22);
        public boolean redPixel = false;
        public float glow = 1f;

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float h1 = Ui.dpf(1);
            RectF box = new RectF(b.left + h1 / 2, b.top + h1 / 2, b.right - h1 / 2, b.bottom - h1 / 2);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.PANEL);
            c.drawRoundRect(box, r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, h1));
            p.setColor(Ui.STROKE);
            c.drawRoundRect(box, r, r, p);
            p.setStyle(Paint.Style.FILL);

            // screws in the corners
            float sr = Ui.dpf(3.2f), si = Ui.dpf(11);
            screw(c, p, box.left + si, box.top + si, sr, screwAngle);
            screw(c, p, box.right - si, box.top + si, sr, screwAngle + 50);
            screw(c, p, box.left + si, box.bottom - si, sr, screwAngle + 100);
            screw(c, p, box.right - si, box.bottom - si, sr, screwAngle + 150);

            // narrow glyph light strip along the top edge
            float len = Math.min(Ui.dpf(64), box.width() * 0.2f);
            float x0 = box.left + Ui.dpf(26);
            strip(c, p, new RectF(x0, box.top + Ui.dpf(5), x0 + len, box.top + Ui.dpf(7.4f)), glow);
            // a second short segment, like the broken glyph lines
            strip(c, p, new RectF(x0 + len + Ui.dpf(6), box.top + Ui.dpf(5), x0 + len + Ui.dpf(14), box.top + Ui.dpf(7.4f)), glow * 0.8f);

            if (redPixel) {
                p.setColor(Ui.RED);
                float s = Ui.dpf(6);
                c.drawRect(box.right - Ui.dpf(26) - s, box.top + Ui.dpf(8), box.right - Ui.dpf(26), box.top + Ui.dpf(8) + s, p);
            }
        }

        @Override
        public void getOutline(Outline o) {
            o.setRoundRect(getBounds(), r);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    // =====================================================================
    // Rig: a column that bolts panels together with linkage rods
    // =====================================================================

    public static class Rig extends LinearLayout {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float phase = 0;
        private ValueAnimator anim;
        private int lastStep = Integer.MIN_VALUE;

        public Rig(Context c) {
            super(c);
            setOrientation(VERTICAL);
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
        }

        static boolean isPanel(View v) {
            return v.getVisibility() == VISIBLE && v.getTag() == Ui.PANEL_TAG;
        }

        /** Called as the page scrolls: rods slide and screws ratchet round. */
        public void setScroll(int y) {
            phase = y;
            int step = y / Ui.dp(24);
            if (step != lastStep) {
                lastStep = step;
                screwAngle = 20 + step * 30;
                for (int i = 0; i < getChildCount(); i++) {
                    View v = getChildAt(i);
                    if (isPanel(v)) v.invalidate();
                }
            }
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            View prev = null;
            boolean adjacent = false;
            int link = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (v.getVisibility() != VISIBLE) continue;
                if (isPanel(v)) {
                    if (prev != null) drawLink(c, prev, v, adjacent, link++);
                    prev = v;
                    adjacent = true;
                } else if (prev != null && v.getHeight() > 0) {
                    adjacent = false;
                }
            }
        }

        private void drawLink(Canvas c, View a, View b, boolean adjacent, int idx) {
            float bite = Ui.dpf(12);
            float y0 = a.getBottom() + a.getTranslationY() - bite;
            float y1 = b.getTop() + b.getTranslationY() + bite;
            if (y1 <= y0) return;
            float alpha = Math.min(a.getAlpha(), b.getAlpha());
            if (alpha <= 0.02f) return;
            float right = getWidth() - getPaddingRight();
            rod(c, right - Ui.dpf(40) + a.getTranslationX(), y0, right - Ui.dpf(40) + b.getTranslationX(), y1, alpha, idx * 37);
            if (adjacent) {
                float left = getPaddingLeft();
                rod(c, left + Ui.dpf(40) + a.getTranslationX(), y0, left + Ui.dpf(40) + b.getTranslationX(), y1, alpha, idx * 53 + 17);
            }
        }

        private void rod(Canvas c, float x0, float y0, float x1, float y1, float alpha, int seed) {
            int a = Math.round(alpha * 255);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Ui.dpf(8));
            p.setColor(Ui.alpha(Ui.STROKE, a));
            c.drawLine(x0, y0, x1, y1, p);
            p.setStrokeWidth(Ui.dpf(5.6f));
            p.setColor(Ui.alpha(Ui.PANEL2, a));
            c.drawLine(x0, y0, x1, y1, p);

            // sliding piston light inside the rod
            float len = (float) Math.hypot(x1 - x0, y1 - y0);
            if (len > Ui.dpf(20)) {
                float seg = Math.min(Ui.dpf(14), len * 0.35f);
                float travel = len - seg - Ui.dpf(10);
                float t = travel <= 0 ? 0 : ((phase * 0.6f + seed) % (2 * travel));
                if (t > travel) t = 2 * travel - t;   // ping-pong
                float s0 = Ui.dpf(5) + t, s1 = s0 + seg;
                float ux = (x1 - x0) / len, uy = (y1 - y0) / len;
                p.setStrokeWidth(Ui.dpf(4.5f));
                p.setColor(Ui.alpha(Ui.GLOW_HALO, Math.round(alpha * (Ui.dark ? 0x30 : 0x24))));
                c.drawLine(x0 + ux * s0, y0 + uy * s0, x0 + ux * s1, y0 + uy * s1, p);
                p.setStrokeWidth(Ui.dpf(2));
                p.setColor(Ui.alpha(Ui.dark ? Ui.GLOW : Ui.TEXT, Math.round(alpha * (Ui.dark ? 230 : 120))));
                c.drawLine(x0 + ux * s0, y0 + uy * s0, x0 + ux * s1, y0 + uy * s1, p);
            }
            p.setStyle(Paint.Style.FILL);
            int saved = p.getAlpha();
            // rivets at each end
            for (int k = 0; k < 2; k++) {
                float x = k == 0 ? x0 : x1, y = k == 0 ? y0 : y1;
                p.setColor(Ui.alpha(Ui.PANEL2, a));
                c.drawCircle(x, y, Ui.dpf(5.2f), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1, Ui.dpf(1)));
                p.setColor(Ui.alpha(Ui.STROKE, a));
                c.drawCircle(x, y, Ui.dpf(5.2f), p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.alpha(Ui.SUB, a));
                c.drawCircle(x, y, Ui.dpf(1.6f), p);
            }
            p.setAlpha(saved);
        }

        /** Panels slide in one after another and clunk into place; the rods stretch like pistons. */
        public void enter(final int dir) {
            if (anim != null) anim.cancel();
            final int n = getChildCount();
            final float dx = Ui.dpf(54) * dir, dy = dir == 0 ? Ui.dpf(46) : Ui.dpf(22);
            final long stagger = 42, dur = 520;
            final long total = dur + stagger * Math.min(n, 12);
            for (int i = 0; i < n; i++) {
                View v = getChildAt(i);
                v.setTranslationX(dx);
                v.setTranslationY(dy);
                v.setAlpha(0);
            }
            final OvershootInterpolator clunk = new OvershootInterpolator(1.35f);
            anim = ValueAnimator.ofFloat(0, 1);
            anim.setDuration(total);
            anim.setInterpolator(null);
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator va) {
                    float T = (float) va.getAnimatedValue() * total;
                    int cnt = getChildCount();
                    for (int i = 0; i < cnt; i++) {
                        View v = getChildAt(i);
                        float t = (T - stagger * Math.min(i, 12)) / dur;
                        t = Math.max(0, Math.min(1, t));
                        float e = clunk.getInterpolation(t);
                        v.setTranslationX(dx * (1 - e));
                        v.setTranslationY(dy * (1 - e));
                        v.setAlpha(Math.min(1, t * 2.4f));
                    }
                    phase += Ui.dpf(2.2f);
                    invalidate();
                }
            });
            anim.addListener(new android.animation.AnimatorListenerAdapter() {
                public void onAnimationEnd(android.animation.Animator a) {
                    for (int i = 0; i < getChildCount(); i++) {
                        View v = getChildAt(i);
                        v.setTranslationX(0); v.setTranslationY(0); v.setAlpha(1);
                    }
                    invalidate();
                }
            });
            anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }
    }

    /** Animates a panel's height open or closed, like a drawer sliding out. */
    public static void slide(final View v, final boolean open) {
        v.measure(View.MeasureSpec.makeMeasureSpec(((View) v.getParent()).getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int target = v.getMeasuredHeight();
        if (open) {
            v.getLayoutParams().height = 0;
            v.setVisibility(View.VISIBLE);
        }
        ValueAnimator va = ValueAnimator.ofFloat(0, 1);
        va.setDuration(open ? 380 : 260);
        va.setInterpolator(open ? new OvershootInterpolator(0.9f) : new DecelerateInterpolator());
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (float) a.getAnimatedValue();
                v.getLayoutParams().height = Math.max(0, Math.round(target * (open ? f : 1 - f)));
                v.setAlpha(open ? Math.min(1, f * 1.5f) : 1 - f);
                v.requestLayout();
                View p = (View) v.getParent();
                while (p != null) {
                    if (p instanceof Rig) { p.invalidate(); break; }
                    p = p.getParent() instanceof View ? (View) p.getParent() : null;
                }
            }
        });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            public void onAnimationEnd(android.animation.Animator a) {
                if (!open) v.setVisibility(View.GONE);
                v.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                v.setAlpha(1);
                v.requestLayout();
            }
        });
        va.start();
    }

    // =====================================================================
    // small pieces
    // =====================================================================

    /** Dotted rule used for dividers and section lines. */
    public static class Rule extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public boolean fine = false;

        public Rule(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth();
            float r = fine ? Ui.dpf(0.7f) : Ui.dpf(1.1f);
            float step = fine ? Ui.dpf(4) : Ui.dpf(6);
            p.setColor(fine ? Ui.LINE : Ui.STROKE);
            for (float x = r; x < w; x += step) c.drawCircle(x, h / 2, r, p);
        }
    }

    /** Square dot-style checkbox. */
    public static class Check extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public boolean on;

        public Check(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()), pad = Ui.dpf(1.5f);
            RectF r = new RectF(pad, pad, s - pad, s - pad);
            if (on) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.RED);
                c.drawRoundRect(r, Ui.dpf(5), Ui.dpf(5), p);
                new Glyph(Glyph.CHECK, 0xFFFFFFFF, 0, 0).drawIn(c, r, Ui.dpf(4));
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Ui.dpf(1.4f));
                p.setColor(Ui.STROKE);
                c.drawRoundRect(r, Ui.dpf(5), Ui.dpf(5), p);
            }
        }
    }

    /** Background: flat black or white with a very faint dot grid. */
    public static class Backdrop extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Backdrop(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            c.drawColor(Ui.BG);
            float step = Ui.dpf(18), r = Ui.dpf(0.9f);
            p.setColor(Ui.dark ? 0x14FFFFFF : 0x12000000);
            for (float y = step / 2; y < h; y += step)
                for (float x = step / 2; x < w; x += step) c.drawCircle(x, y, r, p);
        }
    }

    /** Thin rail on the screen edge; a glowing carriage rides it as you scroll. */
    public static class ScrollRail extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float frac = 0, shown = 0;

        public ScrollRail(Context c) { super(c); }

        public void set(float frac, boolean scrollable) {
            this.frac = Math.max(0, Math.min(1, frac));
            float target = scrollable ? 1 : 0;
            if (target != shown) { shown = target; animate().alpha(target).setDuration(250).start(); }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = w / 2;
            float top = Ui.dpf(90), bot = h - Ui.dpf(120);
            if (bot <= top) return;
            p.setColor(Ui.STROKE);
            for (float y = top; y <= bot; y += Ui.dpf(7)) c.drawCircle(x, y, Ui.dpf(1), p);
            float car = Ui.dpf(34);
            float y = top + (bot - top - car) * frac;
            strip(c, p, new RectF(x - Ui.dpf(1.4f), y, x + Ui.dpf(1.4f), y + car), 1f);
        }
    }

    // =====================================================================
    // Bottom bar with a sliding carriage
    // =====================================================================

    public static class NavBar extends LinearLayout {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float pos = 0;
        private ValueAnimator anim;

        public NavBar(Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            setWillNotDraw(false);
        }

        public void setActive(int idx, boolean animate) {
            if (anim != null) anim.cancel();
            if (!animate) { pos = idx; invalidate(); return; }
            anim = ValueAnimator.ofFloat(pos, idx);
            anim.setDuration(420);
            anim.setInterpolator(new OvershootInterpolator(1.6f));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { pos = (float) a.getAnimatedValue(); invalidate(); }
            });
            anim.start();
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            int n = getChildCount();
            if (n > 0) {
                float l = getPaddingLeft(), w = getWidth() - getPaddingLeft() - getPaddingRight();
                float slot = w / n;
                float y = getHeight() - Ui.dpf(8);
                // track
                p.setColor(Ui.STROKE);
                for (float x = l + Ui.dpf(14); x < l + w - Ui.dpf(12); x += Ui.dpf(6)) c.drawCircle(x, y, Ui.dpf(0.9f), p);
                float cx = l + slot * pos + slot / 2;
                // carriage
                strip(c, p, new RectF(cx - Ui.dpf(15), y - Ui.dpf(1.5f), cx + Ui.dpf(15), y + Ui.dpf(1.5f)), 1f);
                // red pixel
                p.setColor(Ui.RED);
                float s = Ui.dpf(5);
                c.drawRect(cx - s / 2, Ui.dpf(6), cx + s / 2, Ui.dpf(6) + s, p);
            }
            super.dispatchDraw(c);
        }
    }

    // =====================================================================
    // Round dot-matrix display (home hero)
    // =====================================================================

    public static class DotDisplay extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String value = "";
        private boolean[][] cells = new boolean[7][1];
        public float progress = 0;
        private float boot = 1;
        private ValueAnimator anim;

        public DotDisplay(Context c) { super(c); }

        /** Shows a duration like "2:05" or "45M" and lights the ring to progress, with a boot-up sweep. */
        public void show(long ms, float progress) {
            long m = ms / 60000;
            if (ms > 0 && m < 1) value = "<1M";
            else if (m < 60) value = m + "M";
            else value = (m / 60) + ":" + (m % 60 < 10 ? "0" : "") + (m % 60);
            cells = render(value);
            this.progress = progress;
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(0, 1);
            anim.setDuration(1200);
            anim.setInterpolator(new DecelerateInterpolator(1.4f));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { boot = (float) a.getAnimatedValue(); invalidate(); }
            });
            anim.start();
        }

        public void placeholder() { value = "--"; cells = render("--"); boot = 1; invalidate(); }

        private static float hash(int a, int b) {
            int h = a * 73856093 ^ b * 19349663;
            h = (h ^ (h >>> 13)) * 1274126177;
            return ((h >>> 8) & 0xFFFF) / 65535f;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h);
            int R = 14;                               // grid radius in dots
            float pitch = s / (2 * R + 7);
            float cx = w / 2, cy = h / 2;
            float dr = pitch * 0.34f;
            int cols = cells[0].length;
            int x0 = -cols / 2, y0 = -3;
            float textBoot = Math.min(1, boot / 0.75f);
            for (int gy = -R; gy <= R; gy++) {
                for (int gx = -R; gx <= R; gx++) {
                    if (gx * gx + gy * gy > R * R + R * 0.6f) continue;
                    float x = cx + gx * pitch, y = cy + gy * pitch;
                    int tx = gx - x0, ty = gy - y0;
                    boolean lit = ty >= 0 && ty < 7 && tx >= 0 && tx < cols && cells[ty][tx] && hash(gx, gy) <= textBoot;
                    if (lit) led(c, p, x, y, dr * 1.15f, Ui.TEXT, true);
                    else { p.setColor(Ui.DIM); c.drawCircle(x, y, dr, p); }
                }
            }
            // progress ring
            int n = 84;
            float rr = (R + 2.6f) * pitch;
            float ringBoot = Math.max(0, (boot - 0.15f) / 0.85f);
            float prog = Math.max(0, progress) * ringBoot;
            boolean over = progress > 1;
            int lit = Math.round(Math.min(1, prog) * n);
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(-90 + 360.0 * i / n);
                float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
                if (i < lit) {
                    boolean head = i == lit - 1 && lit < n;
                    led(c, p, x, y, dr * (head ? 1.5f : 1.05f), over ? Ui.RED : Ui.TEXT, true);
                } else {
                    p.setColor(Ui.DIM);
                    c.drawCircle(x, y, dr * 0.8f, p);
                }
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }
    }

    // =====================================================================
    // Mochi, now a dot-matrix cat
    // =====================================================================

    public static class Cat extends View {
        public static final int NORMAL = 0, HAPPY = 1, SLEEPY = 2, OOPS = 3;
        private static final String[] FACE = {
                "..X...........X..",
                ".X.X.........X.X.",
                ".X..X.......X..X.",
                ".X...XXXXXXX...X.",
                "X...............X",
                "X...............X",
                "X...............X",
                "X...............X",
                "X...............X",
                "X.BB....N....BB.X",
                "X.....M.M.M.....X",
                ".X.....M.M.....X.",
                "..XXXXXXXXXXXXX.."};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public int mood;
        private boolean blink = false;
        private final Runnable blinker = new Runnable() {
            public void run() {
                blink = !blink;
                invalidate();
                postDelayed(this, blink ? 140 : 2600 + (long) (Math.random() * 2400));
            }
        };

        public Cat(Context c, int mood) { super(c); this.mood = mood; }

        public void setMood(int m) { mood = m; invalidate(); }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            postDelayed(blinker, 1800);
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(blinker);
            super.onDetachedFromWindow();
        }

        private int eye(int x, int y) {
            switch (mood) {
                case HAPPY:   // ^ ^
                    return (y == 6 && (x == 5 || x == 11)) || (y == 7 && (x == 4 || x == 6 || x == 10 || x == 12)) ? 1 : 0;
                case SLEEPY:  // - -
                    return y == 7 && ((x >= 4 && x <= 6) || (x >= 10 && x <= 12)) ? 1 : 0;
                case OOPS:    // > <
                    return ((y == 6 || y == 8) && (x == 4 || x == 12)) || (y == 7 && (x == 5 || x == 11)) ? 1 : 0;
                default:      // big round eyes, with a blink now and then
                    if (blink) return y == 7 && (x == 4 || x == 5 || x == 11 || x == 12) ? 1 : 0;
                    return (y == 6 || y == 7) && (x == 4 || x == 5 || x == 11 || x == 12) ? 1 : 0;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            int cols = 17, rows = 13;
            float pitch = Math.min(getWidth() / (float) (cols + 1), getHeight() / (float) (rows + 1));
            float ox = (getWidth() - pitch * (cols - 1)) / 2, oy = (getHeight() - pitch * (rows - 1)) / 2;
            float r = pitch * 0.37f;
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < cols; x++) {
                    float px = ox + x * pitch, py = oy + y * pitch;
                    char ch = FACE[y].charAt(x);
                    boolean mouth = ch == 'M' && mood != OOPS;
                    boolean oMouth = mood == OOPS && y == 10 && x == 8;
                    if (ch == 'N') led(c, p, px, py, r * 1.1f, Ui.RED, true);
                    else if (ch == 'B') led(c, p, px, py, r * 0.95f, Ui.alpha(Ui.RED, 0x99), false);
                    else if (eye(x, y) == 1) led(c, p, px, py, r * 1.12f, Ui.TEXT, true);
                    else if (ch == 'X' || mouth || oMouth) led(c, p, px, py, r, Ui.TEXT, false);
                    else { p.setColor(Ui.DIM); c.drawCircle(px, py, r * 0.6f, p); }
                }
            }
        }
    }

    // =====================================================================
    // progress, charts, icons
    // =====================================================================

    /** Segmented dot progress line that fills in when it appears. */
    public static class Line extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public float frac;
        public int color;
        private float shown = 0;

        public Line(Context c, float frac, int color) { super(c); this.frac = frac; this.color = color; }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(800);
            a.setStartDelay(220);
            a.setInterpolator(new DecelerateInterpolator(1.5f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator va) { shown = (float) va.getAnimatedValue(); invalidate(); }
            });
            a.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float d = Math.min(h, Ui.dpf(6));
            float step = d * 1.55f;
            int n = Math.max(1, (int) ((w - d) / step) + 1);
            float f = Math.max(0, Math.min(1, frac)) * shown;
            int lit = Math.round(f * n);
            if (frac > 0 && lit == 0 && shown > 0.5f) lit = 1;
            boolean danger = color == Ui.DANGER || color == Ui.RED;
            int col = danger ? Ui.RED : (color == Ui.ACCENT ? Ui.TEXT : color);
            for (int i = 0; i < n; i++) {
                float x = d / 2 + i * step, y = h / 2;
                if (i < lit) led(c, p, x, y, d / 2, col, i == lit - 1);
                else { p.setColor(Ui.DIM); c.drawCircle(x, y, d / 2 * 0.8f, p); }
            }
        }
    }

    /** Dot-matrix bar chart with an optional dotted target line. */
    public static class Bars extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public long[] values = new long[0];
        public String[] labels = new String[0];
        public int highlight = -1;
        public long target = 0;
        public int labelEvery = 1;
        private float grow = 0;

        public Bars(Context c) { super(c); }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(900);
            a.setStartDelay(150);
            a.setInterpolator(new DecelerateInterpolator(1.6f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator va) { grow = (float) va.getAnimatedValue(); invalidate(); }
            });
            a.start();
        }

        @Override
        protected void onDraw(Canvas c) {
            int n = values.length;
            if (n == 0) return;
            float w = getWidth(), h = getHeight();
            float labelH = Ui.sp(22), top = Ui.sp(20);
            float chartH = h - labelH - top;
            long max = Math.max(target, 1);
            for (long v : values) max = Math.max(max, v);
            p.setTypeface(Ui.dotFont());
            p.setTextSize(Ui.sp(12));
            p.setColor(Ui.SUB);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText(Usage.fmt(max).toUpperCase(), 0, top - Ui.sp(7), p);

            float slot = w / n;
            float pitch = Math.min(Ui.dpf(7), slot * 0.5f);
            int rows = Math.max(4, (int) (chartH / pitch));
            float dr = pitch * 0.34f;
            int colsPer = Math.max(1, Math.min(3, (int) (slot * 0.62f / pitch)));
            int targetRow = target > 0 ? Math.round(rows * target / (float) max) : -1;
            for (int i = 0; i < n; i++) {
                float cx = slot * i + slot / 2;
                int litRows = Math.round(rows * values[i] / (float) max * grow);
                if (values[i] > 0 && litRows == 0 && grow > 0.3f) litRows = 1;
                boolean on = i == highlight || highlight < 0;
                boolean over = target > 0 && values[i] > target;
                for (int k = 0; k < colsPer; k++) {
                    float x = cx + (k - (colsPer - 1) / 2f) * pitch;
                    for (int r = 0; r < rows; r++) {
                        float y = top + chartH - r * pitch - pitch / 2;
                        if (r < litRows) {
                            int col = over && r >= targetRow ? Ui.RED : (on ? Ui.TEXT : Ui.SUB);
                            led(c, p, x, y, dr, col, on && r == litRows - 1);
                        } else {
                            p.setColor(Ui.DIM);
                            c.drawCircle(x, y, dr * 0.6f, p);
                        }
                    }
                }
                if (i < labels.length && labels[i] != null && i % labelEvery == 0) {
                    p.setColor(i == highlight ? Ui.TEXT : Ui.SUB);
                    p.setTextAlign(Paint.Align.CENTER);
                    c.drawText(labels[i], cx, h - Ui.sp(5), p);
                }
            }
            if (targetRow >= 0) {
                float y = top + chartH - targetRow * pitch;
                p.setColor(Ui.RED);
                for (float x = 0; x < w; x += Ui.dpf(5)) c.drawRect(x, y - Ui.dpf(0.7f), x + Ui.dpf(2.2f), y + Ui.dpf(0.7f), p);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText(("goal " + Usage.fmt(target)).toUpperCase(), w, y - Ui.sp(5), p);
            }
        }
    }

    /** Seven day lights: under goal, over goal, today, or still to come. */
    public static class WeekDots extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        public static final int FUTURE = 0, UNDER = 1, OVER = 2, TODAY = 3, NODATA = 4;
        public int[] state = new int[7];
        private static final String[] D = {"M", "T", "W", "T", "F", "S", "S"};

        public WeekDots(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), slot = w / 7;
            float r = Math.min(slot, h) * 0.17f;
            p.setTypeface(Ui.dotFont());
            p.setTextSize(Ui.sp(12));
            p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < 7; i++) {
                float cx = slot * i + slot / 2, cy = r + Ui.dpf(4);
                switch (state[i]) {
                    case UNDER: led(c, p, cx, cy, r, Ui.TEXT, true); break;
                    case OVER: led(c, p, cx, cy, r, Ui.RED, true); break;
                    case TODAY:
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dpf(1.5f)); p.setColor(Ui.TEXT);
                        c.drawCircle(cx, cy, r, p); p.setStyle(Paint.Style.FILL);
                        c.drawCircle(cx, cy, r * 0.4f, p);
                        break;
                    default:
                        p.setColor(Ui.DIM); c.drawCircle(cx, cy, r * 0.75f, p);
                }
                p.setColor(state[i] == TODAY ? Ui.TEXT : Ui.SUB);
                c.drawText(D[i], cx, h - Ui.dpf(2), p);
            }
        }
    }

    /** Dot-matrix icons for the bottom bar. */
    public static class Icon extends View {
        public static final int HOME = 0, REPORTS = 1, LIMITS = 2, BLOCKS = 3, SETTINGS = 4;
        private final int type;
        public int color;
        public boolean glow;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Icon(Context c, int type) { super(c); this.type = type; }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight());
            float x = (getWidth() - s) / 2, y = (getHeight() - s) / 2;
            Glyph.drawBitmap(c, p, Glyph.NAV[type], new RectF(x, y, x + s, y + s), color, glow);
        }
    }

    /** Dot-matrix glyphs, optionally on a square tile. */
    public static class Glyph extends android.graphics.drawable.Drawable {
        public static final int SOCIAL = 0, GAMES = 1, ENTERTAINMENT = 2, NEWS = 3, PRODUCTIVITY = 4, OTHER = 5,
                CHECK = 10, CLOSE = 11, CHEVRON = 12, CHEVRON_DOWN = 13;
        static final String[][] NAV = {
                {"...X...", "..X.X..", ".X...X.", "XXXXXXX", ".X...X.", ".X.X.X.", ".XXXXX."},
                {"......X", "....X.X", "....X.X", "..X.X.X", "..X.X.X", "X.X.X.X", "X.X.X.X"},
                {"..XXX..", ".X...X.", "X..X..X", "X..X..X", "X...X.X", ".X...X.", "..XXX.."},
                {"..XXX..", ".X...X.", "X...X.X", "X..X..X", "X.X...X", ".X...X.", "..XXX.."},
                {".X.....", "XXXXXXX", ".X.....", ".......", ".....X.", "XXXXXXX", ".....X."}};
        static final String[][] CAT = {
                {"XXXXXXX", "X.....X", "X.X.X.X", "X.....X", "XXXXXXX", ".X.....", "X......"},
                {".......", ".XXXXX.", "X.X.X.X", "XXX...X", "X.X.X.X", ".XXXXX.", "......."},
                {"XXXXXXX", "X.....X", "X.X...X", "X.XX..X", "X.X...X", "X.....X", "XXXXXXX"},
                {"XXXXXXX", ".......", "XXXXXXX", ".......", "XXXXX..", ".......", "XXX...."},
                {"..XXX..", "XXXXXXX", "X.....X", "XXXXXXX", "X.....X", "X.....X", "XXXXXXX"},
                {"...X...", "...X...", ".......", "XX.X.XX", ".......", "...X...", "...X..."}};
        static final String[] CHECK_B = {".......", "......X", ".....X.", "X...X..", ".X.X...", "..X....", "......."};
        static final String[] CLOSE_B = {"X.....X", ".X...X.", "..X.X..", "...X...", "..X.X..", ".X...X.", "X.....X"};
        static final String[] CHEV_B = {"..X....", "...X...", "....X..", ".....X.", "....X..", "...X...", "..X...."};
        static final String[] CHEVD_B = {".......", ".......", "X.....X", ".X...X.", "..X.X..", "...X...", "......."};

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int type, color, tile;
        private final int size;

        public Glyph(int type, int color, int tile, int sizeDp) {
            this.type = type; this.color = color; this.tile = tile; this.size = Ui.dp(sizeDp);
        }

        public static int forCategory(String cat) {
            for (int i = 0; i < Store.CATS.length; i++) if (Store.CATS[i].equals(cat)) return i;
            return OTHER;
        }

        String[] bitmap() {
            if (type >= 0 && type <= 5) return CAT[type];
            if (type == CHECK) return CHECK_B;
            if (type == CLOSE) return CLOSE_B;
            if (type == CHEVRON_DOWN) return CHEVD_B;
            return CHEV_B;
        }

        static void drawBitmap(Canvas c, Paint p, String[] b, RectF r, int color, boolean glow) {
            int n = b.length;
            float pitch = Math.min(r.width(), r.height()) / n;
            float dr = pitch * 0.38f;
            for (int y = 0; y < n; y++)
                for (int x = 0; x < b[y].length(); x++)
                    if (b[y].charAt(x) == 'X')
                        led(c, p, r.left + pitch * (x + 0.5f), r.top + pitch * (y + 0.5f), dr, color, glow);
        }

        void drawIn(Canvas c, RectF r, float inset) {
            drawBitmap(c, p, bitmap(), new RectF(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset), color, false);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height());
            float x0 = b.left + (b.width() - s) / 2f, y0 = b.top + (b.height() - s) / 2f;
            RectF r = new RectF(x0, y0, x0 + s, y0 + s);
            float inset = 0;
            if (tile != 0) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(tile);
                c.drawRoundRect(r, s * 0.26f, s * 0.26f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1, Ui.dpf(1)));
                p.setColor(Ui.STROKE);
                c.drawRoundRect(r, s * 0.26f, s * 0.26f, p);
                p.setStyle(Paint.Style.FILL);
                inset = s * 0.24f;
            }
            drawIn(c, r, inset);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
