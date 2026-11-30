package com.playrang.trainsim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.Locale;

/** Game loop + cab HUD (throttle, brake, horn, dashboard) + touch. */
public final class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    public interface Host {
        void onHaltSaved(Game g);
        void onJourneyEnd(Game g);
        void onExit(boolean save);
        void openTtsSettings();
    }
    final Game game;
    final SceneRenderer scene = new SceneRenderer();
    final SoundEngine sound;
    final Voice voice;
    final Host host;
    private Thread thread; private volatile boolean running, surfaceOk;
    volatile boolean paused;
    volatile boolean autopilot;
    float cs = 1f;

    // layout
    float W, H, cw, sceneH, dialBottom;
    final RectF rThrottle = new RectF(), rBrake = new RectF(), rHorn = new RectF(), rEmerg = new RectF();
    final RectF rLight = new RectF(), rRev = new RectF(), rVcd = new RectF(), rView = new RectF(), rPause = new RectF();
    final RectF rMenuA = new RectF(), rMenuB = new RectF(), rMenuC = new RectF(), rTts = new RectF();
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG), st = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path(); final RectF rf = new RectF();

    // view state
    boolean backView, userView; int lastHaltSeen = -1; double backUntil;
    boolean endShown;
    private int throttlePtr = -1, brakePtr = -1, hornPtr = -1;
    float time; long lastNanos;
    double fpsAvg = 30;
    private int lastStage = -1;

    public GameView(Context ctx, Game g, SoundEngine s, Voice v, Host h, int controlSize) {
        super(ctx);
        game = g; sound = s; voice = v; host = h;
        cs = controlSize == 0 ? 0.85f : controlSize == 2 ? 1.18f : 1f;
        getHolder().addCallback(this);
        setFocusable(true);
        setKeepScreenOn(true);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        st.setStyle(Paint.Style.STROKE);
        lastHaltSeen = g.haltIdx;
        backView = true; // start looking back at the boarding passengers
    }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceOk = true; start(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) { layout(w, h); }
    @Override public void surfaceDestroyed(SurfaceHolder holder) { surfaceOk = false; stop(); }

    public void start() {
        if (running || !surfaceOk) return;
        running = true; lastNanos = System.nanoTime();
        thread = new Thread(this, "game"); thread.start();
    }
    public void stop() {
        running = false;
        try { if (thread != null) thread.join(700); } catch (InterruptedException ignored) { }
        thread = null;
    }

    void layout(float w, float h) {
        W = w; H = h;
        cw = Math.min(w * 0.15f, h * 0.36f) * cs;
        sceneH = h * 0.64f;
        float pad = cw * 0.08f;
        rThrottle.set(pad, h * 0.16f, cw - pad, h * 0.70f);
        rHorn.set(pad, h * 0.74f, cw - pad, h - pad);
        rBrake.set(w - cw + pad, h * 0.16f, w - pad, h * 0.70f);
        rEmerg.set(w - cw + pad, h * 0.74f, w - pad, h - pad);
        float bw = (w - 2 * cw) / 5f, by0 = sceneH + (h - sceneH) * 0.76f, by1 = h - 4;
        dialBottom = by0 - 4;
        float x0 = cw;
        rLight.set(x0 + 4, by0, x0 + bw - 4, by1); x0 += bw;
        rRev.set(x0 + 4, by0, x0 + bw - 4, by1); x0 += bw;
        rVcd.set(x0 + 4, by0, x0 + bw - 4, by1); x0 += bw;
        rView.set(x0 + 4, by0, x0 + bw - 4, by1); x0 += bw;
        rPause.set(x0 + 4, by0, x0 + bw - 4, by1);
        rMenuA.set(w * 0.33f, h * 0.36f, w * 0.67f, h * 0.48f);
        rMenuB.set(w * 0.33f, h * 0.52f, w * 0.67f, h * 0.64f);
        rMenuC.set(w * 0.33f, h * 0.68f, w * 0.67f, h * 0.80f);
        rTts.set(cw + 8, 8, cw + (w - 2 * cw) * 0.62f, 8 + h * 0.075f);
    }

    @Override public void run() {
        while (running) {
            long now = System.nanoTime();
            double dt = (now - lastNanos) / 1e9; lastNanos = now;
            if (dt > 0.1) dt = 0.1;
            fpsAvg = fpsAvg * 0.95 + (dt > 0 ? 1 / dt : 30) * 0.05;
            if (!paused && !game.ended) {
                // fixed sub-steps for stable physics
                int n = (int) Math.ceil(dt / 0.02); double h = dt / n;
                synchronized (game) { for (int i = 0; i < n; i++) { if (autopilot) Autopilot.drive(game); game.update(h); } }
                time += dt;
            }
            postLogic();
            Canvas c = null;
            try {
                if (Build.VERSION.SDK_INT >= 26) { try { c = getHolder().lockHardwareCanvas(); } catch (Throwable e) { c = null; } }
                if (c == null) c = getHolder().lockCanvas();
                if (c != null) draw2(c);
            } catch (Throwable ignored) {
            } finally {
                if (c != null) try { getHolder().unlockCanvasAndPost(c); } catch (Throwable ignored) { }
            }
            long spent = (System.nanoTime() - now) / 1_000_000L;
            long target = 22; // ~45 fps cap, saves battery on low-end phones
            if (spent < target) try { Thread.sleep(target - spent); } catch (InterruptedException ignored) { }
        }
    }

    private void postLogic() {
        Game g = game;
        TrainPhysics tp = g.tp;
        if (sound != null) {
            sound.power = paused ? 0 : (float) tp.power; sound.notch = paused || tp.tractionCut || tp.reverser == 0 ? 0 : tp.notch;
            sound.speed = paused ? 0 : (float) Math.abs(tp.v); sound.idle = !paused;
            sound.horn = g.horn && !paused; sound.tunnel = g.inTunnel();
        }
        if (g.phase == Game.PH_HALT && g.haltIdx != lastHaltSeen) {
            lastHaltSeen = g.haltIdx; if (!userView) backView = true;
            host.onHaltSaved(g);
        }
        if (g.phase == Game.PH_HALT && g.stage != lastStage) {
            lastStage = g.stage;
            if (g.stage == Game.ST_READY && !userView) backUntil = time + 2.5;
        }
        if (backView && !userView && g.phase == Game.PH_HALT && g.stage == Game.ST_READY && time > backUntil) backView = false;
        if (g.phase == Game.PH_RUN && backView && !userView) backView = false;
        if (g.ended && !endShown) { endShown = true; host.onJourneyEnd(g); }
    }

    // ------------------------------------------------------------------ drawing
    private void draw2(Canvas c) {
        if (W == 0) layout(c.getWidth(), c.getHeight());
        Game g = game;
        c.drawColor(Color.rgb(28, 32, 40));
        float sl = cw, sw = W - 2 * cw;
        if (backView && g.phase == Game.PH_HALT) scene.drawBack(c, g, sl, 0, sw, sceneH, time);
        else scene.drawFront(c, g, sl, 0, sw, sceneH, time);
        drawCabFrame(c, sl, sw);
        drawOverlays(c, g, sl, sw);
        drawThrottle(c, g); drawBrake(c, g);
        drawDash(c, g, sl, sw);
        if (paused && !g.ended) drawPauseMenu(c);
        if (g.ended) drawReport(c, g);
    }

    private void drawCabFrame(Canvas c, float sl, float sw) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(36, 42, 52));
        c.drawRect(sl, 0, sl + sw, sceneH * 0.035f, p);
        // centre pillar between the two front windows (LP sits on the left)
        float px = sl + sw * 0.80f;
        c.drawRect(px, 0, px + sw * 0.012f, sceneH, p);
        // wiper resting on the LP window
        p.setColor(Color.rgb(20, 20, 22));
        st.setColor(Color.rgb(20, 20, 22)); st.setStrokeWidth(4);
        c.drawLine(sl + sw * 0.12f, sceneH - 6, sl + sw * 0.52f, sceneH - 16, st);
        // dashboard top lip
        p.setColor(Color.rgb(45, 52, 62));
        c.drawRect(sl, sceneH - 4, sl + sw, sceneH + 4, p);
    }

    private String fmt(String f, Object... a) { return String.format(Locale.US, f, a); }

    private void drawOverlays(Canvas c, Game g, float sl, float sw) {
        float ts = Math.max(14, H * 0.034f);
        // TTS missing hint
        if (voice != null && voice.isReady() && !voice.hasHindi() && voice.enabled) {
            p.setColor(Color.argb(200, 120, 20, 20)); c.drawRoundRect(rTts, 10, 10, p);
            t.setColor(Color.WHITE); t.setTextSize(ts * 0.75f); t.setTextAlign(Paint.Align.LEFT);
            c.drawText("हिंदी आवाज़ नहीं मिली — यहाँ दबाकर Google TTS में हिंदी वॉइस डाउनलोड करें", rTts.left + 10, rTts.centerY() + ts * 0.28f, t);
        }
        // banner
        if (g.bannerT > 0 && g.banner.length() > 0) {
            t.setTextSize(ts * 1.25f); t.setTextAlign(Paint.Align.CENTER);
            float bw = Math.min(sw * 0.95f, t.measureText(g.banner) + 40);
            float by = sceneH * 0.18f;
            int bg = g.bannerColor == 1 ? Color.argb(210, 20, 120, 50) : g.bannerColor == 2 ? Color.argb(220, 170, 30, 20) : Color.argb(190, 20, 30, 60);
            p.setColor(bg); rf.set(sl + sw / 2 - bw / 2, by - ts * 1.3f, sl + sw / 2 + bw / 2, by + ts * 0.6f); c.drawRoundRect(rf, 12, 12, p);
            t.setColor(Color.WHITE); c.drawText(g.banner, sl + sw / 2, by, t);
        }
        // subtitle (what is being announced)
        if (g.subtitleT > 0 && g.subtitle.length() > 0) {
            t.setTextSize(ts * 0.82f); t.setTextAlign(Paint.Align.CENTER);
            String s = g.subtitle;
            float maxW = sw * 0.92f;
            String l1 = s, l2 = null;
            if (t.measureText(s) > maxW) {
                int cut = s.length() / 2; int sp = s.indexOf(' ', cut); if (sp < 0) sp = cut;
                l1 = s.substring(0, sp); l2 = s.substring(sp).trim();
                if (t.measureText(l1) > maxW || t.measureText(l2) > maxW) t.setTextSize(t.getTextSize() * maxW / Math.max(t.measureText(l1), t.measureText(l2)));
            }
            float lines = l2 == null ? 1 : 2; float lh = t.getTextSize() * 1.25f;
            float y1 = sceneH - 10 - lh * lines;
            p.setColor(Color.argb(170, 0, 0, 0)); c.drawRect(sl + sw * 0.03f, y1 - 4, sl + sw * 0.97f, sceneH - 8, p);
            t.setColor(Color.rgb(255, 240, 180));
            c.drawText(l1, sl + sw / 2, y1 + lh * 0.8f, t);
            if (l2 != null) c.drawText(l2, sl + sw / 2, y1 + lh * 1.8f, t);
        }
        // halt panel
        if (g.phase == Game.PH_HALT) {
            Route r = g.route; int k = g.haltIdx;
            float x = sl + 10, y = sceneH * 0.28f, w = sw * 0.36f, h = ts * 6.3f;
            if (voice != null && !voice.hasHindi()) y += ts;
            p.setColor(Color.argb(185, 10, 15, 30)); rf.set(x, y, x + w, y + h); c.drawRoundRect(rf, 12, 12, p);
            t.setTextAlign(Paint.Align.LEFT); t.setColor(Color.rgb(255, 210, 60)); t.setTextSize(ts);
            c.drawText(r.hindi(k) + "  (" + r.code(k) + ")  प्लेटफ़ॉर्म " + r.platform(k), x + 12, y + ts * 1.2f, t);
            t.setColor(Color.WHITE); t.setTextSize(ts * 0.85f);
            c.drawText("उतरे " + g.alightN + ",  चढ़े " + g.boardN, x + 12, y + ts * 2.4f, t);
            int inside = g.stage >= Game.ST_FLAG ? g.onboard : g.onboard - (int) (g.alightN * Math.min(1, g.boardingProgress() * 1.5)) + (int) (g.boardN * g.boardingProgress());
            c.drawText("गाड़ी में यात्री: " + Math.max(0, inside), x + 12, y + ts * 3.5f, t);
            double left = Math.max(0, g.haltLen - g.haltT);
            boolean last = k == r.n - 1;
            String st2 = last ? "यात्रा पूरी हुई" : g.stage == Game.ST_BOARD ? fmt("ठहराव शेष: %d:%02d", (int) left / 60, (int) left % 60)
                    : g.stage == Game.ST_SIGNAL ? "स्टार्टर सिग्नल ऑफ — गार्ड की झंडी का इंतज़ार" : g.stage == Game.ST_FLAG ? "गार्ड सीटी + हरी झंडी…" : "हरी झंडी मिली — हॉर्न देकर चलें";
            c.drawText(st2, x + 12, y + ts * 4.6f, t);
            p.setColor(g.flagGreen ? Color.rgb(30, 190, 70) : Color.rgb(220, 40, 40));
            c.drawCircle(x + 22, y + ts * 5.55f, ts * 0.35f, p);
            t.setColor(g.flagGreen ? Color.rgb(140, 255, 160) : Color.rgb(255, 150, 150));
            c.drawText(g.flagGreen ? "स्टेशन मास्टर: हरी झंडी" : "स्टेशन मास्टर: लाल झंडी (रुकें)", x + 40, y + ts * 5.75f, t);
        }
        // vigilance alarm
        if (g.vcdAlarm && ((int) (time * 4)) % 2 == 0) {
            p.setColor(Color.argb(200, 230, 140, 0)); rf.set(sl + sw * 0.3f, sceneH * 0.36f, sl + sw * 0.7f, sceneH * 0.47f); c.drawRoundRect(rf, 12, 12, p);
            t.setColor(Color.BLACK); t.setTextAlign(Paint.Align.CENTER); t.setTextSize(ts * 1.1f);
            c.drawText("सतर्कता! बटन दबाएँ", sl + sw / 2, sceneH * 0.43f, t);
        }
    }

    private void console(Canvas c, float x0, float x1) {
        p.setColor(Color.rgb(40, 46, 56)); c.drawRect(x0, 0, x1, H, p);
        p.setColor(Color.rgb(55, 62, 74)); c.drawRect(x0 + 3, 3, x1 - 3, H - 3, p);
    }

    private void drawThrottle(Canvas c, Game g) {
        console(c, 0, cw);
        float ts = Math.max(13, H * 0.032f) * Math.min(1.15f, cs);
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.rgb(230, 230, 230)); t.setTextSize(ts * 0.9f);
        c.drawText("थ्रॉटल", cw / 2, ts * 1.3f, t);
        boolean locked = g.throttleLocked();
        t.setTextSize(ts * 1.9f); t.setColor(locked ? Color.rgb(255, 120, 100) : Color.rgb(120, 255, 160));
        c.drawText(locked ? "बंद" : String.valueOf(g.tp.notch), cw / 2, ts * 3.4f, t);
        RectF r = rThrottle;
        p.setColor(Color.rgb(25, 28, 34)); rf.set(r.centerX() - r.width() * 0.16f, r.top, r.centerX() + r.width() * 0.16f, r.bottom); c.drawRoundRect(rf, 10, 10, p);
        t.setTextSize(ts * 0.7f); t.setColor(Color.rgb(200, 200, 200));
        for (int n = 0; n <= 8; n++) {
            float y = r.bottom - r.height() * n / 8f;
            st.setColor(Color.rgb(150, 150, 150)); st.setStrokeWidth(2);
            c.drawLine(r.left + 4, y, r.left + r.width() * 0.25f, y, st);
            t.setTextAlign(Paint.Align.RIGHT); c.drawText(String.valueOf(n), r.right - 2, y + ts * 0.25f, t);
        }
        float hy = r.bottom - r.height() * g.tp.notch / 8f;
        p.setColor(locked ? Color.rgb(120, 120, 120) : Color.rgb(240, 150, 30));
        rf.set(r.left + r.width() * 0.08f, hy - r.height() * 0.035f, r.right - r.width() * 0.22f, hy + r.height() * 0.035f); c.drawRoundRect(rf, 8, 8, p);
        // power bar
        p.setColor(Color.rgb(40, 200, 90)); float ph = (float) (r.height() * g.tp.power);
        c.drawRect(r.left + 2, r.bottom - ph, r.left + 7, r.bottom, p);
        // horn
        boolean hp = g.horn;
        p.setColor(hp ? Color.rgb(255, 210, 60) : Color.rgb(200, 150, 30));
        c.drawOval(rHorn, p);
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.BLACK); t.setTextSize(ts * 1.05f);
        c.drawText("हॉर्न", rHorn.centerX(), rHorn.centerY() + ts * 0.35f, t);
    }

    private void drawBrake(Canvas c, Game g) {
        console(c, W - cw, W);
        float ts = Math.max(13, H * 0.032f) * Math.min(1.15f, cs);
        TrainPhysics tp = g.tp;
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.rgb(230, 230, 230)); t.setTextSize(ts * 0.9f);
        c.drawText("ट्रेन ब्रेक", W - cw / 2, ts * 1.3f, t);
        t.setTextSize(ts * 1.4f); t.setColor(tp.emergency ? Color.rgb(255, 90, 80) : Color.rgb(140, 200, 255));
        c.drawText(tp.emergency ? "आपात" : Math.round(tp.brakeDemand * 100) + "%", W - cw / 2, ts * 3.2f, t);
        RectF r = rBrake;
        p.setColor(Color.rgb(25, 28, 34)); rf.set(r.centerX() - r.width() * 0.16f, r.top, r.centerX() + r.width() * 0.16f, r.bottom); c.drawRoundRect(rf, 10, 10, p);
        String[] marks = {"छोड़ें", "लैप", "", "", "पूरा"};
        t.setTextSize(ts * 0.6f); t.setTextAlign(Paint.Align.LEFT); t.setColor(Color.rgb(200, 200, 200));
        for (int i = 0; i <= 4; i++) {
            float y = r.top + r.height() * i / 4f;
            st.setColor(Color.rgb(150, 150, 150)); st.setStrokeWidth(2);
            c.drawLine(r.right - r.width() * 0.25f, y, r.right - 4, y, st);
            if (marks[i].length() > 0) c.drawText(marks[i], r.left + 2, y + ts * 0.2f, t);
        }
        float hy = r.top + r.height() * (float) tp.brakeDemand;
        p.setColor(Color.rgb(60, 140, 230));
        rf.set(r.left + r.width() * 0.22f, hy - r.height() * 0.035f, r.right - r.width() * 0.08f, hy + r.height() * 0.035f); c.drawRoundRect(rf, 8, 8, p);
        // emergency mushroom
        p.setColor(tp.emergency ? Color.rgb(255, 60, 50) : Color.rgb(190, 25, 25));
        c.drawOval(rEmerg, p);
        st.setColor(Color.rgb(250, 220, 40)); st.setStrokeWidth(5); c.drawOval(rEmerg, st);
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.WHITE); t.setTextSize(ts * 0.85f);
        c.drawText(tp.emergency && tp.speedKmh() < 0.5 && !g.penalty ? "रीसेट" : "आपात ब्रेक", rEmerg.centerX(), rEmerg.centerY() + ts * 0.3f, t);
    }

    private void drawDash(Canvas c, Game g, float sl, float sw) {
        float top = sceneH + 4, dh = H - top;
        p.setColor(Color.rgb(32, 37, 46)); c.drawRect(sl, top, sl + sw, H, p);
        float ts = Math.max(12, H * 0.028f);
        TrainPhysics tp = g.tp; Route r = g.route;
        // speedometer
        float da = dialBottom - top;
        float rad = Math.min(da * 0.47f, sw * 0.12f);
        float scx = sl + sw * 0.5f, scy = top + da * 0.5f + rad * 0.04f;
        p.setColor(Color.rgb(15, 17, 22)); c.drawCircle(scx, scy, rad, p);
        st.setColor(Color.rgb(90, 95, 105)); st.setStrokeWidth(3); c.drawCircle(scx, scy, rad, st);
        int lim = g.currentLimit();
        float a0 = 135, span = 270; float maxK = 120;
        rf.set(scx - rad * 0.86f, scy - rad * 0.86f, scx + rad * 0.86f, scy + rad * 0.86f);
        st.setStrokeWidth(rad * 0.08f); st.setColor(Color.rgb(200, 40, 40));
        c.drawArc(rf, a0 + span * lim / maxK, span * (maxK - lim) / maxK, false, st);
        st.setStrokeWidth(2); st.setColor(Color.rgb(220, 220, 220));
        t.setTextAlign(Paint.Align.CENTER); t.setTextSize(rad * 0.16f); t.setColor(Color.rgb(220, 220, 220));
        for (int v = 0; v <= 120; v += 10) {
            double a = Math.toRadians(a0 + span * v / maxK);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float r1 = rad * (v % 20 == 0 ? 0.74f : 0.8f);
            c.drawLine(scx + ca * r1, scy + sa * r1, scx + ca * rad * 0.9f, scy + sa * rad * 0.9f, st);
            if (v % 20 == 0) c.drawText(String.valueOf(v), scx + ca * rad * 0.58f, scy + sa * rad * 0.58f + rad * 0.05f, t);
        }
        double kmh = tp.speedKmh();
        double an = Math.toRadians(a0 + span * Math.min(kmh, 125) / maxK);
        st.setColor(Color.rgb(255, 120, 30)); st.setStrokeWidth(rad * 0.045f);
        c.drawLine(scx, scy, scx + (float) Math.cos(an) * rad * 0.82f, scy + (float) Math.sin(an) * rad * 0.82f, st);
        p.setColor(Color.rgb(200, 200, 200)); c.drawCircle(scx, scy, rad * 0.06f, p);
        t.setTextSize(rad * 0.32f); t.setColor(kmh > lim + 2 ? Color.rgb(255, 80, 60) : Color.WHITE);
        c.drawText(String.valueOf((int) Math.round(kmh)), scx, scy + rad * 0.52f, t);
        t.setTextSize(rad * 0.13f); t.setColor(Color.rgb(180, 180, 180)); c.drawText("किमी/घं", scx, scy + rad * 0.70f, t);

        // left info: next station, distance, time
        float lx = sl + 10, ly = top + ts * 1.25f, colW = scx - rad - lx - 10;
        t.setTextAlign(Paint.Align.LEFT);
        int ns = Math.min(g.nextStop(), r.n - 1);
        if (g.phase == Game.PH_HALT && g.haltIdx < r.n - 1) ns = g.haltIdx + 1;
        double dist = r.stopPos[ns] - tp.pos;
        double realDist = dist * r.compressionAt(tp.pos);
        t.setTextSize(ts * 0.85f); t.setColor(Color.rgb(170, 180, 190));
        c.drawText("अगला ठहराव", lx, ly, t);
        t.setTextSize(fit(r.hindi(ns), ts * 1.15f, colW)); t.setColor(Color.rgb(255, 210, 60));
        c.drawText(r.hindi(ns), lx, ly + ts * 1.25f, t);
        t.setTextSize(ts); t.setColor(Color.WHITE);
        c.drawText("दूरी " + Hindi.dist(Math.max(0, dist)) + (r.scale > 1 ? "  (असली " + Hindi.km(realDist / 1000) + ")" : ""), lx, ly + ts * 2.45f, t);
        c.drawText("निर्धारित आगमन " + Hindi.hhmm(r.schedArr(ns)), lx, ly + ts * 3.6f, t);
        double ld = g.liveDelay();
        t.setColor(ld > 5 ? Color.rgb(255, 120, 100) : ld > 1 ? Color.rgb(255, 210, 90) : Color.rgb(130, 255, 160));
        c.drawText("समय " + Hindi.hhmm(g.clockMin) + " (दिन " + Hindi.day(g.clockMin) + ")  " + Hindi.delayText(ld), lx, ly + ts * 4.75f, t);

        // right info: signal, limit, brakes
        float rx = scx + rad + 14, rw = sl + sw - rx - 8;
        int si = g.nextSignalIndex();
        float ry = top + ts * 1.25f;
        if (si < r.signals.size()) {
            Route.Signal s = r.signals.get(si);
            int a = g.aspect(si);
            float bx = rx, bh = ts * 2.6f, bw2 = ts * 1.0f;
            p.setColor(Color.BLACK); rf.set(bx, ry - ts * 0.9f, bx + bw2, ry - ts * 0.9f + bh); c.drawRoundRect(rf, 5, 5, p);
            int[] cols = {Color.rgb(255, 190, 0), Color.rgb(40, 255, 120), Color.rgb(255, 40, 30), Color.rgb(255, 190, 0)};
            boolean[] lit = new boolean[4];
            if (a == Game.GREEN) lit[1] = true; else if (a == Game.RED) lit[2] = true; else if (a == Game.YELLOW) lit[3] = true; else { lit[0] = true; lit[3] = true; }
            for (int i = 0; i < 4; i++) { p.setColor(lit[i] ? cols[i] : Color.rgb(50, 50, 50)); c.drawCircle(bx + bw2 / 2, ry - ts * 0.9f + bh * (i + 0.5f) / 4f, bw2 * 0.3f, p); }
            t.setTextSize(ts * 0.9f); t.setColor(Color.WHITE);
            String nm = s.type == Route.SIG_HOME ? "होम सिग्नल" : s.type == Route.SIG_STARTER ? "स्टार्टर" : "स्वचालित सिग्नल " + s.number;
            c.drawText(nm + ": " + Hindi.aspectName(a), bx + bw2 + 8, ry, t);
            c.drawText("दूरी " + Hindi.dist(s.pos - tp.pos), bx + bw2 + 8, ry + ts * 1.15f, t);
        }
        t.setTextSize(ts); t.setColor(Color.WHITE);
        c.drawText("गति सीमा " + lim + (g.permissiveSig >= 0 ? " (सावधानी)" : ""), rx, ry + ts * 2.6f, t);
        double[] nr = r.nextRestriction(tp.pos, 2500, lim);
        if (nr != null) { t.setColor(Color.rgb(255, 210, 90)); c.drawText("आगे " + (int) nr[1] + " — " + Hindi.dist(nr[0]), rx, ry + ts * 3.7f, t); }
        t.setColor(Color.rgb(170, 200, 230)); t.setTextSize(ts * 0.85f);
        c.drawText(fmt("BP %.1f  BC %.1f kg/cm²  ढलान %+.1f‰", tp.brakePipe(), tp.brakeCylPressure(), r.grade(tp.pos) * 1000), rx, ry + ts * 4.75f, t);

        // buttons
        button(c, rLight, g.headlight ? "हेडलाइट ●" : "हेडलाइट ○", g.headlight ? Color.rgb(200, 170, 40) : Color.rgb(70, 75, 85));
        String rev = tp.reverser == 1 ? "आगे F" : tp.reverser == 0 ? "न्यूट्रल N" : "पीछे R";
        button(c, rRev, "रिवर्सर: " + rev, tp.reverser == 1 ? Color.rgb(40, 110, 70) : Color.rgb(150, 90, 30));
        button(c, rVcd, "सतर्कता", g.vcdAlarm ? Color.rgb(230, 140, 0) : Color.rgb(70, 75, 85));
        button(c, rView, backView ? "आगे देखें" : "पीछे देखें", Color.rgb(60, 80, 120));
        button(c, rPause, "॥ रोकें", Color.rgb(70, 75, 85));
    }
    private float fit(String s, float size, float w) { t.setTextSize(size); float m = t.measureText(s); return m > w ? size * w / m : size; }
    private void button(Canvas c, RectF r, String label, int col) {
        p.setColor(col); c.drawRoundRect(r, 10, 10, p);
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.WHITE);
        t.setTextSize(fit(label, Math.min(r.height() * 0.42f, H * 0.03f), r.width() - 10));
        c.drawText(label, r.centerX(), r.centerY() + t.getTextSize() * 0.35f, t);
    }

    private void drawPauseMenu(Canvas c) {
        p.setColor(Color.argb(200, 0, 0, 0)); c.drawRect(0, 0, W, H, p);
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.WHITE); t.setTextSize(H * 0.06f);
        c.drawText("खेल रुका है", W / 2, H * 0.27f, t);
        button(c, rMenuA, "▶ जारी रखें", Color.rgb(40, 130, 70));
        button(c, rMenuB, game.phase == Game.PH_HALT ? "सहेजें और मुख्य मेनू" : "मुख्य मेनू (पिछले स्टेशन से जारी)", Color.rgb(50, 90, 160));
        button(c, rMenuC, "यात्रा छोड़ें", Color.rgb(150, 50, 40));
    }

    private void drawReport(Canvas c, Game g) {
        p.setColor(Color.argb(235, 12, 18, 30)); c.drawRect(0, 0, W, H, p);
        Score s = g.score;
        t.setTextAlign(Paint.Align.CENTER); t.setColor(Color.rgb(255, 210, 60)); t.setTextSize(H * 0.055f);
        c.drawText("यात्रा रिपोर्ट कार्ड — गाड़ी 14619 त्रिपुरा सुंदरी एक्सप्रेस", W / 2, H * 0.09f, t);
        t.setTextSize(H * 0.036f); t.setColor(Color.WHITE);
        c.drawText(g.route.hindi(0) + " → " + g.route.hindi(g.route.n - 1) + "   (पैमाना 1:" + g.route.scale + ")", W / 2, H * 0.155f, t);
        String[] lines = s.reportLines();
        t.setTextAlign(Paint.Align.LEFT); t.setTextSize(H * 0.034f);
        for (int i = 0; i < lines.length; i++) c.drawText(lines[i], W * 0.08f, H * (0.24f + i * 0.058f), t);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(H * 0.075f); t.setColor(Color.rgb(120, 255, 150));
        c.drawText("ग्रेड: " + s.grade() + "   (" + s.percent() + "%)   कुल अंक: " + s.total(), W / 2, H * 0.76f, t);
        t.setTextSize(H * 0.042f); t.setColor(Color.rgb(255, 230, 160));
        c.drawText("उपाधि: " + s.title(), W / 2, H * 0.835f, t);
        button(c, rMenuC.left > 0 ? rf2(W * 0.36f, H * 0.87f, W * 0.64f, H * 0.97f) : rMenuC, "मुख्य मेनू", Color.rgb(50, 90, 160));
    }
    private final RectF rEnd = new RectF();
    private RectF rf2(float a, float b, float cc, float d) { rEnd.set(a, b, cc, d); return rEnd; }

    // ------------------------------------------------------------------ touch
    @Override public boolean onTouchEvent(MotionEvent e) {
        synchronized (game) { return touch(e); }
    }
    private boolean touch(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        int id = e.getPointerId(idx);
        float x = e.getX(idx), y = e.getY(idx);
        Game g = game;
        if (g.ended) {
            if (action == MotionEvent.ACTION_UP && rEnd.contains(x, y)) host.onExit(false);
            return true;
        }
        if (paused) {
            if (action == MotionEvent.ACTION_UP) {
                if (rMenuA.contains(x, y)) { paused = false; }
                else if (rMenuB.contains(x, y)) host.onExit(true);
                else if (rMenuC.contains(x, y)) host.onExit(false);
            }
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (x < cw) {
                    if (rHorn.contains(x, y) || y > rHorn.top) { hornPtr = id; g.setHorn(true); }
                    else { throttlePtr = id; setThrottleFromY(y); if (userView && backView) { backView = false; userView = false; } }
                } else if (x > W - cw) {
                    if (y > rEmerg.top) { g.pressEmergency(); vibrate(60); }
                    else { brakePtr = id; setBrakeFromY(y); }
                } else if (rLight.contains(x, y)) { g.toggleHeadlight(); click(); }
                else if (rRev.contains(x, y)) { if (g.cycleReverser()) sound.trigger(Game.SND_CLUNK); }
                else if (rVcd.contains(x, y)) { g.vcdAck(); click(); }
                else if (rView.contains(x, y)) { backView = !backView; userView = backView; click(); }
                else if (rPause.contains(x, y)) { paused = true; g.setHorn(false); }
                else if (rTts.contains(x, y) && voice != null && !voice.hasHindi()) host.openTtsSettings();
                else g.vcdAck();
                return true;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int pid = e.getPointerId(i);
                    if (pid == throttlePtr) setThrottleFromY(e.getY(i));
                    else if (pid == brakePtr) setBrakeFromY(e.getY(i));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                if (action == MotionEvent.ACTION_CANCEL) { throttlePtr = brakePtr = -1; hornPtr = -1; g.setHorn(false); return true; }
                if (id == hornPtr) { hornPtr = -1; g.setHorn(false); }
                if (id == throttlePtr) throttlePtr = -1;
                if (id == brakePtr) brakePtr = -1;
                return true;
        }
        return true;
    }
    private int lastNotchSet = -1;
    private void setThrottleFromY(float y) {
        float f = (rThrottle.bottom - y) / rThrottle.height();
        int n = Math.round(Math.max(0, Math.min(1, f)) * 8);
        if (n != game.tp.notch) { game.setNotch(n); if (game.tp.notch == n) click(); }
    }
    private void setBrakeFromY(float y) {
        float f = (y - rBrake.top) / rBrake.height();
        double b = Math.max(0, Math.min(1, f));
        if (b < 0.04) b = 0;
        game.setBrake(b);
    }
    private void click() { vibrate(15); }
    void vibrate(int ms) { if (host instanceof GameActivity) ((GameActivity) host).vibrate(ms); }
}
