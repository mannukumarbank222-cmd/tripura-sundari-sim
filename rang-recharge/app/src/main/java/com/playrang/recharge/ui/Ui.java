package com.playrang.recharge.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers to build the UI in code (no XML layouts). */
public final class Ui {
    public static final int BLUE = 0xFF1E5BD8, BLUE_DARK = 0xFF0D2C8A, BG = 0xFFF2F5FB, TEXT = 0xFF1B2333, MUTED = 0xFF66708A,
            GREEN = 0xFF1E9E5A, RED = 0xFFD93A3A, LINE = 0xFFE2E7F0, YELLOW_BG = 0xFFFFF4CC, YELLOW_TX = 0xFF7A5600;
    private final Context c; private final float d, sd;
    public Ui(Context c) { this.c = c; d = c.getResources().getDisplayMetrics().density; sd = c.getResources().getDisplayMetrics().scaledDensity; }

    public int dp(float v) { return Math.round(v * d); }

    public GradientDrawable round(int color, float radiusDp) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radiusDp)); return g; }
    public GradientDrawable stroke(int fillColor, int strokeColor, float radiusDp) { GradientDrawable g = round(fillColor, radiusDp); g.setStroke(dp(1), strokeColor); return g; }
    public GradientDrawable grad(int a, int b, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a, b}); g.setCornerRadius(dp(radiusDp)); return g; }
    public GradientDrawable oval(int color) { GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color); return g; }
    public Drawable ripple(Drawable bg) { return new RippleDrawable(ColorStateList.valueOf(0x33000000), bg, bg == null ? round(0xFFFFFFFF, 12) : null); }

    public TextView tv(CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    public TextView button(CharSequence s, boolean primary) {
        TextView b = tv(s, 16, primary ? 0xFFFFFFFF : BLUE, true);
        b.setGravity(Gravity.CENTER); b.setMinHeight(dp(48)); b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setBackground(ripple(primary ? round(BLUE, 24) : stroke(0xFFFFFFFF, BLUE, 24)));
        b.setClickable(true); b.setFocusable(true);
        return b;
    }
    public TextView link(CharSequence s) {
        TextView t = tv(s, 15, BLUE, true); t.setPadding(dp(8), dp(10), dp(8), dp(10)); t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(null)); t.setClickable(true); return t;
    }
    public LinearLayout col() { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    public LinearLayout row() { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    public LinearLayout card() {
        LinearLayout l = col(); l.setBackground(round(0xFFFFFFFF, 16)); l.setPadding(dp(16), dp(14), dp(16), dp(14)); l.setElevation(dp(2));
        return l;
    }
    public EditText edit(String hint, int type, int maxLen) {
        EditText e = new EditText(c); e.setHint(hint); e.setContentDescription(hint); e.setInputType(type); e.setTextSize(16); e.setTextColor(TEXT);
        e.setHintTextColor(0xFF9AA3B5); e.setSingleLine(true); e.setBackground(stroke(0xFFFFFFFF, 0xFFC9D2E3, 12));
        e.setPadding(dp(14), dp(12), dp(14), dp(12)); e.setMinHeight(dp(48));
        if (maxLen > 0) e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLen)});
        return e;
    }
    public static final int T_TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS,
            T_PHONE = InputType.TYPE_CLASS_PHONE, T_NUM = InputType.TYPE_CLASS_NUMBER,
            T_PIN = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            T_PASS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
            T_PLAIN = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS;

    /** A round coloured badge with short text (used instead of brand logos). */
    public TextView badge(String text, int color, int sizeDp) {
        TextView t = tv(text, Math.max(10, sizeDp / (text.length() > 2 ? 3.6f : 2.6f)), 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER); t.setBackground(oval(color)); t.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        t.setIncludeFontPadding(false); return t;
    }
    /** Emoji icon in a soft rounded square. */
    public TextView icon(String emoji, int tint, int sizeDp) {
        TextView t = tv(emoji, sizeDp * 0.42f, TEXT, false); t.setGravity(Gravity.CENTER);
        t.setBackground(round((tint & 0x00FFFFFF) | 0x26000000, sizeDp * 0.3f));
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))); t.setIncludeFontPadding(false); return t;
    }
    public View space(int hDp) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(hDp))); return v; }
    public View divider() { View v = new View(c); v.setBackgroundColor(LINE); v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)))); return v; }
    public LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    public LinearLayout.LayoutParams mw() { return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    public LinearLayout.LayoutParams mw(int topDp) { LinearLayout.LayoutParams p = mw(); p.topMargin = dp(topDp); return p; }
    public LinearLayout.LayoutParams weight(float w) { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w); }
    /** label ........ value row */
    public LinearLayout kv(String k, String v, boolean bold) {
        LinearLayout r = row(); r.setPadding(0, dp(6), 0, dp(6));
        TextView a = tv(k, 15, MUTED, false); TextView b = tv(v, bold ? 17 : 15, TEXT, bold); b.setGravity(Gravity.END);
        r.addView(a, weight(1)); r.addView(b, weight(1.2f)); return r;
    }
}
