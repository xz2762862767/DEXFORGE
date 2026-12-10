package com.antigem.dexforge;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Monochrome design system with a selectable accent.
 * Dark / light palettes are injected by {@link ThemeManager#apply}.
 */
public final class Ui {

    public static int BG       = 0xFF070707;
    public static int SURFACE  = 0xFF0D0D0D;
    public static int SURFACE2 = 0xFF121212;
    public static int LINE     = 0xFF242424;
    public static int LINE_HI  = 0xFF3A3A3A;
    public static int TEXT     = 0xFFF4F4F4;
    public static int DIM      = 0xFF8E8E8E;
    public static int FAINT    = 0xFF5C5C5C;
    public static int ACCENT   = 0xFFFFFFFF;
    public static int ON_ACCENT= 0xFF000000;
    public static boolean LIGHT = false;

    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;

    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP  = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static Context app;
    private static float density = 3f;

    private Ui() {}

    public static void init(Context ctx) {
        app = ctx.getApplicationContext();
        density = app.getResources().getDisplayMetrics().density;
    }

    public static void apply(int bg, int surface, int surface2, int line, int lineHi,
                             int text, int dim, int faint, int accent, int onAccent, boolean light) {
        BG = bg;
        SURFACE = surface;
        SURFACE2 = surface2;
        LINE = line;
        LINE_HI = lineHi;
        TEXT = text;
        DIM = dim;
        FAINT = faint;
        ACCENT = accent;
        ON_ACCENT = onAccent;
        LIGHT = light;
    }

    public static Context ctx() { return app; }

    public static int dp(float v) { return Math.round(v * density); }

    /** Ripple suitable for neutral surfaces. */
    public static int softRipple() { return LIGHT ? 0x14000000 : 0x14FFFFFF; }

    /** Ripple drawn on top of the accent color. */
    public static int accentRipple() {
        return (ON_ACCENT & 0x00FFFFFF) | 0x33000000;
    }

    /* ------------------------------------------------------------------ */
    /* primitives                                                          */
    /* ------------------------------------------------------------------ */

    public static TextView text(String s, float sp, int color) {
        return text(s, sp, color, false, Typeface.NORMAL);
    }

    public static TextView text(String s, float sp, int color, boolean mono, int style) {
        TextView v = new TextView(app);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setTypeface(mono ? Typeface.MONOSPACE : Typeface.create("sans-serif", style));
        v.setLineSpacing(dp(3), 1f);
        return v;
    }

    public static TextView kicker(String s) {
        TextView v = text(s.toUpperCase(), 10.6f, FAINT, true, Typeface.BOLD);
        v.setLetterSpacing(0.22f);
        return v;
    }

    public static TextView section(String s) {
        TextView v = text(s.toUpperCase(), 11.5f, FAINT, true, Typeface.BOLD);
        v.setLetterSpacing(0.18f);
        return v;
    }

    public static TextView h1(String s) {
        TextView v = text(s, 32f, TEXT, false, Typeface.NORMAL);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setLetterSpacing(0.01f);
        return v;
    }

    public static TextView h2(String s) {
        TextView v = text(s, 17.5f, TEXT, false, Typeface.BOLD);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return v;
    }

    public static TextView body(String s) {
        TextView v = text(s, 13.2f, DIM, false, Typeface.NORMAL);
        v.setLineSpacing(dp(5), 1f);
        return v;
    }

    public static TextView mono(String s, float sp, int color) {
        return text(s, sp, color, true, Typeface.NORMAL);
    }

    public static View spacer(float dp) {
        View v = new View(app);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dp)));
        return v;
    }

    public static View divider() {
        View v = new View(app);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, 1);
        v.setLayoutParams(lp);
        v.setBackgroundColor(LINE);
        return v;
    }

    public static View rule() {
        View v = new View(app);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(3));
        v.setLayoutParams(lp);
        v.setBackgroundColor(ACCENT);
        return v;
    }

    public static View vline() {
        View v = new View(app);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, MATCH));
        v.setBackgroundColor(LINE);
        return v;
    }

    public static LinearLayout column() {
        LinearLayout l = new LinearLayout(app);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(MATCH, WRAP));
        return l;
    }

    public static LinearLayout row() {
        LinearLayout l = new LinearLayout(app);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setLayoutParams(new LinearLayout.LayoutParams(MATCH, WRAP));
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpm(int w, int h, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    public static LinearLayout.LayoutParams weight(float w) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP);
        p.weight = w;
        return p;
    }

    /* ------------------------------------------------------------------ */
    /* surfaces                                                            */
    /* ------------------------------------------------------------------ */

    public static GradientDrawable shape(int fill, int stroke, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        if (radiusDp > 0) d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    public static void bg(View v, int fill, int stroke, float radiusDp) {
        v.setBackground(shape(fill, stroke, radiusDp));
    }

    public static void ripple(View v, int fill, int stroke, float radiusDp, int rippleColor) {
        GradientDrawable content = shape(fill, stroke, radiusDp);
        RippleDrawable r = new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
        v.setBackground(r);
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static LinearLayout card() {
        return card(20f);
    }

    public static LinearLayout card(float pad) {
        LinearLayout l = new LinearLayout(app);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        l.setBackground(shape(SURFACE, LINE, 8));
        l.setLayoutParams(lpm(MATCH, WRAP, 0, 0, 0, 0));
        return l;
    }

    public static LinearLayout bareCard() {
        LinearLayout l = new LinearLayout(app);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(18), dp(18), dp(18), dp(18));
        l.setBackground(shape(SURFACE, LINE, 8));
        l.setLayoutParams(lpm(MATCH, WRAP, 0, 0, 0, 0));
        return l;
    }

    /* ------------------------------------------------------------------ */
    /* controls                                                            */
    /* ------------------------------------------------------------------ */

    public static TextView primaryButton(String label) {
        TextView v = text(label, 15f, ON_ACCENT, false, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setLetterSpacing(0.08f);
        v.setPadding(dp(16), dp(18), dp(16), dp(18));
        v.setLayoutParams(lpm(MATCH, WRAP, 0, 0, 0, 0));
        ripple(v, ACCENT, 0, 4, accentRipple());
        return v;
    }

    public static TextView ghostButton(String label) {
        TextView v = text(label, 13f, TEXT, false, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setLetterSpacing(0.06f);
        v.setPadding(dp(14), dp(15), dp(14), dp(15));
        v.setLayoutParams(lp(MATCH, WRAP));
        ripple(v, 0x00000000, LINE_HI, 3, softRipple());
        return v;
    }

    public static TextView miniButton(String label) {
        TextView v = text(label, 11.5f, TEXT, true, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12), dp(8), dp(12), dp(8));
        v.setLayoutParams(lp(WRAP, WRAP));
        ripple(v, 0x00000000, LINE_HI, 2, softRipple());
        return v;
    }

    public static TextView chip(String label, boolean active) {
        TextView v = text(label, 12f, active ? ON_ACCENT : DIM, false, active ? Typeface.BOLD : Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(14), dp(9), dp(14), dp(9));
        v.setLayoutParams(lpm(WRAP, WRAP, 0, 0, 8, 0));
        if (active) ripple(v, ACCENT, 0, 2, accentRipple());
        else ripple(v, 0x00000000, LINE, 2, softRipple());
        return v;
    }

    public static TextView badge(String label) {
        TextView v = text(label, 9.5f, DIM, true, Typeface.BOLD);
        v.setLetterSpacing(0.12f);
        v.setPadding(dp(6), dp(3), dp(6), dp(3));
        bg(v, 0x00000000, LINE, 2);
        return v;
    }

    public static TextView badgeActive(String label) {
        TextView v = text(label, 9.5f, ON_ACCENT, true, Typeface.BOLD);
        v.setLetterSpacing(0.12f);
        v.setPadding(dp(6), dp(3), dp(6), dp(3));
        bg(v, ACCENT, 0, 2);
        return v;
    }

    public static HorizontalScrollView hscroll(LinearLayout inner) {
        HorizontalScrollView h = new HorizontalScrollView(app);
        h.setHorizontalScrollBarEnabled(false);
        h.setLayoutParams(lp(MATCH, WRAP));
        h.addView(inner);
        return h;
    }

    public static View spaceWeight() {
        View v = new View(app);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static String ellipsize(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, max - 1) + "…";
    }

    public static String join(String[] arr, String sep) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) b.append(sep);
            b.append(arr[i]);
        }
        return b.toString();
    }

    public static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    public static boolean empty(String s) { return TextUtils.isEmpty(s); }
}
