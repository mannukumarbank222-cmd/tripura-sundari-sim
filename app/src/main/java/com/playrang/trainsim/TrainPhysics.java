package com.playrang.trainsim;

/**
 * Longitudinal dynamics of WDG4G (EMD GT46MAC, 4500 hp) + 23 LHB coaches.
 * Pure Java for unit tests.
 */
public final class TrainPhysics {
    public static final double LOCO_T = 128, COACH_T = 52, COACHES = 23;
    public static final double MASS_KG = (LOCO_T + COACH_T * COACHES) * 1000.0; // ~1324 t loaded
    public static final double ROT = 1.06;            // rotating mass factor
    public static final double P_RAIL = 3.0e6;        // W at rail, notch 8
    public static final double TE_MAX = 540e3;        // N starting tractive effort
    public static final double SERVICE_DECEL = 0.62;  // m/s2 full service (LHB disc brakes)
    public static final double EMERG_DECEL = 0.95;    // m/s2 emergency
    public static final double LOCO_MAX_KMH = 100;    // WDG4G design max speed
    static final double[] NOTCH_POWER = {0, 0.06, 0.13, 0.22, 0.33, 0.46, 0.60, 0.78, 1.0};

    public double v;           // m/s, signed (reverse negative)
    public double pos;         // front of train, game metres
    public int notch;          // 0..8 (driver demand)
    public int reverser = 1;   // 1 forward, 0 neutral, -1 reverse
    public double brakeDemand; // 0..1 automatic (train) brake handle
    public boolean emergency;
    public double brakeCyl;    // 0..1 actual brake effort (lags demand)
    public double power;       // 0..1 actual engine power (lags notch, engine spool-up)
    public double accel;       // last m/s2
    public double tractionN, brakeN, resistN, gravityN;
    public boolean tractionCut; // true when brake applied / emergency: power cut-off like the real PCS

    public double speedKmh() { return Math.abs(v) * 3.6; }

    public double brakePipe() { // kg/cm2 shown on the gauge
        if (emergency) return 0;
        return 5.0 - 1.6 * brakeDemand;
    }
    public double brakeCylPressure() { return 3.8 * brakeCyl; }

    /** advance by dt seconds with given gradient (rise/run, + = uphill in direction of travel). */
    public void step(double dt, double grade) {
        double target = emergency ? 1.0 : brakeDemand;
        double tau = target > brakeCyl ? (emergency ? 1.2 : 2.6) : 5.5;
        brakeCyl += (target - brakeCyl) * Math.min(1, dt / tau);
        if (brakeCyl < 0.002) brakeCyl = 0;

        tractionCut = emergency || brakeDemand > 0.25;
        int effNotch = (reverser == 0 || tractionCut) ? 0 : notch;
        double pTarget = NOTCH_POWER[effNotch];
        double rate = pTarget > power ? 0.10 : 0.35; // load up slowly, unload quickly
        double dp = pTarget - power;
        power += Math.signum(dp) * Math.min(Math.abs(dp), rate * dt);

        double av = Math.abs(v);
        double te = 0;
        if (power > 0.0005) {
            te = Math.min(TE_MAX * Math.min(1.0, power * 2.2), P_RAIL * power / Math.max(av, 1.2));
        }
        double dir = reverser == 0 ? Math.signum(v) : reverser;
        tractionN = te;
        double kmh = av * 3.6;
        double tonnes = MASS_KG / 1000.0;
        resistN = av < 0.01 ? 0 : tonnes * (12 + 0.10 * kmh + 0.0028 * kmh * kmh);
        gravityN = MASS_KG * 9.81 * grade; // opposes forward motion when uphill
        double decel = emergency ? EMERG_DECEL : SERVICE_DECEL;
        brakeN = brakeCyl * decel * MASS_KG;

        double meff = MASS_KG * ROT;
        // forces along +x
        double f = te * dir - gravityN;
        double opp = resistN + brakeN; // always opposes motion
        double a;
        if (Math.abs(v) < 0.05) {
            // static: if driving force cannot overcome brake+static resistance, stay
            double fs = te * dir - gravityN;
            double hold = brakeN + tonnes * 15;
            if (Math.abs(fs) <= hold || (dir == 0 && te == 0 && brakeN > 0)) { v = 0; accel = 0; return; }
            if (te == 0) { // rolling away on a gradient with brakes off: allow only forward roll, else hold (driver keeps independent brake)
                if (fs < 0) { v = 0; accel = 0; return; }
            }
            a = (fs - Math.signum(fs) * hold * 0.5) / meff;
        } else {
            a = (f - Math.signum(v) * opp) / meff;
        }
        double nv = v + a * dt;
        if (v != 0 && Math.signum(nv) != Math.signum(v) && Math.abs(te) < 1) nv = 0; // brakes don't reverse the train
        if (reverser == -1 && nv < -10 / 3.6) nv = -10 / 3.6;
        accel = (nv - v) / dt;
        pos += (v + nv) * 0.5 * dt;
        v = nv;
    }

    /** Distance needed to stop from current speed with full service brake (for HUD/AI helpers). */
    public static double serviceStopDistance(double vms) {
        // include ~2.5 s brake build-up time
        return vms * 2.5 + vms * vms / (2 * SERVICE_DECEL * 0.92);
    }
}
