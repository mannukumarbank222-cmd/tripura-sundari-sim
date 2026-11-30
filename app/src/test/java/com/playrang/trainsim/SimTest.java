package com.playrang.trainsim;

import org.junit.Test;
import static org.junit.Assert.*;

public class SimTest {
    @Test public void timetableIsComplete() {
        assertEquals(34, RouteData.HALT_DATA.length);
        assertEquals("AGTL", RouteData.HALT_NAMES[0][0]);
        assertEquals("FZR", RouteData.HALT_NAMES[33][0]);
        assertEquals(15 * 60, RouteData.HALT_DATA[0][2]);
        int prevKm = -1, prevT = -1;
        for (int[] h : RouteData.HALT_DATA) {
            assertTrue(h[0] > prevKm); prevKm = h[0];
            if (h[1] >= 0) { assertTrue(h[1] >= prevT); prevT = h[1]; }
            if (h[2] >= 0) { assertTrue(h[2] >= prevT); prevT = h[2]; }
        }
        // 55 h 55 min end to end, 2918 km
        assertEquals(55 * 60 + 55, RouteData.HALT_DATA[33][1] - RouteData.HALT_DATA[0][2]);
        assertEquals(2918, RouteData.HALT_DATA[33][0]);
        assertTrue(RouteData.PASS_NAMES.length > 100);
    }

    @Test public void routeScaling() {
        Route full = new Route(1, 0, 33);
        assertEquals(2918000, full.stopPos[33] - full.stopPos[0], 1);
        Route fast = new Route(30, 0, 33);
        for (double g : fast.secGameLen) assertTrue(g >= Route.MIN_SECTION);
        double prev = -1;
        for (Route.Signal s : fast.signals) { assertTrue(s.pos > prev); prev = s.pos; }
        assertEquals(1000.0, full.realKmAt(full.stopPos[0] + 1000) * 1000, 1e-6 + 1);
        Route part = new Route(10, 10, 21); // Guwahati -> New Delhi
        assertEquals("GHY", part.code(0)); assertEquals("NDLS", part.code(part.n - 1));
    }

    @Test public void physicsIsPlausible() {
        TrainPhysics p = new TrainPhysics();
        p.notch = 8; double t = 0;
        while (p.speedKmh() < 60 && t < 600) { p.step(0.05, 0); t += 0.05; }
        assertTrue("0-60 took " + t, t > 50 && t < 200);
        while (p.speedKmh() < 100 && t < 1500) { p.step(0.05, 0); t += 0.05; }
        assertTrue("reaches 100 km/h", p.speedKmh() >= 100);
        // full service brake from 100 km/h
        p.notch = 0; p.brakeDemand = 1; double start = p.pos;
        while (p.v > 0) p.step(0.05, 0);
        double d = p.pos - start;
        assertTrue("service stop " + d, d > 600 && d < 1100);
        TrainPhysics e = new TrainPhysics(); e.v = 100 / 3.6; e.emergency = true;
        while (e.v > 0) e.step(0.05, 0);
        assertTrue("emergency shorter " + e.pos, e.pos < d);
        // stays stopped with brakes on an up-gradient
        TrainPhysics g = new TrainPhysics(); g.brakeDemand = 0.5; for (int i = 0; i < 200; i++) g.step(0.05, 0.01);
        assertEquals(0, g.v, 1e-9);
    }

    static class Quiet implements Game.Listener { int spads; public void say(String t, int p) {} public void sound(int id) {} public void vibrate(int ms) {} }

    /** simple autopilot drives the first sections: proves the timetable is drivable and signals/halts work. */
    @Test public void autopilotDrivesAndStops() {
        Route r = new Route(10, 0, 5);
        Game g = new Game(r, 0, 0, null, 0);
        g.setListener(new Quiet());
        assertTrue(g.throttleLocked());
        assertEquals(Game.RED, g.aspect(r.signalAfter(g.tp.pos)));
        double t = 0; int arrivals = 0; int lastHalt = 0;
        while (t < 4 * 3600 && g.phase != Game.PH_END) {
            drive(g);
            g.update(0.05); t += 0.05;
            if (g.phase == Game.PH_HALT && g.haltIdx != lastHalt) { arrivals++; lastHalt = g.haltIdx; }
        }
        assertEquals(Game.PH_END, g.phase);
        assertEquals(5, arrivals);
        assertEquals(0, g.score.spads);
        assertTrue("avg stop err " + g.score.stopErrSum / g.score.stops, g.score.stopErrSum / g.score.stops < 30);
        assertTrue("delay " + g.score.maxDelay, g.score.maxDelay < 15);
    }

    static void drive(Game g) {
        g.vcdAck();
        if (g.phase == Game.PH_HALT) {
            g.setBrake(0);
            if (g.stage == Game.ST_READY) { g.setHorn(true); g.setNotch(4); } else g.setNotch(0);
            return;
        }
        g.setHorn(false);
        double v = g.tp.v, kmh = v * 3.6;
        double stopDist = g.distToNextStop();
        // nearest constraint: red signal or stop board
        double target = stopDist;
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
