package com.playrang.trainsim;

/** Simple automatic driver (used by unit tests and by the hidden demo mode for screenshots). */
public final class Autopilot {
    private Autopilot() {}
    public static void drive(Game g) {
        g.vcdAck();
        if (g.phase == Game.PH_HALT) {
            g.setBrake(0);
            if (g.stage == Game.ST_READY) { g.setHorn(true); g.setNotch(4); } else g.setNotch(0);
            return;
        }
        g.setHorn(false);
        double v = g.tp.v, kmh = v * 3.6;
        double target = g.distToNextStop();
        int i = g.nextSignalIndex();
        if (i < g.route.signals.size() && g.aspect(i) == Game.RED) target = Math.min(target, g.route.signals.get(i).pos - g.tp.pos - 30);
        int lim = g.currentLimit();
        double[] rr = g.route.nextRestriction(g.tp.pos, 2000, lim);
        double need = TrainPhysics.serviceStopDistance(v) * 0.9 + 20;
        if (target < need + 5 || target < 2) {
            g.setNotch(0); double b = Math.min(1, (v * v / (2 * Math.max(1, target))) / 0.5 + 0.1); g.setBrake(target < 2 ? 1 : b);
        } else if (rr != null && kmh > rr[1] - 3 && rr[0] < (v * v - Math.pow(rr[1] / 3.6, 2)) / (2 * 0.35) + 150) {
            g.setNotch(0); g.setBrake(0.6);
        } else if (kmh > lim - 4) { g.setNotch(0); g.setBrake(kmh > lim - 1 ? 0.3 : 0); }
        else if (target < 300 && kmh > 20) { g.setNotch(0); g.setBrake(0.3); }
        else { g.setBrake(0); g.setNotch(target < 300 ? 2 : 8); }
    }
}
