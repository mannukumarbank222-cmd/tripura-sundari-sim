package com.playrang.trainsim;

import java.util.ArrayList;
import java.util.List;

/**
 * The game track for one journey (start halt .. end halt) in "game metres".
 * At scale 1 the track has the real length; at scale N the running sections are
 * compressed N times (but never below MIN_SECTION) while every halt, platform,
 * signal and passing station is still present.
 * Pure Java (no android.*) so it can be unit-tested.
 */
public final class Route {
    public static final double TRAIN_LEN = 563;      // WDG4G + 23 LHB coaches
    public static final double PLATFORM_LEN = 620;   // platform ends ~20 m beyond the stop board
    public static final double STARTER_OFF = 90;     // starter signal beyond the stop board
    public static final double HOME_OFF = 780;       // home signal before the stop board
    public static final double MIN_SECTION = 3600;   // shortest compressed section
    public static final double LEAD_IN = 1500;       // track behind the first platform
    public static final double COMPRESSED_ALLOWANCE_S = 30; // accel/brake allowance per compressed section

    /** Sectional maximum permissible speed (km/h) for section i (halt i -> i+1) of RouteData. */
    public static final int[] SECTION_MPS = {
        90, 90, 90, 90, 90, 50, 50, 100, 100, 100, 100, 100, 100, 100, 100, 100, 90,
        100, 100, 100, 100, 50, 100, 100, 100, 100, 100, 100, 100, 100, 90, 90, 90 };
    /** Hill (ghat) sections Badarpur - New Haflong - Lumding. */
    public static boolean isHillSection(int sec) { return sec == 5 || sec == 6; }
    /** Electrified (OHE) from Lumding onwards (visual only, the loco is diesel). */
    public static boolean isElectrified(int sec) { return sec >= 7; }

    public static final int SIG_AUTO = 0, SIG_HOME = 1, SIG_STARTER = 2;

    public static final class Signal {
        public final double pos; public final int type; public final int halt; // halt = game halt index for HOME/STARTER, else -1
        public final int number;
        Signal(double p, int t, int h, int num) { pos = p; type = t; halt = h; number = num; }
    }
    public static final class Zone {
        public final double start, end; public final int limit; public final int kind; // 0 yard,1 bridge,2 terminal
        Zone(double s, double e, int l, int k) { start = s; end = e; limit = l; kind = k; }
    }
    public static final class Mark { // passing station / bridge / tunnel / level crossing
        public final double start, end; public final int ref; public final int kind;
        Mark(double s, double e, int r, int k) { start = s; end = e; ref = r; kind = k; }
    }
    public static final int MK_PASS = 0, MK_BRIDGE = 1, MK_TUNNEL = 2, MK_LC = 3;

    public final int scale, first, last, n;
    public final double[] stopPos;          // game position of the stop board for each game halt
    public final double[] secGameLen;       // game length of section k (halt k -> k+1)
    public final double[] secRealLen;       // real metres
    public final double[] secRunSec;        // scheduled game seconds for section k
    public final double[] secRealRunMin;    // scheduled real minutes for section k
    public final double[] haltSec;          // scheduled game seconds of halt at game halt k
    public final int[] haltRealMin;
    public final boolean[] platformLeft;
    public final List<Signal> signals = new ArrayList<>();
    public final List<Zone> zones = new ArrayList<>();
    public final List<Mark> marks = new ArrayList<>();
    public final List<Mark> bridges = new ArrayList<>();
    public final double endPos;

    public Route(int scale, int first, int last) {
        if (scale < 1) scale = 1;
        int total = RouteData.HALT_DATA.length;
        if (first < 0) first = 0; if (last > total - 1) last = total - 1;
        if (last <= first) { first = 0; last = total - 1; }
        this.scale = scale; this.first = first; this.last = last; this.n = last - first + 1;
        stopPos = new double[n]; secGameLen = new double[n - 1]; secRealLen = new double[n - 1];
        secRunSec = new double[n - 1]; secRealRunMin = new double[n - 1];
        haltSec = new double[n]; haltRealMin = new int[n]; platformLeft = new boolean[n];
        stopPos[0] = LEAD_IN;
        for (int k = 0; k < n - 1; k++) {
            int a = first + k, b = a + 1;
            double real = (RouteData.HALT_DATA[b][0] - RouteData.HALT_DATA[a][0]) * 1000.0;
            double g = scale == 1 ? real : Math.max(real / scale, MIN_SECTION);
            secRealLen[k] = real; secGameLen[k] = g;
            stopPos[k + 1] = stopPos[k] + g;
            double runMin = RouteData.HALT_DATA[b][1] - RouteData.HALT_DATA[a][2];
            secRealRunMin[k] = runMin;
            double avg = real / (runMin * 60.0);
            secRunSec[k] = scale == 1 ? runMin * 60.0 : g / avg + COMPRESSED_ALLOWANCE_S + 1.5 * scale;
        }
        for (int k = 0; k < n; k++) {
            int h = first + k;
            int arr = RouteData.HALT_DATA[h][1], dep = RouteData.HALT_DATA[h][2];
            int hm = (arr >= 0 && dep >= 0) ? dep - arr : 5; // origin/destination: 5 min boarding / alighting
            if (k == 0 || k == n - 1) hm = 5;
            haltRealMin[k] = hm;
            haltSec[k] = Math.max(scale == 1 ? hm * 60.0 : hm * 60.0 / scale, 30.0);
            platformLeft[k] = (hash(RouteData.HALT_NAMES[h][0]) % 3) != 0;
        }
        endPos = stopPos[n - 1] + 900;
        buildSignals(); buildZones(); buildMarks();
    }

    public int dataIndex(int k) { return first + k; }
    public String code(int k) { return RouteData.HALT_NAMES[first + k][0]; }
    public String english(int k) { return RouteData.HALT_NAMES[first + k][1]; }
    public String hindi(int k) { return RouteData.HALT_NAMES[first + k][2]; }
    public String spoken(int k) { return RouteData.HALT_NAMES[first + k][3]; }
    public int platform(int k) { return RouteData.HALT_DATA[first + k][3]; }
    public int size(int k) { return RouteData.HALT_DATA[first + k][4]; }
    public int realKm(int k) { return RouteData.HALT_DATA[first + k][0]; }
    public int schedArr(int k) { return RouteData.HALT_DATA[first + k][1]; }
    public int schedDep(int k) { return RouteData.HALT_DATA[first + k][2]; }
    public int dataSection(int k) { return first + k; }

    /** game section (k) containing pos: the section after halt k. Clamped 0..n-2. */
    public int sectionAt(double pos) {
        int lo = 0, hi = n - 2;
        while (lo < hi) { int mid = (lo + hi + 1) >>> 1; if (stopPos[mid] <= pos) lo = mid; else hi = mid - 1; }
        return lo;
    }
    /** Real kilometre for a game position (for km posts & display). */
    public double realKmAt(double pos) {
        int k = sectionAt(pos);
        double f = (pos - stopPos[k]) / secGameLen[k];
        return realKm(k) + f * secRealLen[k] / 1000.0;
    }
    /** factor real metres per game metre in the section at pos. */
    public double compressionAt(double pos) { int k = sectionAt(pos); return secRealLen[k] / secGameLen[k]; }

    static int hash(String s) { int h = 7; for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i); return h & 0x7fffffff; }
    public static double rnd(long seed) { // deterministic 0..1
        long x = seed * 0x9E3779B97F4A7C15L; x ^= (x >>> 31); x *= 0xBF58476D1CE4E5B9L; x ^= (x >>> 29);
        return ((x >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
    }

    private void buildSignals() {
        int num = 1;
        for (int k = 0; k < n; k++) {
            if (k > 0) signals.add(new Signal(stopPos[k] - HOME_OFF, SIG_HOME, k, 0));
            if (k < n - 1) {
                signals.add(new Signal(stopPos[k] + STARTER_OFF, SIG_STARTER, k, 0));
                double a = stopPos[k] + STARTER_OFF + 1300, b = stopPos[k + 1] - HOME_OFF - 1100;
                if (b > a) {
                    int cnt = Math.max(1, (int) Math.round((b - a) / 1600.0));
                    for (int i = 0; i <= cnt; i++) {
                        double p = cnt == 0 ? a : a + (b - a) * i / cnt;
                        signals.add(new Signal(p, SIG_AUTO, -1, num++));
                    }
                } else {
                    signals.add(new Signal((stopPos[k] + stopPos[k + 1]) / 2, SIG_AUTO, -1, num++));
                }
            } else {
                signals.add(new Signal(stopPos[k] + STARTER_OFF, SIG_STARTER, k, 0));
            }
        }
    }

    private void buildZones() {
        for (int k = 0; k < n; k++) {
            if (k == n - 1) zones.add(new Zone(stopPos[k] - 1000, stopPos[k] + 200, 30, 2));
            else if (k > 0) zones.add(new Zone(stopPos[k] - HOME_OFF, stopPos[k] + STARTER_OFF, 50, 0));
        }
        for (int i = 0; i < RouteData.BRIDGE_POS.length; i++) {
            double[] b = RouteData.BRIDGE_POS[i];
            int sec = (int) b[0] - first;
            if (sec < 0 || sec >= n - 1) continue;
            double c = stopPos[sec] + b[1] * secGameLen[sec];
            double len = scale == 1 ? b[2] : Math.max(250, b[2] / Math.min(scale, 3));
            double s = c - len / 2, e = c + len / 2;
            s = Math.max(s, stopPos[sec] + 400); e = Math.min(e, stopPos[sec + 1] - 1000);
            if (e - s < 120) continue;
            Mark bm = new Mark(s, e, i, MK_BRIDGE);
            marks.add(bm); bridges.add(bm);
            if (b[2] >= 1000) zones.add(new Zone(s, e, 75, 1));
        }
    }

    private void buildMarks() {
        for (int i = 0; i < RouteData.PASS_POS.length; i++) {
            int sec = (int) RouteData.PASS_POS[i][0] - first;
            if (sec < 0 || sec >= n - 1) continue;
            double p = stopPos[sec] + RouteData.PASS_POS[i][1] * secGameLen[sec];
            // keep passing stations clear of the halts' yards
            p = Math.max(stopPos[sec] + 900, Math.min(stopPos[sec + 1] - 1300, p));
            boolean clash = false;
            double gap = scale == 1 ? 700 : 450;
            for (Mark m : marks) if (m.kind == MK_PASS && Math.abs(m.start + 300 - p) < gap) clash = true;
            for (Mark m : marks) if (m.kind == MK_BRIDGE && p > m.start - 400 && p < m.end + 400) clash = true;
            if (clash) continue;
            marks.add(new Mark(p - 300, p + 300, i, MK_PASS));
        }
        for (int k = 0; k < n - 1; k++) {
            int sec = first + k;
            double a = stopPos[k] + 1500, b = stopPos[k + 1] - 1500;
            if (isHillSection(sec)) { // tunnels of the Lumding-Badarpur hill section
                double ta = stopPos[k] + 900, tb = stopPos[k + 1] - 1300;
                long seed = sec * 1000L;
                if (scale == 1) {
                    double p = ta;
                    while (p < tb) {
                        p += 1500 + rnd(seed++) * 3500;
                        double len = 180 + rnd(seed++) * 520;
                        if (p + len > tb) break;
                        if (!busy(p - 200, p + len + 200)) marks.add(new Mark(p, p + len, -1, MK_TUNNEL));
                        p += len;
                    }
                } else { // compressed: keep several short tunnels in every hill section
                    int cnt = (int) Math.max(1, Math.min((tb - ta) / 450, secRealLen[k] / 9000));
                    double slot = (tb - ta) / cnt;
                    for (int t = 0; t < cnt; t++) {
                        double len = Math.min(slot * 0.55, 150 + rnd(seed++) * 250);
                        double p = ta + slot * t + (slot - len) * rnd(seed++);
                        if (!busy(p - 60, p + len + 60)) marks.add(new Mark(p, p + len, -1, MK_TUNNEL));
                    }
                }
            } else { // level crossings
                double p = a; long seed = sec * 7919L + 3;
                while (p < b) {
                    p += 2200 + rnd(seed++) * 4200;
                    if (p > b) break;
                    if (!busy(p - 700, p + 100)) marks.add(new Mark(p, p + 8, -1, MK_LC));
                }
            }
        }
        java.util.Collections.sort(marks, (x, y) -> Double.compare(x.start, y.start));
    }

    private boolean busy(double s, double e) {
        for (Mark m : marks) if (m.end > s && m.start < e) return true;
        for (int k = 0; k < n; k++) if (e > stopPos[k] - HOME_OFF - 300 && s < stopPos[k] + 400) return true;
        return false;
    }

    /** Sectional limit (km/h) at a position, ignoring zones. */
    public int sectionalLimit(double pos) {
        int sec = first + sectionAt(pos);
        return SECTION_MPS[Math.min(sec, SECTION_MPS.length - 1)];
    }
    /** Permanent speed limit at a single point. */
    public int limitAt(double pos) {
        int lim = sectionalLimit(pos);
        for (Zone z : zones) if (pos >= z.start && pos <= z.end && z.limit < lim) lim = z.limit;
        return lim;
    }
    /** Limit that applies to the whole train occupying [front-TRAIN_LEN, front] (train must clear a restriction). */
    public int limitForTrain(double front) {
        double rear = front - TRAIN_LEN;
        int lim = Math.min(sectionalLimit(front), sectionalLimit(Math.max(rear, 0)));
        for (Zone z : zones) if (z.end >= rear && z.start <= front && z.limit < lim) lim = z.limit;
        return lim;
    }
    /** Next restriction ahead within range: returns {distance, limit} or null. */
    public double[] nextRestriction(double front, double range, int currentLimit) {
        double best = Double.MAX_VALUE; int lim = 0;
        for (Zone z : zones) {
            if (z.start > front && z.start - front < range && z.limit < currentLimit && z.start - front < best) { best = z.start - front; lim = z.limit; }
        }
        int k = sectionAt(front);
        if (k + 1 < n - 1 || true) {
            double nb = stopPos[Math.min(k + 1, n - 1)];
            if (nb > front && nb - front < range) {
                int nextSec = sectionalLimit(nb + 1);
                if (nextSec < currentLimit && nb - front < best) { best = nb - front; lim = nextSec; }
            }
        }
        return best == Double.MAX_VALUE ? null : new double[]{best, lim};
    }

    // ---------- geometry ----------
    private double amp(double pos, boolean hill, double plain) {
        double fade = 1;
        int k = sectionAt(pos);
        double d = Math.min(Math.abs(pos - stopPos[k]), Math.abs(stopPos[Math.min(k + 1, n - 1)] - pos));
        if (pos < stopPos[0]) d = 0;
        if (pos > stopPos[n - 1]) d = 0;
        fade = smooth((d - 900) / 1400.0);
        return (hill ? 1 : plain) * fade;
    }
    static double smooth(double x) { if (x <= 0) return 0; if (x >= 1) return 1; return x * x * (3 - 2 * x); }
    /** gradient (rise per metre, + = up) */
    public double grade(double pos) {
        boolean hill = isHillSection(first + sectionAt(pos));
        double A = hill ? 0.016 : 0.003;
        double f = amp(pos, hill, 1);
        return A * f * (0.7 * Math.sin(pos * 2 * Math.PI / 5200.0) + 0.3 * Math.sin(pos * 2 * Math.PI / 1700.0 + 1.3));
    }
    public double elevation(double pos) {
        boolean hill = isHillSection(first + sectionAt(pos));
        double A = hill ? 0.016 : 0.003;
        double f = amp(pos, hill, 1);
        return A * f * (-0.7 * 5200.0 / (2 * Math.PI) * Math.cos(pos * 2 * Math.PI / 5200.0)
                - 0.3 * 1700.0 / (2 * Math.PI) * Math.cos(pos * 2 * Math.PI / 1700.0 + 1.3));
    }
    /** curvature 1/R (+ = right) */
    public double curvature(double pos) {
        boolean hill = isHillSection(first + sectionAt(pos));
        double C = hill ? 1.0 / 380 : 1.0 / 2600;
        double f = amp(pos, hill, 1);
        double c = 0.65 * Math.sin(pos / 610.0 + 0.7) + 0.35 * Math.sin(pos / 1370.0);
        if (!hill) c = Math.max(-1, Math.min(1, c * 1.2));
        // straight on bridges
        for (int i = 0; i < bridges.size(); i++) { Mark m = bridges.get(i); if (pos > m.start - 300 && pos < m.end + 300) return 0; }
        return C * f * c;
    }

    // --------- lookups ----------
    /** index of the first signal with pos > p */
    public int signalAfter(double p) {
        int lo = 0, hi = signals.size();
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (signals.get(mid).pos > p) hi = mid; else lo = mid + 1; }
        return lo;
    }
    public Mark markAt(double pos, int kind) {
        int i = firstMarkEndingAfter(pos - 6000);
        for (; i < marks.size(); i++) { Mark m = marks.get(i); if (m.start > pos) break; if (m.kind == kind && pos >= m.start && pos <= m.end) return m; }
        return null;
    }
    /** index of first mark whose start >= p (marks sorted by start) */
    public int firstMarkEndingAfter(double p) {
        int lo = 0, hi = marks.size();
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (marks.get(mid).start < p) lo = mid + 1; else hi = mid; }
        return lo;
    }
    /** double line (second track on the right) — approximate: Lumding .. Rohtak */
    public boolean doubleLine(double pos) { int sec = first + sectionAt(pos); return sec >= 7 && sec <= 22; }
}
