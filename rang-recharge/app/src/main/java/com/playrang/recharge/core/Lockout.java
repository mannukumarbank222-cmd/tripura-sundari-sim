package com.playrang.recharge.core;

/** 5 wrong tries, then a 30 second wait. Pure logic; state is persisted by Auth. */
public final class Lockout {
    public static final int MAX_TRIES = 5;
    public static final long WAIT_MS = 30_000L;
    public int fails; public long lockUntil;

    public Lockout(int fails, long lockUntil) { this.fails = fails; this.lockUntil = lockUntil; }

    /** Milliseconds still to wait, 0 if unlocked. A clock moved backwards cannot extend or bypass the wait beyond 30 s. */
    public long remaining(long now) {
        if (lockUntil <= 0) return 0;
        long r = lockUntil - now;
        if (r > WAIT_MS) { lockUntil = now + WAIT_MS; r = WAIT_MS; }
        if (r <= 0) { lockUntil = 0; return 0; }
        return r;
    }
    /** Records a wrong try. Returns tries left before the lock (0 = now locked). */
    public int fail(long now) {
        fails++;
        if (fails >= MAX_TRIES) { fails = 0; lockUntil = now + WAIT_MS; return 0; }
        return MAX_TRIES - fails;
    }
    public void success() { fails = 0; lockUntil = 0; }
}
