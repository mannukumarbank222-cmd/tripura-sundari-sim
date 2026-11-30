package com.playrang.trainsim;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.List;

/**
 * Driver's-cab first-person view, pseudo-3D with Canvas:
 * converging broad-gauge rails, sleepers, ballast, OHE masts / telegraph poles,
 * trees, fields, platforms, station buildings with yellow Hindi/English name boards,
 * colour-light signals, level crossings, bridges, tunnels, day/night sky,
 * and the look-back view along the platform (passengers, station master, guard).
 */
public final class SceneRenderer {
    static final int K = 170;
    static final float Z0 = 2.4f, ZR = 1.04f;
    static final float GAUGE_HALF = 0.838f; // 1676 mm broad gauge
    final float[] zs = new float[K], xs = new float[K], es = new float[K];
    final float lnZR = (float) Math.log(ZR);

    float cx, hy, f, camH = 3.6f, camX = -0.55f;
    float L, T, W, H;
    double yaw; double lastPos = Double.NaN;

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint add = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient headShader; private int headKeyY, headKeyF;
    final Path path = new Path(), path2 = new Path();
    final RectF rf = new RectF();
    private int skyKey = -1; private LinearGradient skyShader;
    final float[] starX = new float[90], starY = new float[90];

    // sorted object list
    static final int MAXO = 400;
    final float[] oz = new float[MAXO]; final int[] otype = new int[MAXO]; final float[] oa = new float[MAXO], ob = new float[MAXO]; final int[] oi = new int[MAXO];
    final int[] order = new int[MAXO];
    int on;
    static final int O_TREE = 1, O_MAST = 2, O_TPOLE = 3, O_KM = 4, O_SIGNAL = 5, O_BOARD = 6, O_NAMEBOARD = 7, O_BUILDING = 8, O_LAMP = 9,
            O_PERSON = 10, O_SM = 11, O_GATE = 12, O_GHOST = 13, O_HUT = 14, O_TRUSS = 15, O_STOPBOARD = 16, O_PORTAL = 17, O_SHELTER = 18, O_LIMIT = 19, O_HOUSE = 20;

    public SceneRenderer() {
        fill.setStyle(Paint.Style.FILL);
        line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Typeface.DEFAULT_BOLD); text.setTextAlign(Paint.Align.CENTER);
        add.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD));
        for (int i = 0; i < starX.length; i++) { starX[i] = (float) Route.rnd(i * 13 + 1); starY[i] = (float) Route.rnd(i * 17 + 5); }
        for (int k = 0; k < K; k++) zs[k] = (float) (Z0 * Math.pow(ZR, k));
    }

    // ------------------------------------------------------------ projection
    private float ix, ie;
    private void interp(float z) {
        if (z <= Z0) { ix = xs[0] * z / Z0; ie = 0; return; }
        float kf = (float) (Math.log(z / Z0) / lnZR);
        int k = (int) kf; if (k >= K - 1) { ix = xs[K - 1]; ie = es[K - 1]; return; }
        float t = kf - k;
        ix = xs[k] + (xs[k + 1] - xs[k]) * t; ie = es[k] + (es[k + 1] - es[k]) * t;
    }
    private float sx(float z, float X) { interp(z); return cx + (ix + X - camX) * f / z; }
    private float sy(float z, float Y) { interp(z); return hy + (camH - Y - ie) * f / z; }
    private float scl(float z) { return f / z; }

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }
    /** darken a day colour according to daylight */
    private float dl;
    private int dc(int c) { return mix(Color.rgb((int) (Color.red(c) * 0.17), (int) (Color.green(c) * 0.19), (int) (Color.blue(c) * 0.26) + 10), c, dl); }

    // ------------------------------------------------------------ front view
    public void drawFront(Canvas c, Game g, float left, float top, float w, float h, float time) {
        L = left; T = top; W = w; H = h;
        cx = left + w * 0.5f; hy = top + h * 0.40f; f = w * 0.62f;
        Route r = g.route;
        double pos = g.tp.pos;
        if (!Double.isNaN(lastPos)) yaw += r.curvature(pos) * (pos - lastPos);
        lastPos = pos;
        dl = (float) g.daylight();
        boolean inTunnel = g.inTunnel();
        // geometry samples
        double hd = 0, x = 0; double e0 = r.elevation(pos), g0 = r.grade(pos);
        float prevZ = 0;
        for (int k = 0; k < K; k++) {
            float z = zs[k]; float dz = z - prevZ;
            hd += r.curvature(pos + z - dz * 0.5) * dz; x += hd * dz;
            xs[k] = (float) x;
            es[k] = (float) (r.elevation(pos + z) - e0 - g0 * z);
            prevZ = z;
        }
        int sec = r.sectionAt(pos);
        int dsec = r.dataSection(sec);
        boolean hill = Route.isHillSection(dsec);
        int region = dsec <= 12 ? 0 : dsec <= 20 ? 1 : 2; // 0 NE, 1 Bihar/UP, 2 Delhi-Haryana-Punjab
        c.save();
        c.clipRect(left, top, left + w, top + h);
        drawSky(c, g, hill, region);
        drawGround(c, g, pos, region);
        drawTrackBed(c, g, pos, sec);
        collectObjects(g, pos, region, time);
        drawObjects(c, g, time, region);
        drawWires(c, g, pos);
        if (inTunnel || dl < 0.9f) drawNight(c, g, inTunnel);
        c.restore();
    }

    private void drawSky(Canvas c, Game g, boolean hill, int region) {
        int key = (int) (dl * 40);
        if (key != skyKey || skyShader == null) {
            skyKey = key;
            float t = dl;
            double tod = g.timeOfDayMin() / 60.0;
            boolean dusk = (tod > 16.5 && tod < 19.2) || (tod > 4.6 && tod < 7.0);
            int top = mix(Color.rgb(6, 10, 30), Color.rgb(70, 140, 220), t);
            int bot = mix(Color.rgb(20, 28, 60), dusk ? Color.rgb(250, 170, 110) : Color.rgb(190, 220, 245), t);
            skyShader = new LinearGradient(0, T, 0, hy, top, bot, Shader.TileMode.CLAMP);
        }
        fill.setShader(skyShader);
        c.drawRect(L, T, L + W, hy + 2, fill);
        fill.setShader(null);
        if (dl < 0.5f) {
            fill.setColor(Color.argb((int) (220 * (1 - dl * 2)), 255, 255, 230));
            for (int i = 0; i < starX.length; i++) c.drawCircle(L + starX[i] * W, T + starY[i] * (hy - T) * 0.9f, 1.4f, fill);
        }
        // sun / moon drifts with heading
        double tod = g.timeOfDayMin() / 60.0;
        float yawShift = (float) ((yaw * 600) % (W * 3));
        if (dl > 0.05f) {
            float sxp = L + W * 0.7f - yawShift * 0.2f; sxp = ((sxp - L) % W + W) % W + L;
            float elev = (float) Math.sin(Math.PI * Math.max(0, Math.min(1, (tod - 5.5) / 13.0)));
            float syp = hy - (hy - T) * 0.85f * elev;
            fill.setColor(Color.argb((int) (255 * Math.min(1, dl * 1.5)), 255, 240, 200));
            c.drawCircle(sxp, syp, W * 0.018f, fill);
        } else {
            fill.setColor(Color.rgb(230, 230, 210));
            c.drawCircle(L + W * 0.25f, T + (hy - T) * 0.25f, W * 0.013f, fill);
        }
        // distant hills / treeline
        int hillCol = dc(hill ? Color.rgb(70, 110, 105) : region == 2 ? Color.rgb(150, 160, 140) : Color.rgb(85, 120, 90));
        fill.setColor(hillCol);
        path.reset(); path.moveTo(L, hy + 2);
        float amp = hill ? (hy - T) * 0.55f : (hy - T) * (region == 2 ? 0.05f : 0.10f);
        for (int i = 0; i <= 48; i++) {
            float xx = L + W * i / 48f;
            double u = (i / 48.0) * 6 + yaw * 3.0;
            double hgt = 0.5 + 0.3 * Math.sin(u * 1.3) + 0.2 * Math.sin(u * 3.7 + 1) + 0.1 * Math.sin(u * 9.1);
            path.lineTo(xx, hy - (float) (amp * hgt));
        }
        path.lineTo(L + W, hy + 2); path.close();
        c.drawPath(path, fill);
        if (hill) { // nearer ridge
            fill.setColor(dc(Color.rgb(45, 85, 60)));
            path.reset(); path.moveTo(L, hy + 2);
            for (int i = 0; i <= 40; i++) {
                float xx = L + W * i / 40f; double u = (i / 40.0) * 4 + yaw * 6.0 + 3;
                double hgt = 0.45 + 0.35 * Math.sin(u * 1.7) + 0.2 * Math.sin(u * 4.3);
                path.lineTo(xx, hy - (float) ((hy - T) * 0.32f * hgt));
            }
            path.lineTo(L + W, hy + 2); path.close(); c.drawPath(path, fill);
        }
    }

    private void drawGround(Canvas c, Game g, double pos, int region) {
        int baseA, baseB;
        if (region == 0) { baseA = Color.rgb(70, 135, 60); baseB = Color.rgb(95, 150, 70); }
        else if (region == 1) { baseA = Color.rgb(110, 150, 60); baseB = Color.rgb(170, 170, 70); } // wheat + mustard
        else { baseA = Color.rgb(150, 155, 80); baseB = Color.rgb(185, 170, 100); }
        fill.setColor(dc(baseA));
        c.drawRect(L, hy, L + W, T + H, fill);
        // moving field bands (world-anchored so they stream past)
        float band = 30f;
        long b0 = (long) Math.floor((pos + Z0) / band);
        for (long bi = b0; bi < b0 + 26; bi++) {
            float z0 = (float) (bi * band - pos), z1 = z0 + band * 0.5f;
            if (z1 <= Z0) continue; if (z0 < Z0) z0 = Z0;
            float y0 = sy(z0, 0), y1 = sy(z1, 0);
            fill.setColor(dc(Route.rnd(bi) < 0.5 ? baseB : mix(baseA, Color.rgb(120, 100, 60), 0.25f)));
            c.drawRect(L, Math.min(y0, y1), L + W, Math.max(y0, y1), fill);
        }
        // water under bridges
        Route r = g.route;
        for (Route.Mark m : r.bridges) {
            float za = (float) (m.start - pos), zb = (float) (m.end - pos);
            if (zb < Z0 || za > 1500) continue;
            float z0 = Math.max(Z0, za + 15), z1 = Math.min(1500, zb - 15);
            if (z1 <= z0) continue;
            float y0 = sy(z0, -6), y1 = sy(z1, -6);
            fill.setColor(dc(Color.rgb(70, 120, 160)));
            c.drawRect(L, Math.min(y0, y1), L + W, Math.max(y0, y1), fill);
            line.setColor(dc(Color.rgb(170, 210, 230))); line.setStrokeWidth(1.5f);
            for (int i = 0; i < 12; i++) {
                float zz = z0 + (z1 - z0) * (float) Route.rnd(i * 7 + (long) (pos / 30));
                float yy = sy(zz, -6); float xx = L + W * (float) Route.rnd(i * 11 + 3);
                c.drawLine(xx, yy, xx + 30 * scl(zz) / 10f, yy, line);
            }
        }
    }

    private void drawTrackBed(Canvas c, Game g, double pos, int sec) {
        Route r = g.route;
        boolean dbl = r.doubleLine(pos);
        // ballast (wider for double line)
        float bl = -2.9f, br = dbl ? 7.9f : 2.9f;
        path.reset();
        for (int k = 0; k < K; k++) { float z = zs[k]; float X = sx(z, bl), Y = sy(z, 0); if (k == 0) path.moveTo(X, Y); else path.lineTo(X, Y); }
        for (int k = K - 1; k >= 0; k--) { float z = zs[k]; path.lineTo(sx(z, br), sy(z, 0)); }
        path.close();
        fill.setColor(dc(Color.rgb(120, 110, 100)));
        c.drawPath(path, fill);
        drawRails(c, pos, 0);
        if (dbl) drawRails(c, pos, 5.0f);
    }

    private void drawRails(Canvas c, double pos, float off) {
        // sleepers (PSC, 600 mm spacing)
        line.setColor(dc(Color.rgb(165, 160, 150)));
        line.setStrokeCap(Paint.Cap.BUTT);
        double sp = 0.6;
        double s0 = Math.ceil((pos + Z0) / sp) * sp;
        for (int i = 0; i < 400; i++) {
            float z = (float) (s0 + i * sp - pos);
            if (z > 110) break;
            if (z > 50 && (i & 1) == 1) continue;
            line.setStrokeWidth(Math.max(1, 0.25f * f * camH / (z * z)));
            float y = sy(z, 0.05f);
            c.drawLine(sx(z, off - 1.35f), y, sx(z, off + 1.35f), y, line);
        }
        line.setStrokeCap(Paint.Cap.ROUND);
        // rails as filled strips
        for (int side = -1; side <= 1; side += 2) {
            float X = off + side * GAUGE_HALF;
            path.reset();
            for (int k = 0; k < K; k++) { float z = zs[k]; float a = sx(z, X - 0.04f), b = sy(z, 0.17f); if (k == 0) path.moveTo(a, b); else path.lineTo(a, b); }
            for (int k = K - 1; k >= 0; k--) { float z = zs[k]; path.lineTo(sx(z, X + 0.04f), sy(z, 0.17f)); }
            path.close();
            fill.setColor(dc(Color.rgb(205, 205, 210)));
            c.drawPath(path, fill);
            // rail web shadow
            line.setColor(dc(Color.rgb(70, 60, 55))); line.setStrokeWidth(1.2f);
            path2.reset();
            for (int k = 0; k < K; k += 2) { float z = zs[k]; float a = sx(z, X + side * 0.05f), b = sy(z, 0.05f); if (k == 0) path2.moveTo(a, b); else path2.lineTo(a, b); }
            c.drawPath(path2, line);
        }
    }

    // ------------------------------------------------------------ objects
    private boolean add(float z, int type, float a, float b, int i) {
        if (on >= MAXO || z < Z0 || z > 1500) return false;
        oz[on] = z; otype[on] = type; oa[on] = a; ob[on] = b; oi[on] = i; on++;
        return true;
    }

    private void collectObjects(Game g, double pos, int region, float time) {
        on = 0;
        Route r = g.route;
        int sec = r.sectionAt(pos);
        boolean ohe = Route.isElectrified(r.dataSection(sec));
        // trees & houses: cells of 22 m on each side
        double cell = 22;
        long c0 = (long) Math.floor(pos / cell);
        for (long ci = c0; ci < c0 + 60; ci++) {
            double wz = ci * cell;
            float z = (float) (wz - pos);
            if (z < Z0) continue;
            for (int s = -1; s <= 1; s += 2) {
                double rr = Route.rnd(ci * 2 + (s > 0 ? 1 : 0));
                if (nearStation(r, wz, 700)) { if (rr < 0.9) continue; }
                if (r.markAt(wz, Route.MK_BRIDGE) != null || r.markAt(wz, Route.MK_TUNNEL) != null) continue;
                double dens = region == 0 ? 0.7 : region == 1 ? 0.45 : 0.3;
                if (rr < dens) {
                    float lat = (float) (s * (8 + 40 * Route.rnd(ci * 5 + s + 7)));
                    if (r.doubleLine(wz) && s > 0) lat += 5;
                    add(z + (float) (Route.rnd(ci * 3 + s) * cell), O_TREE, lat, (float) Route.rnd(ci * 9 + s), (int) (ci & 0xffff));
                } else if (rr > 0.97) {
                    float lat = (float) (s * (18 + 30 * Route.rnd(ci * 5 + s + 9)));
                    add(z, O_HOUSE, lat, (float) Route.rnd(ci * 19 + s), 0);
                }
            }
        }
        boolean inTun;
        // masts / poles
        double ms = ohe ? 60 : 50;
        long m0 = (long) Math.ceil(pos / ms);
        for (long mi = m0; mi < m0 + 30; mi++) {
            double wz = mi * ms; float z = (float) (wz - pos);
            inTun = r.markAt(wz, Route.MK_TUNNEL) != null;
            if (inTun) continue;
            if (ohe) add(z, O_MAST, -3.4f, 0, 0); else add(z, O_TPOLE, 6.5f + (r.doubleLine(wz) ? 5 : 0), 0, 0);
        }
        // km posts (each game km, labelled with real km)
        long k0 = (long) Math.ceil(pos / 1000.0);
        for (long ki = k0; ki < k0 + 2; ki++) add((float) (ki * 1000 - pos), O_KM, -3.1f, (float) r.realKmAt(ki * 1000), 0);
        // signals
        List<Route.Signal> S = r.signals;
        int si = r.signalAfter(pos - 2);
        for (int i = si; i < S.size() && i < si + 4; i++) {
            Route.Signal s = S.get(i); float z = (float) (s.pos - pos);
            if (z > 1500) break;
            add(z, O_SIGNAL, -2.7f, g.aspect(i), i);
        }
        // marks: passing stations, bridges, tunnels, LCs
        List<Route.Mark> M = r.marks;
        int mi = r.firstMarkEndingAfter(pos - 6000);
        for (int i = mi; i < M.size(); i++) {
            Route.Mark m = M.get(i);
            if (m.start - pos > 1500) break;
            if (m.end < pos - 5) continue;
            if (m.kind == Route.MK_LC) {
                float z = (float) (m.start - pos);
                add(z, O_GATE, -1, 0, 0); add(z, O_GATE, 1, 0, 0);
                add(z - 12, O_HUT, -9, 0, 0);
                add(z - (r.scale == 1 ? 600 : 400), O_BOARD, -2.9f, 1, 0); // whistle board
            } else if (m.kind == Route.MK_PASS) {
                addStation(g, pos, m.start + 300, 300, 300, true, false, m.ref, time);
            } else if (m.kind == Route.MK_BRIDGE) {
                for (double wz = Math.max(m.start, pos + Z0); wz < m.end && wz < pos + 1500; wz += 9) {
                    float z = (float) (wz - pos);
                    add(z, O_TRUSS, -3.3f, (float) Math.min(9, wz - m.start), 0);
                    add(z, O_TRUSS, 3.3f + (r.doubleLine(wz) ? 5 : 0), (float) Math.min(9, wz - m.start), 0);
                }
            } else if (m.kind == Route.MK_TUNNEL) {
                float za = (float) (m.start - pos), zb = (float) (m.end - pos);
                if (za > Z0) add(za, O_PORTAL, 0, 0, 0);
                if (zb > Z0 && za < Z0) add(zb, O_PORTAL, 1, 0, 0);
            }
        }
        // halts
        for (int k = Math.max(0, sec - 1); k <= Math.min(r.n - 1, sec + 2); k++) {
            double sp = r.stopPos[k];
            if (sp + 60 < pos || sp - Route.PLATFORM_LEN - 400 > pos + 1500) continue;
            addStation(g, pos, sp, Route.PLATFORM_LEN, 25, false, r.platformLeft[k], k, time);
        }
        // speed limit boards
        for (Route.Zone zn : r.zones) {
            float z = (float) (zn.start - pos);
            if (z > Z0 && z < 1500) add(z, O_LIMIT, -3.0f, zn.limit, 0);
            float ze = (float) (zn.end + Route.TRAIN_LEN - pos);
            if (ze > Z0 && ze < 1500 && zn.kind != 2) add(ze, O_LIMIT, -3.0f, -1, 0);
        }
        // preceding train
        if (g.ghost) {
            float z = (float) (g.ghostPos - 600 - pos);
            if (z > Z0 && z < 1500) add(z, O_GHOST, 0, 0, 0);
        }
        // station master beside the loco during a halt
        if (g.phase == Game.PH_HALT && g.haltIdx < r.n - 1) {
            boolean leftP = r.platformLeft[g.haltIdx];
            float z = (float) (r.stopPos[g.haltIdx] + 7 - pos);
            add(z, O_SM, leftP ? -3.2f : 3.2f, 0, 0);
        }
    }

    private boolean nearStation(Route r, double wz, double d) {
        int k = r.sectionAt(wz);
        if (Math.abs(r.stopPos[k] - wz) < d + Route.PLATFORM_LEN || (k + 1 < r.n && Math.abs(r.stopPos[k + 1] - wz) < d + Route.PLATFORM_LEN)) return true;
        return false;
    }

    /** platform from (end - len) to end; boards etc. */
    private void addStation(Game g, double pos, double endPos, double len, double after, boolean passing, boolean leftSide, int ref, float time) {
        Route r = g.route;
        int side = passing ? ((ref & 1) == 0 ? -1 : 1) : (leftSide ? -1 : 1);
        float off = (side > 0 && r.doubleLine(endPos)) ? 5 : 0;
        float startZ = (float) (endPos - len - pos), endZ = (float) (endPos + after - pos);
        // the platform slab is drawn as an object at its far end so it sorts behind nearer things
        add(Math.min(endZ, 1499), O_SHELTER, side, startZ, (int) off * 2 + (passing ? 1 : 0)); // platform + shelter
        // name boards at both ends + middle, building near middle
        int nameRef = passing ? -1 - ref : ref;
        add(startZ + 15, O_NAMEBOARD, side * (6.0f + off), 0, nameRef);
        add(startZ + (float) len * 0.5f, O_NAMEBOARD, side * (6.0f + off), 0, nameRef);
        add(endZ - 30, O_NAMEBOARD, side * (6.0f + off), 0, nameRef);
        add(startZ + (float) len * 0.45f, O_BUILDING, side * (15.0f + off), passing ? 0.6f : 1.0f, nameRef);
        for (float z = startZ + 30; z < endZ; z += 45) add(z, O_LAMP, side * (4.6f + off), 0, 0);
        if (!passing) add((float) (endPos - pos), O_STOPBOARD, side * (2.6f + off), 0, 0);
        // waiting passengers ahead on the platform
        int crowd = passing ? 6 : 10 + r.size(ref) * 14;
        boolean here = !passing && g.phase == Game.PH_HALT && g.haltIdx == ref;
        for (int i = 0; i < crowd; i++) {
            double rr = Route.rnd(ref * 977L + i * 31 + (passing ? 5 : 0));
            float z = startZ + (float) (rr * len);
            if (here && z < 25) continue;
            float lat = side * (2.8f + off + (float) Route.rnd(i * 7 + ref) * 5f);
            add(z, O_PERSON, lat, (float) Route.rnd(i * 3 + ref * 5 + 1), i);
        }
    }

    private void drawObjects(Canvas c, Game g, float time, int region) {
        for (int i = 0; i < on; i++) order[i] = i;
        // insertion sort by z descending
        for (int i = 1; i < on; i++) {
            int v = order[i]; float zv = oz[v]; int j = i - 1;
            while (j >= 0 && oz[order[j]] < zv) { order[j + 1] = order[j]; j--; }
            order[j + 1] = v;
        }
        float dlBase = dl;
        for (int n = 0; n < on; n++) {
            int i = order[n];
            float z = oz[i];
            int ty = otype[i];
            boolean lit = ty == O_SHELTER || ty == O_NAMEBOARD || ty == O_BUILDING || ty == O_LAMP || ty == O_PERSON || ty == O_SM || ty == O_STOPBOARD;
            dl = lit ? Math.max(dlBase, 0.55f) : dlBase; // station lights
            switch (otype[i]) {
                case O_TREE: drawTree(c, z, oa[i], ob[i], region); break;
                case O_HOUSE: drawHouse(c, z, oa[i], ob[i]); break;
                case O_MAST: drawMast(c, z, oa[i]); break;
                case O_TPOLE: drawTPole(c, z, oa[i]); break;
                case O_KM: drawKm(c, z, oa[i], ob[i]); break;
                case O_SIGNAL: drawSignal(c, g, z, oa[i], (int) ob[i], oi[i], time); break;
                case O_BOARD: drawWhistleBoard(c, z, oa[i]); break;
                case O_LIMIT: drawLimitBoard(c, z, oa[i], (int) ob[i]); break;
                case O_NAMEBOARD: drawNameBoard(c, g, z, oa[i], oi[i]); break;
                case O_BUILDING: drawBuilding(c, g, z, oa[i], ob[i], oi[i]); break;
                case O_LAMP: drawLamp(c, z, oa[i]); break;
                case O_PERSON: drawPerson(c, z, oa[i], ob[i], time, oi[i], false); break;
                case O_SM: drawStationMaster(c, g, z, oa[i], time); break;
                case O_GATE: drawGate(c, z, oa[i]); break;
                case O_HUT: drawHut(c, z, oa[i]); break;
                case O_TRUSS: drawTruss(c, z, oa[i], ob[i]); break;
                case O_STOPBOARD: drawStopBoard(c, z, oa[i]); break;
                case O_PORTAL: drawPortal(c, z, oa[i]); break;
                case O_SHELTER: drawPlatform(c, g, z, oa[i], ob[i], oi[i] >> 1, oi[i] & 1); break;
                case O_GHOST: drawGhost(c, z, time); break;
            }
        }
        dl = dlBase;
    }

    private void drawPlatform(Canvas c, Game g, float zEnd, float sideF, float zStart, int off, int passingFlag) {
        int side = sideF < 0 ? -1 : 1;
        float z0 = Math.max(Z0, zStart), z1 = Math.min(1499, zEnd);
        if (z1 <= z0) return;
        float inner = side * (1.75f + off), outer = side * (11f + off);
        float Yt = 0.84f;
        // top surface
        path.reset();
        int steps = 18;
        for (int i = 0; i <= steps; i++) { float z = z0 + (z1 - z0) * i / steps; float a = sx(z, inner), b = sy(z, Yt); if (i == 0) path.moveTo(a, b); else path.lineTo(a, b); }
        for (int i = steps; i >= 0; i--) { float z = z0 + (z1 - z0) * i / steps; path.lineTo(sx(z, outer), sy(z, Yt)); }
        path.close();
        fill.setColor(dc(Color.rgb(175, 165, 150))); c.drawPath(path, fill);
        // vertical face towards track
        path.reset();
        for (int i = 0; i <= steps; i++) { float z = z0 + (z1 - z0) * i / steps; float a = sx(z, inner), b = sy(z, Yt); if (i == 0) path.moveTo(a, b); else path.lineTo(a, b); }
        for (int i = steps; i >= 0; i--) { float z = z0 + (z1 - z0) * i / steps; path.lineTo(sx(z, inner), sy(z, 0)); }
        path.close();
        fill.setColor(dc(Color.rgb(120, 112, 105))); c.drawPath(path, fill);
        // yellow safety line + white edge (flat strips on the platform top)
        strip(c, z0, z1, inner + side * 0.85f, inner + side * 1.0f, Yt + 0.01f, dc(Color.rgb(240, 200, 30)), steps);
        strip(c, z0, z1, inner, inner + side * 0.12f, Yt + 0.01f, dc(Color.rgb(235, 235, 230)), steps);
        // shelter roof over the middle part (on posts)
        float rz0 = Math.max(Z0 + 1, zStart + (zEnd - zStart) * 0.25f), rz1 = Math.min(1499, zStart + (zEnd - zStart) * 0.75f);
        if (passingFlag == 0 && rz1 > rz0) {
            float ri = side * (3.4f + off), ro = side * (10f + off), Y = 5.0f;
            line.setColor(dc(Color.rgb(90, 90, 95)));
            for (float z = rz0; z < rz1; z += 12) { line.setStrokeWidth(Math.max(1, 0.25f * scl(z))); float xx = sx(z, side * (6.5f + off)); c.drawLine(xx, sy(z, Yt), xx, sy(z, Y), line); }
            path.reset();
            path.moveTo(sx(rz0, ri), sy(rz0, Y)); path.lineTo(sx(rz1, ri), sy(rz1, Y)); path.lineTo(sx(rz1, ro), sy(rz1, Y + 0.8f)); path.lineTo(sx(rz0, ro), sy(rz0, Y + 0.8f)); path.close();
            fill.setColor(dc(Color.rgb(150, 60, 45))); c.drawPath(path, fill);
            path.reset();
            path.moveTo(sx(rz0, ri), sy(rz0, Y)); path.lineTo(sx(rz1, ri), sy(rz1, Y)); path.lineTo(sx(rz1, ri), sy(rz1, Y - 0.35f)); path.lineTo(sx(rz0, ri), sy(rz0, Y - 0.35f)); path.close();
            fill.setColor(dc(Color.rgb(230, 215, 190))); c.drawPath(path, fill);
        }
    }

    private void strip(Canvas c, float z0, float z1, float xa, float xb, float Y, int col, int steps) {
        path.reset();
        for (int i = 0; i <= steps; i++) { float z = z0 + (z1 - z0) * i / steps; float a = sx(z, xa), b = sy(z, Y); if (i == 0) path.moveTo(a, b); else path.lineTo(a, b); }
        for (int i = steps; i >= 0; i--) { float z = z0 + (z1 - z0) * i / steps; path.lineTo(sx(z, xb), sy(z, Y)); }
        path.close();
        fill.setColor(col); c.drawPath(path, fill);
    }
    private void drawTree(Canvas c, float z, float lat, float v, int region) {
        float k = scl(z);
        float h = (6 + 9 * v) * (region == 2 ? 1.3f : 1);
        float x = sx(z, lat), yb = sy(z, 0), yt = sy(z, h);
        if (x < L - 200 || x > L + W + 200) return;
        boolean palm = region == 0 && v < 0.35f;
        line.setColor(dc(Color.rgb(90, 65, 45))); line.setStrokeWidth(Math.max(1, (palm ? 0.25f : 0.45f) * k));
        c.drawLine(x, yb, x, yt + (palm ? 0 : (yb - yt) * 0.35f), line);
        if (palm) {
            line.setColor(dc(Color.rgb(50, 120, 50))); line.setStrokeWidth(Math.max(1, 0.25f * k));
            for (int i = 0; i < 6; i++) { double a = Math.PI * (i / 5.0); c.drawLine(x, yt, x + (float) Math.cos(a) * 3 * k, yt + (float) (Math.abs(Math.sin(a)) * 1.6f * k - 0.6f * k), line); }
        } else {
            int col = region == 2 ? Color.rgb(85, 120, 70) : (v > 0.7f ? Color.rgb(40, 100, 45) : Color.rgb(55, 120, 50));
            fill.setColor(dc(col));
            float rad = (2.2f + 2.0f * v) * k * (region == 2 ? 0.7f : 1);
            float cyy = yt + rad * 0.6f;
            c.drawCircle(x, cyy, rad, fill);
            fill.setColor(dc(mix(col, Color.WHITE, 0.12f)));
            c.drawCircle(x - rad * 0.35f, cyy - rad * 0.3f, rad * 0.6f, fill);
        }
    }
    private void drawHouse(Canvas c, float z, float lat, float v) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0);
        if (x < L - 300 || x > L + W + 300) return;
        float w = 7 * k, h = 3.5f * k;
        fill.setColor(dc(v > 0.5f ? Color.rgb(200, 180, 150) : Color.rgb(210, 200, 185)));
        c.drawRect(x - w / 2, yb - h, x + w / 2, yb, fill);
        fill.setColor(dc(v > 0.5f ? Color.rgb(150, 70, 50) : Color.rgb(120, 120, 125)));
        path.reset(); path.moveTo(x - w * 0.6f, yb - h); path.lineTo(x, yb - h - 1.6f * k); path.lineTo(x + w * 0.6f, yb - h); path.close();
        c.drawPath(path, fill);
        fill.setColor(dl < 0.4f ? Color.rgb(250, 210, 120) : dc(Color.rgb(60, 50, 45)));
        c.drawRect(x - w * 0.15f, yb - h * 0.75f, x + w * 0.05f, yb - h * 0.35f, fill);
    }
    private void drawMast(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0), yt = sy(z, 7.2f);
        line.setColor(dc(Color.rgb(120, 125, 130))); line.setStrokeWidth(Math.max(1, 0.28f * k));
        c.drawLine(x, yb, x, yt, line);
        // cantilever arm over the track
        line.setStrokeWidth(Math.max(1, 0.10f * k));
        c.drawLine(x, sy(z, 6.6f), sx(z, 0.4f), sy(z, 6.2f), line);
        c.drawLine(x, sy(z, 5.6f), sx(z, 0.2f), sy(z, 5.6f), line);
    }
    private void drawTPole(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0), yt = sy(z, 7f);
        line.setColor(dc(Color.rgb(110, 95, 80))); line.setStrokeWidth(Math.max(1, 0.2f * k));
        c.drawLine(x, yb, x, yt, line);
        line.setStrokeWidth(Math.max(1, 0.08f * k));
        c.drawLine(x - 0.8f * k, sy(z, 6.6f), x + 0.8f * k, sy(z, 6.6f), line);
    }
    private void drawWires(Canvas c, Game g, double pos) {
        Route r = g.route;
        boolean ohe = Route.isElectrified(r.dataSection(r.sectionAt(pos)));
        line.setStrokeWidth(1.3f);
        if (ohe && !g.inTunnel()) {
            line.setColor(dc(Color.rgb(50, 50, 55)));
            for (int w = 0; w < 2; w++) {
                float Y = w == 0 ? 5.6f : 6.6f;
                path.reset();
                for (int k = 0; k < K; k += 2) { float z = zs[k]; float a = sx(z, 0.1f), b = sy(z, Y); if (k == 0) path.moveTo(a, b); else path.lineTo(a, b); }
                c.drawPath(path, line);
            }
        }
    }
    private void drawKm(Canvas c, float z, float lat, float km) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0);
        float w = 0.45f * k, h = 1.0f * k;
        fill.setColor(dc(Color.rgb(240, 240, 235)));
        c.drawRect(x - w / 2, yb - h, x + w / 2, yb, fill);
        fill.setColor(dc(Color.rgb(230, 190, 20)));
        c.drawRect(x - w / 2, yb - h, x + w / 2, yb - h * 0.8f, fill);
        if (w > 12) {
            text.setColor(Color.BLACK); text.setTextSize(Math.min(w * 0.6f, 40));
            c.drawText(String.valueOf((int) Math.round(km)), x, yb - h * 0.35f, text);
        }
    }
    private void drawSignal(Canvas c, Game g, float z, float lat, int aspect, int idx, float time) {
        float k = scl(z);
        Route.Signal s = g.route.signals.get(idx);
        float x = sx(z, lat), yb = sy(z, 0), yh = sy(z, 5.4f);
        line.setColor(dc(Color.rgb(140, 140, 140))); line.setStrokeWidth(Math.max(1.5f, 0.22f * k));
        c.drawLine(x, yb, x, yh, line);
        float hw = Math.max(5, 0.55f * k), hh = Math.max(14, 1.9f * k);
        fill.setColor(Color.rgb(20, 20, 20));
        rf.set(x - hw / 2, yh - hh, x + hw / 2, yh);
        c.drawRoundRect(rf, hw * 0.2f, hw * 0.2f, fill);
        // lamps top->bottom: yellow, green, red, yellow (IR 4-aspect)
        float lr = Math.max(1.6f, hw * 0.32f);
        int[] cols = {Color.rgb(255, 190, 0), Color.rgb(40, 255, 120), Color.rgb(255, 40, 30), Color.rgb(255, 190, 0)};
        boolean[] lit = new boolean[4];
        if (aspect == Game.GREEN) lit[1] = true; else if (aspect == Game.RED) lit[2] = true; else if (aspect == Game.YELLOW) lit[3] = true; else { lit[0] = true; lit[3] = true; }
        for (int i = 0; i < 4; i++) {
            float ly = yh - hh + hh * (i + 0.5f) / 4f;
            if (lit[i]) {
                if (lr > 2.5f) { glowAt(c, x, ly, lr * 4, cols[i], 160); }
                fill.setColor(cols[i]);
            } else fill.setColor(Color.rgb(45, 45, 45));
            c.drawCircle(x, ly, lr, fill);
        }
        // 'A' marker for automatic signals, number plate
        if (s.type == Route.SIG_AUTO && k > 6) {
            fill.setColor(dc(Color.WHITE)); float pr = 0.32f * k; c.drawCircle(x, yh + pr * 1.4f, pr, fill);
            text.setColor(Color.BLACK); text.setTextSize(pr * 1.4f); c.drawText("A", x, yh + pr * 1.9f, text);
        }
        if (k > 10) {
            fill.setColor(dc(Color.rgb(240, 240, 240)));
            float py = yh + 0.9f * k + (s.type == Route.SIG_AUTO ? 0.4f * k : 0);
            rf.set(x - 0.5f * k, py, x + 0.5f * k, py + 0.45f * k); c.drawRect(rf, fill);
            text.setColor(Color.BLACK); text.setTextSize(0.35f * k);
            String lab = s.type == Route.SIG_HOME ? "होम" : s.type == Route.SIG_STARTER ? "S" : String.valueOf(s.number);
            c.drawText(lab, x, py + 0.36f * k, text);
        }
    }
    private void drawWhistleBoard(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0), yt = sy(z, 2.2f);
        line.setColor(dc(Color.rgb(60, 60, 60))); line.setStrokeWidth(Math.max(1, 0.1f * k)); c.drawLine(x, yb, x, yt, line);
        float w = 0.9f * k, h = 0.7f * k;
        fill.setColor(dc(Color.rgb(250, 215, 40))); c.drawRect(x - w / 2, yt - h, x + w / 2, yt, fill);
        if (w > 16) { text.setColor(Color.BLACK); text.setTextSize(h * 0.42f); c.drawText("सी/फा", x, yt - h * 0.52f, text); c.drawText("W/L", x, yt - h * 0.08f, text); }
    }
    private void drawLimitBoard(Canvas c, float z, float lat, int lim) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0), yt = sy(z, 2.4f);
        line.setColor(dc(Color.rgb(60, 60, 60))); line.setStrokeWidth(Math.max(1, 0.1f * k)); c.drawLine(x, yb, x, yt, line);
        float w = 0.9f * k;
        if (lim < 0) { // termination board
            fill.setColor(dc(Color.rgb(250, 215, 40))); c.drawRect(x - w / 2, yt - w, x + w / 2, yt, fill);
            if (w > 14) { text.setColor(Color.BLACK); text.setTextSize(w * 0.42f); c.drawText("T/P", x, yt - w * 0.33f, text); }
        } else {
            fill.setColor(dc(Color.rgb(250, 215, 40))); path.reset(); path.moveTo(x, yt - w * 1.1f); path.lineTo(x + w * 0.6f, yt - w * 0.5f); path.lineTo(x, yt + w * 0.1f); path.lineTo(x - w * 0.6f, yt - w * 0.5f); path.close(); c.drawPath(path, fill);
            if (w > 12) { text.setColor(Color.BLACK); text.setTextSize(w * 0.45f); c.drawText(String.valueOf(lim), x, yt - w * 0.33f, text); }
        }
    }
    private void drawNameBoard(Canvas c, Game g, float z, float lat, int ref) {
        float k = scl(z), x = sx(z, lat);
        float yb = sy(z, 0.84f), yt = sy(z, 3.6f);
        float w = 4.6f * k, h = 1.6f * k;
        if (x + w < L || x - w > L + W) return;
        line.setColor(dc(Color.rgb(60, 60, 60))); line.setStrokeWidth(Math.max(1, 0.12f * k));
        c.drawLine(x - w * 0.4f, yb, x - w * 0.4f, yt, line); c.drawLine(x + w * 0.4f, yb, x + w * 0.4f, yt, line);
        fill.setColor(dc(Color.rgb(250, 205, 20)));
        rf.set(x - w / 2, yt - h, x + w / 2, yt); c.drawRect(rf, fill);
        line.setColor(dc(Color.BLACK)); line.setStrokeWidth(Math.max(1, 0.05f * k)); c.drawRect(rf, line);
        if (w > 30) {
            String hi, en;
            if (ref < 0) { String[] nm = RouteData.PASS_NAMES[-1 - ref]; hi = nm[2]; en = nm[1].toUpperCase(); }
            else { hi = g.route.hindi(ref); en = g.route.english(ref).toUpperCase(); }
            text.setColor(Color.BLACK);
            float ts = h * 0.42f;
            text.setTextSize(ts);
            float tw = text.measureText(hi); if (tw > w * 0.92f) text.setTextSize(ts * w * 0.92f / tw);
            c.drawText(hi, x, yt - h * 0.55f, text);
            text.setTextSize(h * 0.30f);
            tw = text.measureText(en); if (tw > w * 0.92f) text.setTextSize(h * 0.30f * w * 0.92f / tw);
            c.drawText(en, x, yt - h * 0.13f, text);
        }
    }
    private void drawBuilding(Canvas c, Game g, float z, float lat, float sizeF, int ref) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0.84f);
        if (x < L - 600 || x > L + W + 600) return;
        float w = 26 * sizeF * k, h = 7 * sizeF * k;
        fill.setColor(dc(Color.rgb(215, 140, 95)));
        c.drawRect(x - w / 2, yb - h, x + w / 2, yb, fill);
        fill.setColor(dc(Color.rgb(240, 225, 200)));
        c.drawRect(x - w / 2, yb - h * 0.25f, x + w / 2, yb - h * 0.18f, fill);
        c.drawRect(x - w / 2, yb - h * 1.05f, x + w / 2, yb - h * 0.95f, fill);
        fill.setColor(dl < 0.4f ? Color.rgb(255, 220, 130) : dc(Color.rgb(70, 60, 60)));
        for (int i = 0; i < 6; i++) { float wx = x - w / 2 + w * (i + 0.3f) / 6f; c.drawRect(wx, yb - h * 0.8f, wx + w * 0.07f, yb - h * 0.4f, fill); }
        if (w > 120) {
            String hi = ref < 0 ? RouteData.PASS_NAMES[-1 - ref][2] : g.route.hindi(ref);
            fill.setColor(dc(Color.rgb(250, 205, 20)));
            rf.set(x - w * 0.3f, yb - h * 1.35f, x + w * 0.3f, yb - h * 1.05f); c.drawRect(rf, fill);
            text.setColor(Color.BLACK); text.setTextSize(h * 0.2f);
            c.drawText(hi, x, yb - h * 1.13f, text);
        }
    }
    private void drawLamp(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0.84f), yt = sy(z, 6f);
        line.setColor(dc(Color.rgb(90, 90, 90))); line.setStrokeWidth(Math.max(1, 0.12f * k)); c.drawLine(x, yb, x, yt, line);
        if (dl < 0.6f) {
            float r = Math.max(2, 0.3f * k);
            glowAt(c, x, yt, r * 8, Color.rgb(255, 240, 200), 120);
            fill.setColor(Color.rgb(255, 250, 220)); c.drawCircle(x, yt, r, fill);
        }
    }
    static final int[] CLOTH = {Color.rgb(200, 40, 60), Color.rgb(40, 90, 180), Color.rgb(240, 200, 40), Color.rgb(230, 230, 230), Color.rgb(30, 140, 90), Color.rgb(160, 60, 160), Color.rgb(240, 120, 30), Color.rgb(80, 80, 80)};
    private void drawPerson(Canvas c, float z, float lat, float v, float time, int i, boolean back) {
        float k = scl(z);
        float x = sx(z, lat), yb = sy(z, 0.84f);
        drawFigure(c, x, yb, k, v, time, i, false, 0);
    }
    /** stick/silhouette person: x,yb feet; k = px per metre. walk = 0..1 walking amount */
    void drawFigure(Canvas c, float x, float yb, float k, float v, float time, int i, boolean walking, int role) {
        if (x < L - 50 || x > L + W + 50) return;
        float hgt = (1.55f + 0.25f * v) * k;
        if (hgt < 3) { fill.setColor(dc(CLOTH[i & 7])); c.drawRect(x - 1, yb - Math.max(2, hgt), x + 1, yb, fill); return; }
        int cloth = role == 1 ? Color.rgb(245, 245, 245) : role == 2 ? Color.rgb(30, 30, 40) : CLOTH[(i * 5 + (int) (v * 7)) & 7];
        float sw = walking ? (float) Math.sin(time * 7 + i) * 0.25f * k : 0;
        line.setColor(dc(Color.rgb(50, 40, 35))); line.setStrokeWidth(Math.max(1, 0.12f * k));
        c.drawLine(x, yb - hgt * 0.45f, x - sw, yb, line);
        c.drawLine(x, yb - hgt * 0.45f, x + sw, yb, line);
        fill.setColor(dc(cloth));
        boolean sari = role == 0 && (i % 3 == 0);
        if (sari) { path.reset(); path.moveTo(x - 0.22f * k, yb - hgt * 0.82f); path.lineTo(x + 0.22f * k, yb - hgt * 0.82f); path.lineTo(x + 0.3f * k, yb - hgt * 0.05f); path.lineTo(x - 0.3f * k, yb - hgt * 0.05f); path.close(); c.drawPath(path, fill); }
        else c.drawRect(x - 0.2f * k, yb - hgt * 0.82f, x + 0.2f * k, yb - hgt * 0.42f, fill);
        fill.setColor(dc(Color.rgb(150, 105, 75)));
        c.drawCircle(x, yb - hgt * 0.9f, 0.12f * k, fill);
        if (role == 1) { fill.setColor(dc(Color.rgb(30, 30, 60))); c.drawRect(x - 0.13f * k, yb - hgt * 1.0f, x + 0.13f * k, yb - hgt * 0.95f, fill); }
        if (role == 0 && (i % 4 == 1)) { fill.setColor(dc(Color.rgb(110, 70, 40))); c.drawRect(x + 0.15f * k, yb - hgt * 0.5f, x + 0.45f * k, yb - hgt * 0.3f, fill); } // luggage
    }
    private void drawStationMaster(Canvas c, Game g, float z, float lat, float time) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0.84f);
        drawFigure(c, x, yb, k, 0.6f, time, 3, false, 1);
        drawFlag(c, g, x, yb, k, time, lat < 0 ? 1 : -1);
    }
    void drawFlag(Canvas c, Game g, float x, float yb, float k, float time, int dir) {
        boolean green = g.flagGreen;
        float hgt = 1.7f * k;
        float hx = x + dir * 0.25f * k, hyy = yb - hgt * 0.7f;
        float wave = green ? (float) Math.sin(time * 6) * 0.5f : 0;
        float tx = hx + dir * 0.35f * k, ty = hyy - (0.9f + wave * 0.4f) * k;
        line.setColor(Color.rgb(60, 40, 20)); line.setStrokeWidth(Math.max(1, 0.06f * k));
        c.drawLine(hx, hyy, tx, ty, line);
        if (dl < 0.35f) { // hand signal lamp at night
            int col = green ? Color.rgb(40, 255, 120) : Color.rgb(255, 40, 30);
            glowAt(c, tx, ty, 0.8f * k + 6, col, 200);
            fill.setColor(col); c.drawCircle(tx, ty, Math.max(2, 0.12f * k), fill);
        } else {
            fill.setColor(green ? Color.rgb(30, 170, 60) : Color.rgb(220, 30, 30));
            path.reset(); path.moveTo(tx, ty); path.lineTo(tx + dir * 0.6f * k, ty + (0.1f + wave * 0.2f) * k); path.lineTo(tx + dir * 0.55f * k, ty + 0.45f * k); path.lineTo(tx, ty + 0.4f * k); path.close();
            c.drawPath(path, fill);
        }
    }
    private void drawGate(Canvas c, float z, float side) {
        float k = scl(z);
        // road surface crossing
        if (side < 0) {
            float y0 = sy(z, 0.2f), y1 = sy(z + 8, 0.2f);
            fill.setColor(dc(Color.rgb(85, 85, 90)));
            c.drawRect(L, Math.min(y0, y1), L + W, Math.max(y0, y1), fill);
        }
        float x = sx(z - 1, side * 4.5f), yb = sy(z - 1, 0);
        line.setColor(dc(Color.rgb(40, 40, 40))); line.setStrokeWidth(Math.max(1, 0.25f * k)); c.drawLine(x, yb, x, sy(z - 1, 1.2f), line);
        // lowered boom (red & white)
        float bx2 = sx(z - 1, side * 12f), by = sy(z - 1, 1.1f);
        line.setStrokeWidth(Math.max(1.5f, 0.18f * k));
        for (int i = 0; i < 6; i++) { line.setColor(dc(i % 2 == 0 ? Color.rgb(220, 30, 30) : Color.WHITE)); float a = x + (bx2 - x) * i / 6f, b = x + (bx2 - x) * (i + 1) / 6f; c.drawLine(a, by, b, by, line); }
    }
    private void drawHut(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0);
        fill.setColor(dc(Color.rgb(230, 220, 200))); c.drawRect(x - 1.5f * k, yb - 2.6f * k, x + 1.5f * k, yb, fill);
        fill.setColor(dc(Color.rgb(160, 60, 40))); c.drawRect(x - 1.8f * k, yb - 3.0f * k, x + 1.8f * k, yb - 2.6f * k, fill);
    }
    private void drawTruss(Canvas c, float z, float lat, float fromStart) {
        float k = scl(z), x = sx(z, lat), x2 = sx(z + 9, lat);
        float yb = sy(z, 0.3f), yt = sy(z, 6.5f), yb2 = sy(z + 9, 0.3f), yt2 = sy(z + 9, 6.5f);
        line.setColor(dc(Color.rgb(95, 105, 110))); line.setStrokeWidth(Math.max(1, 0.25f * k));
        c.drawLine(x, yb, x, yt, line);
        c.drawLine(x, yt, x2, yt2, line);
        c.drawLine(x, yb, x2, yt2, line);
        c.drawLine(x, yb, x2, yb2, line);
        if (lat < 0) { // overhead bracing
            float xr = sx(z, -lat);
            line.setStrokeWidth(Math.max(1, 0.15f * k));
            c.drawLine(x, yt, xr, yt, line);
        }
    }
    private void drawStopBoard(Canvas c, float z, float lat) {
        float k = scl(z), x = sx(z, lat), yb = sy(z, 0), yt = sy(z, 2.0f);
        line.setColor(dc(Color.rgb(60, 60, 60))); line.setStrokeWidth(Math.max(1, 0.1f * k)); c.drawLine(x, yb, x, yt, line);
        float w = 0.8f * k;
        fill.setColor(dc(Color.WHITE)); c.drawRect(x - w / 2, yt - w, x + w / 2, yt, fill);
        fill.setColor(dc(Color.rgb(20, 20, 20))); c.drawRect(x - w / 2, yt - w * 1.25f, x + w / 2, yt - w, fill);
        if (w > 14) { text.setColor(Color.BLACK); text.setTextSize(w * 0.5f); c.drawText("24", x, yt - w * 0.3f, text); text.setColor(Color.WHITE); text.setTextSize(w * 0.2f); c.drawText("STOP", x, yt - w * 1.05f, text); }
    }
    private void drawPortal(Canvas c, float z, float exit) {
        float k = scl(z);
        float x = sx(z, 0), yb = sy(z, 0);
        if (exit > 0.5f) { // bright opening ahead while inside
            fill.setColor(mix(Color.rgb(40, 40, 50), Color.rgb(220, 230, 240), dl));
            rf.set(x - 3.2f * k, yb - 6.5f * k, x + 3.2f * k, yb); c.drawRoundRect(rf, 3.2f * k, 3.2f * k, fill);
            return;
        }
        fill.setColor(dc(Color.rgb(70, 95, 60)));
        c.drawRect(L, sy(z, 40), L + W, yb + 2, fill);
        fill.setColor(dc(Color.rgb(130, 125, 115)));
        rf.set(x - 4.4f * k, yb - 8f * k, x + 4.4f * k, yb); c.drawRoundRect(rf, 4f * k, 4f * k, fill);
        fill.setColor(Color.rgb(8, 8, 10));
        rf.set(x - 3.2f * k, yb - 6.5f * k, x + 3.2f * k, yb); c.drawRoundRect(rf, 3.2f * k, 3.2f * k, fill);
    }
    private void drawGhost(Canvas c, float z, float time) {
        float k = scl(z), x = sx(z, 0), yb = sy(z, 0.9f);
        float w = 3.2f * k, h = 3.4f * k;
        fill.setColor(dc(Color.rgb(110, 60, 40))); c.drawRect(x - w / 2, yb - h, x + w / 2, yb, fill);
        line.setColor(dc(Color.rgb(70, 40, 25))); line.setStrokeWidth(Math.max(1, 0.08f * k));
        for (int i = 1; i < 6; i++) c.drawLine(x - w / 2 + w * i / 6f, yb - h, x - w / 2 + w * i / 6f, yb, line);
        // last vehicle 'X' board + flashing tail lamp
        line.setColor(Color.WHITE); line.setStrokeWidth(Math.max(1, 0.12f * k));
        c.drawLine(x - 0.4f * k, yb - h * 0.6f, x + 0.4f * k, yb - h * 0.3f, line); c.drawLine(x + 0.4f * k, yb - h * 0.6f, x - 0.4f * k, yb - h * 0.3f, line);
        if (((int) (time * 2)) % 2 == 0) {
            float lx = x + w * 0.35f, ly = yb - h * 0.2f;
            glowAt(c, lx, ly, 0.6f * k + 8, Color.rgb(255, 30, 20), 220);
        }
    }

    private void drawNight(Canvas c, Game g, boolean tunnel) {
        float dark = tunnel ? 0.90f : (1 - dl) * 0.28f;
        if (dark > 0.02f) { fill.setColor(Color.argb((int) (255 * dark), 3, 5, 15)); c.drawRect(L, T, L + W, T + H, fill); }
        if (g.headlight) {
            // twin headlights: additive warm light on the track ahead
            float yN = sy(Z0, 0), yF = sy(260, 0);
            path.reset();
            path.moveTo(sx(Z0, -3.2f), yN);
            for (int k = 0; k < K && zs[k] < 260; k += 4) path.lineTo(sx(zs[k], -3.2f - zs[k] * 0.004f), sy(zs[k], 0));
            path.lineTo(sx(260, -4.2f), yF); path.lineTo(sx(260, 4.2f), yF);
            for (int k = K - 1; k >= 0; k -= 4) if (zs[k] < 260) path.lineTo(sx(zs[k], 3.2f + zs[k] * 0.004f), sy(zs[k], 0));
            path.lineTo(sx(Z0, 3.2f), yN); path.close();
            float str = tunnel ? 1f : Math.max(0, 1 - dl * 1.4f);
            if (str > 0.02f) {
                if (headShader == null || headKeyY != (int) yN || headKeyF != (int) yF) {
                    headKeyY = (int) yN; headKeyF = (int) yF;
                    headShader = new LinearGradient(0, yN, 0, yF, Color.rgb(190, 175, 130), Color.rgb(0, 0, 0), Shader.TileMode.CLAMP);
                }
                add.setShader(headShader); add.setAlpha((int) (255 * str));
                c.drawPath(path, add); add.setShader(null);
            }
        }
        // re-draw signal lamps over the darkness so they glow
        Route r = g.route; double pos = g.tp.pos;
        int si = r.signalAfter(pos - 2);
        for (int i = si; i < r.signals.size() && i < si + 3; i++) {
            Route.Signal s = r.signals.get(i); float z = (float) (s.pos - pos); if (z > 1500) break; if (z < Z0) continue;
            int a = g.aspect(i);
            int col = a == Game.GREEN ? Color.rgb(40, 255, 120) : a == Game.RED ? Color.rgb(255, 40, 30) : Color.rgb(255, 190, 0);
            float k = scl(z), x = sx(z, -2.7f), yh = sy(z, 5.4f), hh = Math.max(14, 1.9f * k);
            int[] slots = a == Game.GREEN ? new int[]{1} : a == Game.RED ? new int[]{2} : a == Game.YELLOW ? new int[]{3} : new int[]{0, 3};
            for (int sl : slots) {
                float ly = yh - hh + hh * (sl + 0.5f) / 4f; float rr = Math.max(3, 0.3f * k) * 3;
                glowAt(c, x, ly, rr * 2, col, 230);
            }
        }
        if (g.ghost) {
            float z = (float) (g.ghostPos - 600 - pos);
            if (z > Z0 && z < 1500 && ((int) (System.currentTimeMillis() / 500)) % 2 == 0) {
                float k = scl(z), lx = sx(z, 0) + 3.2f * k * 0.35f, ly = sy(z, 0.9f) - 3.4f * k * 0.2f;
                glowAt(c, lx, ly, 0.6f * k + 10, Color.rgb(255, 30, 20), 240);
            }
        }
    }

    // ------------------------------------------------------------ look-back view (from the cab side window along the platform)
    static final String[] RAKE = {"LPR", "GEN", "GEN", "GEN", "S6", "S5", "S4", "S3", "S2", "S1", "PC", "M1", "M2", "B1", "B2", "B3", "B4", "A1", "A2", "H1", "GEN", "LPR", "VP"};
    public void drawBack(Canvas c, Game g, float left, float top, float w, float h, float time) {
        L = left; T = top; W = w; H = h;
        float dlReal = (float) g.daylight();
        dl = Math.max(dlReal, 0.55f); // platform is lit at night
        int k = g.haltIdx; Route r = g.route;
        boolean platLeft = r.platformLeft[k];
        c.save(); c.clipRect(left, top, left + w, top + h);
        if (!platLeft) { c.scale(-1, 1, left + w / 2, 0); }
        float vpx = left + w * 0.62f, vpy = top + h * 0.42f, fb = w * 0.55f;
        float camY = 3.3f;
        // sky
        fill.setColor(mix(Color.rgb(10, 14, 35), Color.rgb(150, 195, 235), dlReal)); c.drawRect(left, top, left + w, vpy, fill);
        // station building far left & ground
        fill.setColor(dc(Color.rgb(120, 120, 110))); c.drawRect(left, vpy, left + w, top + h, fill);
        // platform floor: lateral X from 0.3 .. 12 (towards screen-left), height 0.84
        path.reset();
        float[] dd = {0.4f, 600f};
        path.moveTo(bx(vpx, fb, dd[0], 0.3f), by(vpy, fb, dd[0], 0.84f, camY));
        path.lineTo(bx(vpx, fb, dd[1], 0.3f), by(vpy, fb, dd[1], 0.84f, camY));
        path.lineTo(bx(vpx, fb, dd[1], 14f), by(vpy, fb, dd[1], 0.84f, camY));
        path.lineTo(bx(vpx, fb, dd[0], 14f), by(vpy, fb, dd[0], 0.84f, camY));
        path.close();
        fill.setColor(dc(Color.rgb(180, 170, 155))); c.drawPath(path, fill);
        // yellow line
        line.setColor(dc(Color.rgb(240, 200, 30))); line.setStrokeWidth(4);
        c.drawLine(bx(vpx, fb, 1.5f, 1.2f), by(vpy, fb, 1.5f, 0.84f, camY), bx(vpx, fb, 600, 1.2f), by(vpy, fb, 600, 0.84f, camY), line);
        // station building wall at X=16
        path.reset();
        path.moveTo(bx(vpx, fb, 30, 16), by(vpy, fb, 30, 0.84f, camY)); path.lineTo(bx(vpx, fb, 400, 16), by(vpy, fb, 400, 0.84f, camY));
        path.lineTo(bx(vpx, fb, 400, 16), by(vpy, fb, 400, 8f, camY)); path.lineTo(bx(vpx, fb, 30, 16), by(vpy, fb, 30, 8f, camY)); path.close();
        fill.setColor(dc(Color.rgb(215, 140, 95))); c.drawPath(path, fill);
        // roof shelter
        path.reset();
        path.moveTo(bx(vpx, fb, 25, 2.5f), by(vpy, fb, 25, 5f, camY)); path.lineTo(bx(vpx, fb, 450, 2.5f), by(vpy, fb, 450, 5f, camY));
        path.lineTo(bx(vpx, fb, 450, 15f), by(vpy, fb, 450, 6f, camY)); path.lineTo(bx(vpx, fb, 25, 15f), by(vpy, fb, 25, 6f, camY)); path.close();
        fill.setColor(dc(Color.rgb(140, 60, 45))); c.drawPath(path, fill);
        line.setColor(dc(Color.rgb(80, 80, 85)));
        for (float d = 30; d < 450; d += 15) { line.setStrokeWidth(Math.max(1, 0.25f * fb / d)); float xx = bx(vpx, fb, d, 7f); c.drawLine(xx, by(vpy, fb, d, 0.84f, camY), xx, by(vpy, fb, d, 5.4f, camY), line); }
        // train side (coach plane at X = -0.4 .. towards right), loco then 23 coaches
        float plane = -0.35f;
        for (int i = RAKE.length; i >= 0; i--) {
            float d0 = i == 0 ? 0.3f : 21.0f + (i - 1) * 23.5f, d1 = i == 0 ? 20.5f : d0 + 23.0f;
            int body = i == 0 ? Color.rgb(30, 70, 160) : RAKE[i - 1].startsWith("LPR") || RAKE[i - 1].equals("VP") ? Color.rgb(110, 60, 40) : Color.rgb(165, 40, 35);
            path.reset();
            path.moveTo(bx(vpx, fb, d0, plane), by(vpy, fb, d0, 1.2f, camY)); path.lineTo(bx(vpx, fb, d1, plane), by(vpy, fb, d1, 1.2f, camY));
            path.lineTo(bx(vpx, fb, d1, plane), by(vpy, fb, d1, 4.0f, camY)); path.lineTo(bx(vpx, fb, d0, plane), by(vpy, fb, d0, 4.0f, camY)); path.close();
            fill.setColor(dc(body)); c.drawPath(path, fill);
            // grey lower band + window strip
            path.reset();
            path.moveTo(bx(vpx, fb, d0, plane), by(vpy, fb, d0, 1.2f, camY)); path.lineTo(bx(vpx, fb, d1, plane), by(vpy, fb, d1, 1.2f, camY));
            path.lineTo(bx(vpx, fb, d1, plane), by(vpy, fb, d1, 2.0f, camY)); path.lineTo(bx(vpx, fb, d0, plane), by(vpy, fb, d0, 2.0f, camY)); path.close();
            fill.setColor(dc(i == 0 ? Color.rgb(240, 240, 240) : Color.rgb(170, 170, 175))); c.drawPath(path, fill);
            fill.setColor(dl < 0.4f && i > 0 ? Color.rgb(255, 230, 160) : dc(Color.rgb(40, 50, 60)));
            int nw = i == 0 ? 2 : 8;
            for (int wi = 0; wi < nw; wi++) {
                float a = d0 + (d1 - d0) * (wi + 0.25f) / nw, b = d0 + (d1 - d0) * (wi + 0.75f) / nw;
                path.reset();
                path.moveTo(bx(vpx, fb, a, plane), by(vpy, fb, a, 2.4f, camY)); path.lineTo(bx(vpx, fb, b, plane), by(vpy, fb, b, 2.4f, camY));
                path.lineTo(bx(vpx, fb, b, plane), by(vpy, fb, b, 3.3f, camY)); path.lineTo(bx(vpx, fb, a, plane), by(vpy, fb, a, 3.3f, camY)); path.close();
                c.drawPath(path, fill);
            }
            // gap
            line.setColor(Color.rgb(20, 20, 20)); line.setStrokeWidth(Math.max(1, 0.3f * fb / d1));
            c.drawLine(bx(vpx, fb, d1, plane), by(vpy, fb, d1, 1.2f, camY), bx(vpx, fb, d1, plane), by(vpy, fb, d1, 4.0f, camY), line);
            if (i > 0 && d0 < 120) {
                float kk = fb / (d0 + 4);
                text.setColor(Color.WHITE); text.setTextSize(Math.max(8, 0.5f * kk));
                float tx = bx(vpx, fb, d0 + 4, plane), ty = by(vpy, fb, d0 + 4, 3.75f, camY);
                if (!platLeft) { c.save(); c.scale(-1, 1, tx, 0); c.drawText(RAKE[i - 1], tx, ty, text); c.restore(); } else c.drawText(RAKE[i - 1], tx, ty, text);
            }
        }
        // people: alighting and boarding animation from progress p
        float pr = (float) g.boardingProgress();
        int shownA = Math.min(36, (g.alightN + 9) / 10 + (g.alightN > 0 ? 2 : 0)), shownB = Math.min(44, (g.boardN + 9) / 10 + (g.boardN > 0 ? 3 : 0));
        int total = shownA + shownB;
        // sort by depth: draw far first -> iterate by index of depth
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < total; i++) {
                boolean alight = i < shownA;
                double rr = Route.rnd(i * 131L + k * 7);
                int coach = 1 + (int) (rr * 21);
                float door = 1.0f + 20.0f + (coach - 1) * 23.5f + (Route.rnd(i * 3L + 1) < 0.5 ? 1.5f : 21.5f);
                boolean far = door > 120; if ((pass == 0) != far) continue;
                float st = (float) Route.rnd(i * 17L + 3) * 0.55f;
                float t = Math.max(0, Math.min(1, (pr - st) / 0.40f));
                float X, d; boolean walking = t > 0 && t < 1;
                if (alight) {
                    if (t <= 0) continue;
                    X = 0.5f + t * (4 + (float) rr * 7); d = door + t * (float) (Route.rnd(i * 5L) * 30 - 10);
                    if (t >= 1) { walking = false; }
                } else {
                    if (t >= 1) continue;
                    float sx0 = 3 + (float) Route.rnd(i * 23L) * 8, sd = door + (float) (Route.rnd(i * 29L) * 24 - 12);
                    X = sx0 + (0.4f - sx0) * t; d = sd + (door - sd) * t;
                }
                float kk = fb / d;
                drawFigure(c, bx(vpx, fb, d, X), by(vpy, fb, d, 0.84f, camY), kk, (float) rr, time, i, walking, 0);
            }
        }
        // guard at the rear with flag, station master near the cab
        float gd = 1.0f + 20f + RAKE.length * 23.5f - 3;
        float gk = fb / gd;
        drawFigure(c, bx(vpx, fb, gd, 1.2f), by(vpy, fb, gd, 0.84f, camY), gk, 0.5f, time, 2, false, 2);
        if (g.stage >= Game.ST_FLAG) drawFlag(c, g, bx(vpx, fb, gd, 1.2f), by(vpy, fb, gd, 0.84f, camY), Math.max(gk, 3), time, 1);
        float smd = 9f; float sk = fb / smd;
        drawFigure(c, bx(vpx, fb, smd, 3.0f), by(vpy, fb, smd, 0.84f, camY), sk, 0.6f, time, 3, false, 1);
        drawFlag(c, g, bx(vpx, fb, smd, 3.0f), by(vpy, fb, smd, 0.84f, camY), sk, time, 1);
        if (dlReal < 0.9f) { fill.setColor(Color.argb((int) (255 * (1 - dlReal) * 0.18f), 3, 5, 15)); c.drawRect(left, top, left + w, top + h, fill); }
        // cab window frame edge
        fill.setColor(Color.rgb(25, 30, 40)); c.drawRect(left + w * 0.93f, top, left + w, top + h, fill);
        c.restore();
    }
    /** cheap glow: three translucent discs (no allocations) */
    private void glowAt(Canvas c, float x, float y, float r, int col, int alpha) {
        glow.setShader(null);
        glow.setColor(Color.argb(alpha / 4, Color.red(col), Color.green(col), Color.blue(col))); c.drawCircle(x, y, r, glow);
        glow.setColor(Color.argb(alpha / 3, Color.red(col), Color.green(col), Color.blue(col))); c.drawCircle(x, y, r * 0.6f, glow);
        glow.setColor(Color.argb(alpha / 2, Color.red(col), Color.green(col), Color.blue(col))); c.drawCircle(x, y, r * 0.3f, glow);
    }
    /** driver leans out of the cab side window (camera X = 0.8), coach side plane at X = -0.35, platform X > 0 */
    private float bx(float vpx, float fb, float d, float X) { return vpx - (X - 0.8f) * fb / d; }
    private float by(float vpy, float fb, float d, float Y, float camY) { return vpy + (camY - Y) * fb / d; }
}
