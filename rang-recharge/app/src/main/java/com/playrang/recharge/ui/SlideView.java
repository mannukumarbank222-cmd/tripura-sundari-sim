package com.playrang.recharge.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** "Slide to proceed" control: drag the round thumb to the right end to confirm. */
public final class SlideView extends View {
    public interface Listener { void onSlid(); }
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
            thumb = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float pos = 0f; // 0..1
    private boolean dragging, done, enabled2 = true;
    private float downX, startPos;
    private String label = "Slide to proceed";
    private Listener listener;
    private final float d;

    public SlideView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        track.setColor(0xFF3D7BF0); fill.setColor(0xFF2A62D6); thumb.setColor(0xFF1A44B0);
        text.setColor(0xFFFFFFFF); text.setTextSize(16 * c.getResources().getDisplayMetrics().scaledDensity); text.setTextAlign(Paint.Align.CENTER); text.setFakeBoldText(true);
        arrow.setColor(0xFFFFFFFF); arrow.setStrokeWidth(3 * d); arrow.setStyle(Paint.Style.STROKE); arrow.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription(label);
    }
    public void setLabel(String s) { label = s; setContentDescription(s); invalidate(); }
    public void setListener(Listener l) { listener = l; }
    public void setEnabled2(boolean e) { enabled2 = e; track.setColor(e ? 0xFF3D7BF0 : 0xFFB0BEC5); thumb.setColor(e ? 0xFF1A44B0 : 0xFF90A4AE); invalidate(); }
    public void reset() { done = false; animateTo(0f); }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), (int) (60 * d)); }

    private float thumbR() { return getHeight() / 2f - 5 * d; }
    private float travel() { return getWidth() - 2 * (thumbR() + 5 * d); }

    @Override protected void onDraw(Canvas c) {
        float h = getHeight(), w = getWidth(), rad = h / 2f;
        r.set(0, 0, w, h); c.drawRoundRect(r, rad, rad, track);
        float cx = 5 * d + thumbR() + pos * travel();
        r.set(0, 0, cx + thumbR() + 5 * d, h); c.drawRoundRect(r, rad, rad, fill);
        text.setAlpha((int) (255 * Math.max(0f, 1f - pos * 1.6f)));
        float ty = h / 2f - (text.descent() + text.ascent()) / 2f;
        c.drawText(label, w / 2f + thumbR() / 2f, ty, text);
        c.drawCircle(cx, h / 2f, thumbR(), thumb);
        float a = 6 * d;
        for (int i = -1; i <= 1; i += 2) {
            float x = cx + i * 4 * d - 2 * d;
            c.drawLine(x, h / 2f - a, x + a, h / 2f, arrow); c.drawLine(x + a, h / 2f, x, h / 2f + a, arrow);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!enabled2 || done) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: dragging = true; downX = e.getX(); startPos = pos; getParent().requestDisallowInterceptTouchEvent(true); return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) { pos = Math.max(0f, Math.min(1f, startPos + (e.getX() - downX) / Math.max(1f, travel()))); invalidate(); }
                return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (pos > 0.8f) { done = true; animateTo(1f); if (listener != null) listener.onSlid(); }
                else animateTo(0f);
                return true;
        }
        return false;
    }
    private void animateTo(float t) {
        ValueAnimator va = ValueAnimator.ofFloat(pos, t); va.setDuration(180);
        va.addUpdateListener(a -> { pos = (Float) a.getAnimatedValue(); invalidate(); }); va.start();
    }
}
