package com.playrang.recharge.core;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Account, PIN, password and security answer. Only salted PBKDF2 hashes are stored,
 * in app-private SharedPreferences (backup disabled in the manifest).
 */
public final class Auth {
    public static final String[] QUESTIONS_EN = {
            "Your first school's name?", "Your mother's birth village?", "Your favourite teacher's name?" };
    public static final String[] QUESTIONS_HI = {
            "आपके पहले स्कूल का नाम?", "आपकी माँ का जन्म-गाँव?", "आपके पसंदीदा शिक्षक का नाम?" };

    public static final int OK = 0, WRONG = 1, LOCKED = 2;
    public static final class Check { public final int code; public final int triesLeft; public final long waitMs;
        Check(int c, int t, long w) { code = c; triesLeft = t; waitMs = w; } }

    private final SharedPreferences sp;
    public Auth(Context c) { sp = c.getSharedPreferences("auth", Context.MODE_PRIVATE); }

    public boolean registered() { return sp.getBoolean("registered", false); }
    public String name() { return sp.getString("name", ""); }
    public String mobile() { return sp.getString("mobile", ""); }
    public int question() { return sp.getInt("q", 0); }

    public void register(String name, String mobile, String password, String pin, int q, String answer) {
        SharedPreferences.Editor e = sp.edit();
        e.putString("name", name).putString("mobile", mobile).putInt("q", q);
        put(e, "pin", pin); put(e, "pw", password); put(e, "ans", Crypto.normAnswer(answer));
        e.putInt("fails", 0).putLong("lockUntil", 0).putBoolean("registered", true).commit();
    }
    public void setPin(String pin) { SharedPreferences.Editor e = sp.edit(); put(e, "pin", pin); e.commit(); }
    public void setPassword(String pw) { SharedPreferences.Editor e = sp.edit(); put(e, "pw", pw); e.commit(); }
    public void wipe() { sp.edit().clear().commit(); }

    public Check checkPin(String pin) { return check("pin", pin); }
    public Check checkPassword(String pw) { return check("pw", pw); }
    public Check checkAnswer(String ans) { return check("ans", Crypto.normAnswer(ans)); }
    /** A demo OTP is verified by the caller; wrong OTPs still count toward the lockout. */
    public Check recordOtp(boolean ok) {
        Lockout l = lockout(); long now = System.currentTimeMillis();
        long r = l.remaining(now); if (r > 0) { save(l); return new Check(LOCKED, 0, r); }
        if (ok) { l.success(); save(l); return new Check(OK, Lockout.MAX_TRIES, 0); }
        int left = l.fail(now); save(l);
        return left == 0 ? new Check(LOCKED, 0, Lockout.WAIT_MS) : new Check(WRONG, left, 0);
    }
    public long lockRemaining() { Lockout l = lockout(); long r = l.remaining(System.currentTimeMillis()); save(l); return r; }

    private Check check(String key, String secret) {
        Lockout l = lockout(); long now = System.currentTimeMillis();
        long r = l.remaining(now);
        if (r > 0) { save(l); return new Check(LOCKED, 0, r); }
        boolean ok = Crypto.matches(secret, Crypto.unhex(sp.getString(key + "_salt", null)),
                sp.getInt(key + "_it", Crypto.ITERATIONS), Crypto.unhex(sp.getString(key + "_hash", null)));
        if (ok) { l.success(); save(l); return new Check(OK, Lockout.MAX_TRIES, 0); }
        int left = l.fail(now); save(l);
        return left == 0 ? new Check(LOCKED, 0, Lockout.WAIT_MS) : new Check(WRONG, left, 0);
    }
    private Lockout lockout() { return new Lockout(sp.getInt("fails", 0), sp.getLong("lockUntil", 0)); }
    private void save(Lockout l) { sp.edit().putInt("fails", l.fails).putLong("lockUntil", l.lockUntil).commit(); }
    private static void put(SharedPreferences.Editor e, String key, String secret) {
        byte[] salt = Crypto.salt();
        e.putString(key + "_salt", Crypto.hex(salt)).putInt(key + "_it", Crypto.ITERATIONS)
                .putString(key + "_hash", Crypto.hex(Crypto.hash(secret, salt, Crypto.ITERATIONS)));
    }
}
