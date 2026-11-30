package com.playrang.trainsim;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/**
 * All sounds are synthesised in real time (no recorded/copyrighted assets):
 * EMD 2-stroke diesel throb + turbo whine, two-tone horn, rail-joint clicks,
 * rolling rumble, brake hiss, guard whistle, station chime, alarms.
 */
public final class SoundEngine implements Runnable {
    static final int SR = 22050;
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    public volatile boolean enabled = true;
    public volatile float master = 0.8f;

    // live inputs
    public volatile float power;      // 0..1 engine load
    public volatile int notch;
    public volatile float speed;      // m/s
    public volatile boolean horn;
    public volatile boolean tunnel;
    public volatile boolean idle = true; // engine running

    private volatile float hissTrig, whistleTrig, chimeTrig, alarmTrig, beepTrig, clunkTrig;

    // synth state
    private double phEngine, phCrank, phTurbo, phHornA, phHornB, phWhistle, phChime1, phChime2, phChime3, phAlarm;
    private double rpm = 270, turbo;
    private double hornEnv, hiss, whistleT = 99, chimeT = 99, alarmT = 99, beepT = 99, clunkT = 99;
    private double dist; private final double[] axle = {0, 2.0, 4.0, 13.4, 15.4, 17.4, 25.0, 27.6, 39.5, 42.1};
    private final long[] lastJoint = new long[10];
    private final double[] clickT = new double[10];
    private double brown, lp1, lp2, hp; private long rnd = 12345;

    public void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, 4096) * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM).build();
            track.play();
        } catch (Throwable t) { track = null; return; }
        for (int i = 0; i < lastJoint.length; i++) { lastJoint[i] = Long.MIN_VALUE; clickT[i] = 99; }
        running = true;
        thread = new Thread(this, "sound");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }
    public void stop() {
        running = false;
        try { if (thread != null) thread.join(500); } catch (InterruptedException ignored) { }
        try { if (track != null) { track.stop(); track.release(); } } catch (Throwable ignored) { }
        track = null;
    }
    public void trigger(int id) {
        switch (id) {
            case Game.SND_HISS: hissTrig = 1; break;
            case Game.SND_WHISTLE: whistleTrig = 1; break;
            case Game.SND_CHIME: chimeTrig = 1; break;
            case Game.SND_ALARM: alarmTrig = 1; break;
            case Game.SND_BEEP: beepTrig = 1; break;
            case Game.SND_CLUNK: clunkTrig = 1; break;
        }
    }

    private double noise() { rnd = rnd * 6364136223846793005L + 1442695040888963407L; return ((rnd >>> 33) / (double) (1L << 31)) - 1.0; }

    @Override public void run() {
        final int N = 512;
        short[] buf = new short[N];
        final double dt = 1.0 / SR, TWO_PI = Math.PI * 2;
        while (running) {
            if (hissTrig > 0) { hiss = Math.max(hiss, hissTrig); hissTrig = 0; }
            if (whistleTrig > 0) { whistleT = 0; whistleTrig = 0; }
            if (chimeTrig > 0) { chimeT = 0; chimeTrig = 0; }
            if (alarmTrig > 0) { alarmT = 0; alarmTrig = 0; }
            if (beepTrig > 0) { beepT = 0; beepTrig = 0; }
            if (clunkTrig > 0) { clunkT = 0; clunkTrig = 0; }
            double targetRpm = 270 + (904 - 270) * (notch / 8.0);
            double v = speed, pw = power;
            boolean hornOn = horn;
            float m = enabled ? master : 0f;
            double tunnelGain = tunnel ? 1.6 : 1.0;
            for (int i = 0; i < N; i++) {
                rpm += (targetRpm - rpm) * dt * 0.6;           // governor
                turbo += ((pw > 0.3 ? pw : 0) - turbo) * dt * 0.25; // turbo spools slowly
                double fFire = rpm / 60.0 * 16.0;               // 16 cylinders, 2-stroke
                phEngine += fFire * dt; if (phEngine > 1) phEngine -= 1;
                phCrank += rpm / 60.0 * dt; if (phCrank > 1) phCrank -= 1;
                double e = 0;
                double p = phEngine * TWO_PI;
                e += Math.sin(p) * 0.55 + Math.sin(2 * p) * 0.28 + Math.sin(3 * p) * 0.16 + Math.sin(5 * p) * 0.07;
                double pulse = Math.max(0, Math.sin(p)); pulse = pulse * pulse * pulse;
                e += pulse * noise() * 0.35;
                e *= 0.8 + 0.2 * Math.sin(phCrank * TWO_PI);
                double engGain = idle ? (0.16 + 0.30 * pw) : 0;
                double s = e * engGain;
                // turbo whine (EMD turbocharger)
                if (turbo > 0.01) { phTurbo += (1800 + 2600 * turbo) * dt; if (phTurbo > 1) phTurbo -= 1; s += Math.sin(phTurbo * TWO_PI) * 0.035 * turbo; }
                // rolling rumble
                double n = noise();
                brown = (brown + 0.02 * n) * 0.995;
                double roll = Math.min(1, v / 25.0);
                s += brown * 0.9 * roll * tunnelGain;
                // rail joints: every 13 m per axle
                dist += v * dt;
                double click = 0;
                for (int a = 0; a < axle.length; a++) {
                    long j = (long) Math.floor((dist - axle[a]) / 13.0);
                    if (j != lastJoint[a]) { if (lastJoint[a] != Long.MIN_VALUE && v > 0.5) clickT[a] = 0; lastJoint[a] = j; }
                    if (clickT[a] < 0.06) {
                        double env = Math.exp(-clickT[a] * 90);
                        double w = a < 6 ? 1.0 : 0.45;
                        click += env * w * (0.55 * noise() + 0.8 * Math.sin(clickT[a] * TWO_PI * 95));
                        clickT[a] += dt;
                    }
                }
                s += click * 0.32 * Math.min(1, 0.3 + v / 20.0) * tunnelGain;
                // horn: two-tone chord with harmonics
                double hTarget = hornOn ? 1 : 0;
                hornEnv += (hTarget - hornEnv) * dt * (hornOn ? 25 : 8);
                if (hornEnv > 0.001) {
                    phHornA += 311.1 * dt; if (phHornA > 1) phHornA -= 1;
                    phHornB += 370.0 * dt; if (phHornB > 1) phHornB -= 1;
                    double ha = saw(phHornA), hb = saw(phHornB);
                    s += (ha + hb) * 0.22 * hornEnv;
                }
                // brake hiss: high-passed noise
                if (hiss > 0.001) {
                    lp1 += (n - lp1) * 0.5; double hn = n - lp1;
                    s += hn * 0.35 * hiss; hiss *= (1 - dt * 0.9);
                }
                // guard whistle (pea whistle trill)
                if (whistleT < 1.4) {
                    phWhistle += (2850 + 60 * Math.sin(whistleT * TWO_PI * 6)) * dt; if (phWhistle > 1) phWhistle -= 1;
                    double env = Math.min(1, whistleT * 20) * Math.min(1, (1.4 - whistleT) * 6) * (0.65 + 0.35 * Math.sin(whistleT * TWO_PI * 28));
                    s += Math.sin(phWhistle * TWO_PI) * 0.28 * env;
                    whistleT += dt;
                }
                // station chime: three bell tones
                if (chimeT < 2.4) {
                    double c = 0;
                    c += bell(chimeT, 0.0, 784, 1);
                    c += bell(chimeT, 0.45, 988, 2);
                    c += bell(chimeT, 0.9, 1175, 3);
                    s += c * 0.22;
                    chimeT += dt;
                }
                if (alarmT < 1.6) {
                    double f = ((int) (alarmT * 5)) % 2 == 0 ? 1000 : 780;
                    phAlarm += f * dt; if (phAlarm > 1) phAlarm -= 1;
                    s += (phAlarm < 0.5 ? 0.15 : -0.15);
                    alarmT += dt;
                }
                if (beepT < 0.5) {
                    if ((beepT < 0.15) || (beepT > 0.3 && beepT < 0.45)) s += Math.sin(beepT * TWO_PI * 1500) * 0.18;
                    beepT += dt;
                }
                if (clunkT < 0.25) { s += Math.exp(-clunkT * 25) * Math.sin(clunkT * TWO_PI * 60) * 0.5; clunkT += dt; }
                s *= m;
                // soft clip
                s = s / (1 + Math.abs(s));
                buf[i] = (short) (s * 30000);
            }
            AudioTrack t = track;
            if (t == null) break;
            try { t.write(buf, 0, N); } catch (Throwable ex) { break; }
        }
    }
    private double ph1, ph2, ph3;
    private double bell(double t, double start, double f, int which) {
        double tt = t - start;
        if (tt < 0) return 0;
        double env = Math.exp(-tt * 3.2) * Math.min(1, tt * 200);
        double ph;
        if (which == 1) { ph1 += f / SR; ph = ph1; } else if (which == 2) { ph2 += f / SR; ph = ph2; } else { ph3 += f / SR; ph = ph3; }
        double x = ph * Math.PI * 2;
        return env * (Math.sin(x) + 0.35 * Math.sin(2.76 * x) + 0.15 * Math.sin(5.4 * x));
    }
    private static double saw(double ph) {
        // band-limited-ish: few harmonics
        double x = ph * Math.PI * 2;
        return Math.sin(x) + 0.5 * Math.sin(2 * x) + 0.33 * Math.sin(3 * x) + 0.25 * Math.sin(4 * x) + 0.2 * Math.sin(5 * x) * 0.8;
    }
    public static int streamType() { return AudioManager.STREAM_MUSIC; }
}
