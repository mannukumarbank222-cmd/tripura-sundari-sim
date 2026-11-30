package com.playrang.trainsim;

import java.util.List;

/**
 * Journey logic: halts with boarding/green flag, running, signals, SPAD, speed
 * supervision, vigilance (VCD), punctuality and scoring. Pure Java (no android.*).
 */
public final class Game {
    public interface Listener {
        /** prio 0 = only if idle, 1 = queue, 2 = urgent (flush) */
        void say(String text, int prio);
        void sound(int id);
        void vibrate(int ms);
    }
    public static final int SND_WHISTLE = 1, SND_CHIME = 2, SND_HISS = 3, SND_ALARM = 4, SND_BEEP = 5, SND_CLUNK = 6;
    public static final int RED = 0, YELLOW = 1, DYELLOW = 2, GREEN = 3;
    public static final int PH_HALT = 0, PH_RUN = 1, PH_END = 2;
    /** halt stages */
    public static final int ST_BOARD = 0, ST_SIGNAL = 1, ST_FLAG = 2, ST_READY = 3, ST_ALIGHT_END = 4;

    public final Route route;
    public final TrainPhysics tp = new TrainPhysics();
    public final Score score;
    private Listener L;

    public int phase = PH_HALT;
    public int haltIdx;            // game halt index (standing at / last departed)
    public int stage;
    public double haltT;
    public double haltPos;          // where the train stood when the halt began
    public double haltLen;          // game seconds of the current halt (scheduled halt + waiting if early)
    private double haltClock0, haltClockSpan; // rail clock at halt start and the real minutes the halt covers
    public boolean starterCleared;
    public double clockMin;        // absolute rail clock minutes from Day-1 00:00
    public double delayMin;        // lateness at last event
    private double depClock;
    public double sectionElapsed;
    public int onboard, alightN, boardN;
    public double lastStopErr; public boolean lastStopValid;
    public boolean horn, headlight = true;
    private boolean hornSinceFlag;
    public boolean flagGreen; // what the station master shows
    public double totalTime;

    // signals
    private int nextSig;           // first signal ahead of the front
    private int calledSig = -1, calledAspect = -1;
    public int permissiveSig = -1; // auto signal the driver may pass at danger after waiting
    private double autoWait;
    // ghost (preceding train)
    public boolean ghost; public double ghostPos, ghostV, ghostEnd;
    // supervision
    public double vcdT; public boolean vcdAlarm;
    public boolean penalty; private double penaltyHold;
    private double overT; private boolean overWarned;
    private double stillT;
    private double lastAccel; private double jerkCool;
    // marks
    private int markIdx; private int whistleState; private double whistleLC = -1; private boolean hornHeard;
    private int restrictCalled = -1;
    private boolean arrivalAnnounced, darkWarned, tunnelWarned;
    // HUD texts
    public String subtitle = ""; public double subtitleT;
    public String banner = ""; public double bannerT; public int bannerColor;
    public boolean ended;

    public Game(Route r, int startHalt, double delay, Score s, int onboardInit) {
        route = r; score = s == null ? new Score() : s;
        haltIdx = Math.max(0, Math.min(r.n - 2, startHalt));
        delayMin = delay;
        tp.pos = r.stopPos[haltIdx]; // exactly at the stop board
        onboard = onboardInit;
        enterHalt(true);
    }
    public void setListener(Listener l) { L = l; }

    // ------------------------------------------------------------------ helpers
    private void say(String t, int prio) { subtitle = t; subtitleT = 9; if (L != null) L.say(t, prio); }
    private void snd(int id) { if (L != null) L.sound(id); }
    private void showBanner(String t, double sec, int color) { banner = t; bannerT = sec; bannerColor = color; }
    public int nextStop() { return phase == PH_HALT ? haltIdx : haltIdx + 1; }
    public double distToNextStop() { return route.stopPos[Math.min(nextStop(), route.n - 1)] - tp.pos; }
    public boolean throttleLocked() { return phase != PH_RUN && !(phase == PH_HALT && stage == ST_READY); }
    public void driverAction() { vcdT = 0; if (vcdAlarm) { vcdAlarm = false; } }

    // ------------------------------------------------------------------ signals
    public List<Route.Signal> signals() { return route.signals; }
    private boolean blocked(int j) {
        List<Route.Signal> S = route.signals;
        if (j >= S.size()) return true;
        Route.Signal s = S.get(j);
        if (s.type == Route.SIG_STARTER) {
            if (s.halt >= route.n - 1) return true;
            int ns = nextStop();
            if (s.halt < ns) return false;
            if (phase == PH_HALT && s.halt == haltIdx) return !starterCleared;
            return true;
        }
        if (ghost) {
            double nextPos = j + 1 < S.size() ? S.get(j + 1).pos : Double.MAX_VALUE;
            double rear = ghostPos - 600;
            if (ghostPos > s.pos && rear < nextPos) return true;
        }
        return false;
    }
    public int aspect(int i) {
        int depth = 0, j = i;
        while (depth < 3 && !blocked(j)) { j++; depth++; }
        switch (depth) { case 0: return RED; case 1: return YELLOW; case 2: return DYELLOW; default: return GREEN; }
    }
    public int nextSignalIndex() { return nextSig; }

    // ------------------------------------------------------------------ halts
    private void enterHalt(boolean initial) {
        phase = PH_HALT; stage = ST_BOARD; haltT = 0; starterCleared = false; flagGreen = false; hornSinceFlag = false;
        arrivalAnnounced = false; permissiveSig = -1; ghost = false;
        int k = haltIdx;
        long seed = Route.hash(route.code(k)) + (long) (totalTime * 7);
        int size = route.size(k);
        boolean last = k == route.n - 1;
        if (initial) {
            clockMin = route.schedDep(k) + delayMin - route.haltRealMin[k];
            alightN = 0;
            int board = k == 0 ? 650 + (int) (Route.rnd(seed) * 260) : (int) ((60 + 150 * size) * (0.6 + 0.8 * Route.rnd(seed + 1)));
            if (onboard <= 0 && k > 0) onboard = 900 + (int) (Route.rnd(seed + 5) * 500);
            boardN = Math.min(board, 1750 - onboard);
        } else if (last) {
            alightN = onboard; boardN = 0;
        } else {
            int base = new int[]{0, 25, 70, 150}[size];
            alightN = Math.min(onboard, (int) (base * (0.6 + 0.8 * Route.rnd(seed + 2))));
            int b = (int) (base * (0.6 + 0.9 * Route.rnd(seed + 3)));
            boardN = Math.max(0, Math.min(b, 1750 - (onboard - alightN)));
        }
        haltLen = route.haltSec[k];
        haltPos = tp.pos;
        haltClock0 = clockMin; haltClockSpan = route.haltRealMin[k];
        if (!initial && !last) {
            double early = route.schedDep(k) - (clockMin + route.haltRealMin[k]);
            if (early > 0.5) { // trains never leave before time: wait for the scheduled departure
                double extra = Math.min(route.scale == 1 ? early * 60 : early * 60.0 / route.scale, 240);
                haltLen += extra; haltClockSpan += early;
                showBanner("गाड़ी " + Math.round(early) + " मिनट जल्दी है — निर्धारित समय तक रुकें", 6, 0);
            }
        }
        if (initial) {
            say(Hindi.departureAnnouncement(route.spoken(k), route.platform(k), route.spoken(k + 1)), 1);
        }
        nextSig = route.signalAfter(tp.pos);
    }
    public int haltRealMin(int k) { return route.haltRealMin[k]; }

    private void updateHalt(double dt) {
        int k = haltIdx;
        boolean last = k == route.n - 1;
        double H = haltLen;
        haltT += dt;
        clockMin = haltClock0 + Math.min(1.0, haltT / H) * haltClockSpan + Math.max(0, haltT - H) / 60.0 * (route.scale == 1 ? 1 : route.scale) ;
        if (last) {
            if (stage == ST_BOARD && haltT > 3) { stage = ST_ALIGHT_END; say(Hindi.welcomeEnd(route.spoken(k)), 1); }
            if (haltT > Math.max(14, Math.min(H, 24))) { phase = PH_END; ended = true; }
            return;
        }
        if (stage == ST_BOARD && haltT >= H - 12) {
            stage = ST_SIGNAL; starterCleared = true;
            snd(SND_CHIME);
            say("स्टार्टर सिग्नल " + Hindi.aspectName(aspect(route.signalAfter(tp.pos))) + " हो गया है। गार्ड साहब, हरी झंडी दीजिए।", 1);
        }
        if (stage == ST_SIGNAL && haltT >= H - 6) {
            stage = ST_FLAG; flagGreen = true; snd(SND_WHISTLE);
            onboard = onboard - alightN + boardN;
            say("हरी झंडी दी जा रही है, गाड़ी आगे बढ़ाइए।", 1);
        }
        if (stage == ST_FLAG && haltT >= H - 3) {
            stage = ST_READY;
            showBanner("हरी झंडी ✓  हॉर्न देकर रवाना हों", 5, 1);
        }
        if (stage >= ST_FLAG && horn) hornSinceFlag = true;
        // the train starts moving -> running
        if (stage == ST_READY && tp.pos > haltPos + 1.0) depart();
    }
    private void depart() {
        int k = haltIdx;
        phase = PH_RUN; sectionElapsed = 0; depClock = clockMin;
        delayMin = clockMin - route.schedDep(k);
        if (hornSinceFlag) score.departHorn();
        else showBanner("रवानगी से पहले हॉर्न देना ज़रूरी है", 4, 2);
        double gl = route.secGameLen[k];
        String next = route.spoken(k + 1);
        say("अगला स्टेशन " + next + ", दूरी " + Math.round(route.secRealLen[k] / 1000) + " किलोमीटर। निर्धारित आगमन "
                + Hindi.spokenTime(route.schedArr(k + 1)) + "। गाड़ी " + (delayMin > 2 ? Math.round(delayMin) + " मिनट देरी से" : "समय पर") + " चल रही है।", 1);
        // a preceding train sometimes occupies blocks ahead
        double r = Route.rnd(Route.hash(route.code(k)) * 31L + (long) (totalTime));
        if (gl > 9000 && r < 0.4) {
            ghost = true; ghostPos = tp.pos + 3000 + r * 3000; ghostV = 16 + r * 8;
            ghostEnd = Math.min(route.stopPos[k + 1] - Route.HOME_OFF - 1800, ghostPos + 4000 + r * 6000); // it turns into a loop line ahead
            if (ghostPos > ghostEnd) ghost = false;
        }
        restrictCalled = -1; arrivalAnnounced = false; darkWarned = false;
    }

    // ------------------------------------------------------------------ main update
    public void update(double dt) {
        if (phase == PH_END) return;
        if (dt > 0.1) dt = 0.1;
        totalTime += dt;
        if (subtitleT > 0) subtitleT -= dt;
        if (bannerT > 0) bannerT -= dt;
        if (throttleLocked()) tp.notch = 0;

        double prevPos = tp.pos;
        double grade = route.grade(tp.pos - Route.TRAIN_LEN * 0.5);
        double prevV = tp.v;
        tp.step(dt, grade);
        double moved = tp.pos - prevPos;
        score.kmDriven += Math.abs(moved) * route.compressionAt(tp.pos) / 1000.0;

        if (ghost) { ghostPos += ghostV * dt; if (ghostPos > ghostEnd) ghost = false; }

        if (phase == PH_HALT) updateHalt(dt);
        else updateRun(dt);

        checkSignals(prevPos);
        supervise(dt, prevV);
        checkMarks();
    }

    private void updateRun(double dt) {
        int k = haltIdx;
        sectionElapsed += dt;
        clockMin = depClock + sectionElapsed * (route.secRealRunMin[k] * 60.0 / route.secRunSec[k]) / 60.0;
        int ns = k + 1;
        double sp = route.stopPos[ns];
        double err = tp.pos - sp;
        if (!arrivalAnnounced && err > -2600) {
            arrivalAnnounced = true;
            snd(SND_CHIME);
            say(Hindi.arrivalAnnouncement(route.spoken(ns), route.platform(ns), liveDelay(), ns == route.n - 1), 1);
        }
        if (Math.abs(tp.v) < 0.03) stillT += dt; else stillT = 0;
        if (stillT > 1.2 && err > -Route.PLATFORM_LEN && err < 1500) {
            if (err < -40) {
                if (bannerT <= 0) showBanner("स्टॉप बोर्ड अभी " + Math.round(-err) + " मी आगे है — धीरे आगे बढ़ें", 3, 2);
            } else {
                arrive(ns, err);
            }
        }
    }
    private void arrive(int ns, double err) {
        haltIdx = ns;
        delayMin = clockMin - route.schedArr(ns);
        score.addArrival(delayMin);
        score.addStop(err);
        lastStopErr = err; lastStopValid = true;
        double e = Math.abs(err);
        String q = e <= 5 ? "बढ़िया स्टॉप!" : e <= 15 ? "अच्छा स्टॉप" : e <= 40 ? "ठीक स्टॉप" : err > 0 ? "प्लेटफ़ॉर्म से आगे निकल गए!" : "स्टॉप ठीक नहीं";
        String side = err > 0.5 ? " आगे" : err < -0.5 ? " पीछे" : "";
        showBanner(q + " " + Math.round(e) + " मीटर" + side, 6, e <= 15 ? 1 : 2);
        say(q + " " + Math.round(e) + " मीटर। " + route.spoken(ns) + " — " + Hindi.delayText(delayMin) + "।", 1);
        snd(SND_HISS);
        tp.notch = 0;
        enterHalt(false);
    }
    /** live lateness estimate in real minutes */
    public double liveDelay() {
        int k = haltIdx;
        if (phase == PH_HALT) {
            double dep = route.schedDep(k) >= 0 ? route.schedDep(k) : route.schedArr(k) + route.haltRealMin[k];
            return Math.max(clockMin - dep, (haltClock0 + haltClockSpan) - dep);
        }
        if (phase != PH_RUN) return delayMin;
        double frac = Math.max(0, Math.min(1, (tp.pos - route.stopPos[k]) / route.secGameLen[k]));
        double sched = route.schedDep(k) + frac * route.secRealRunMin[k];
        return clockMin - sched;
    }

    // ------------------------------------------------------------------ driver controls
    public void setNotch(int n) { if (throttleLocked() && n > 0) { if (bannerT <= 0) showBanner("हरी झंडी का इंतज़ार करें — थ्रॉटल लॉक है", 3, 2); n = 0; }
        n = Math.max(0, Math.min(8, n)); if (n != tp.notch) driverAction(); tp.notch = n;
        if (n > 0 && tp.brakeDemand > 0.25 && bannerT <= 0) showBanner("ब्रेक लगे हैं — पहले ब्रेक छोड़ें", 2, 2); }
    public void setBrake(double b) { b = Math.max(0, Math.min(1, b)); if (Math.abs(b - tp.brakeDemand) > 0.02) { driverAction(); if (b > tp.brakeDemand + 0.1) snd(SND_HISS); } tp.brakeDemand = b; }
    public void pressEmergency() {
        driverAction();
        if (!tp.emergency) { tp.emergency = true; if (tp.speedKmh() > 3) score.emergency(); snd(SND_HISS); showBanner("आपातकालीन ब्रेक!", 3, 2); }
        else if (tp.speedKmh() < 0.5 && !penalty) { tp.emergency = false; showBanner("आपातकालीन ब्रेक छोड़ा गया", 2, 1); }
    }
    public void setHorn(boolean on) { if (on) driverAction(); horn = on; }
    public void toggleHeadlight() { driverAction(); headlight = !headlight; }
    public boolean cycleReverser() {
        driverAction();
        if (tp.speedKmh() > 0.5 || tp.notch > 0) { showBanner("रिवर्सर बदलने के लिए गाड़ी रोकें और थ्रॉटल 0 करें", 3, 2); return false; }
        tp.reverser = tp.reverser == 1 ? 0 : tp.reverser == 0 ? -1 : 1;
        if (tp.reverser == -1) showBanner("रिवर्सर: पीछे (अधिकतम 10 किमी/घं)", 3, 2);
        return true;
    }
    public void vcdAck() { driverAction(); }

    private void checkSignals(double prevPos) {
        List<Route.Signal> S = route.signals;
        while (nextSig < S.size() && S.get(nextSig).pos <= tp.pos) {
            Route.Signal s = S.get(nextSig);
            if (s.pos > prevPos) {
                int a = aspect(nextSig);
                if (a == RED && tp.v > 0) {
                    if (permissiveSig == nextSig && tp.speedKmh() <= 16) {
                        // allowed past automatic signal after waiting
                    } else {
                        score.spad(); tp.emergency = true; penalty = true; penaltyHold = 0;
                        showBanner("SPAD! लाल सिग्नल पार किया — आपातकालीन ब्रेक", 6, 2);
                        say("खतरा! लाल सिग्नल पार किया गया। आपातकालीन ब्रेक लगा।", 2);
                        snd(SND_ALARM); if (L != null) L.vibrate(600);
                    }
                }
                if (permissiveSig >= 0 && permissiveSig < nextSig) permissiveSig = -1;
            }
            nextSig++;
        }
        // permissive rule for automatic signals: stop, wait, then proceed at <=15 km/h
        if (nextSig < S.size()) {
            Route.Signal s = S.get(nextSig);
            double d = s.pos - tp.pos;
            int a = aspect(nextSig);
            // call-outs (loco pilot calls the aspect)
            double sight = 1100;
            if (d < sight && (calledSig != nextSig || calledAspect != a)) {
                if (phase == PH_RUN || a != RED) {
                    calledSig = nextSig; calledAspect = a;
                    String name = s.type == Route.SIG_HOME ? "होम सिग्नल" : s.type == Route.SIG_STARTER ? "स्टार्टर सिग्नल" : "सिग्नल";
                    String t;
                    switch (a) {
                        case GREEN: t = name + " हरा।"; break;
                        case DYELLOW: t = "आगे " + name + " दोहरा पीला, सावधान।"; break;
                        case YELLOW: t = "आगे " + name + " पीला, गति कम करें।"; break;
                        default: t = "आगे " + name + " लाल! रुकने के लिए तैयार रहें।"; break;
                    }
                    if (phase == PH_RUN) say(t, a == RED ? 2 : a == GREEN ? 0 : 1);
                }
            }
        }
    }

    private void supervise(double dt, double prevV) {
        double kmh = tp.speedKmh();
        // automatic-signal permissive wait
        List<Route.Signal> S = route.signals;
        if (nextSig < S.size() && phase == PH_RUN) {
            Route.Signal s = S.get(nextSig);
            if (s.type == Route.SIG_AUTO && aspect(nextSig) == RED && s.pos - tp.pos < 250 && kmh < 0.5) {
                autoWait += dt;
                double need = route.scale == 1 ? 60 : 20;
                if (autoWait >= need && permissiveSig != nextSig) {
                    permissiveSig = nextSig;
                    say("स्वचालित सिग्नल पर रुककर प्रतीक्षा पूरी हुई। पंद्रह किलोमीटर प्रति घंटा से सावधानी से आगे बढ़ें।", 1);
                    showBanner("सावधानी: अधिकतम 15 किमी/घं, आगे की लाइन देखें", 6, 2);
                }
            } else if (kmh > 0.5) autoWait = 0;
        }
        // speed supervision
        int lim = currentLimit();
        if (phase == PH_RUN && kmh > lim + 2) {
            overT += dt; score.overspeed(dt);
            if (!overWarned) { overWarned = true; say("गति सीमा " + lim + " से अधिक! गति कम करें।", 2); snd(SND_BEEP); }
            if ((overT > 5 && kmh > lim + 6) || kmh > lim + 14) {
                if (!penalty) {
                    penalty = true; penaltyHold = 0; tp.emergency = true; score.penaltyBrake();
                    say("ओवरस्पीड! पेनल्टी ब्रेक लगा।", 2); snd(SND_ALARM);
                    showBanner("पेनल्टी ब्रेक — गति सीमा पार", 5, 2);
                }
            }
        } else { overT = Math.max(0, overT - dt); if (kmh < lim) overWarned = false; }
        // vigilance control device
        if (kmh > 1 && !penalty) {
            vcdT += dt;
            if (vcdT > 60 && !vcdAlarm) { vcdAlarm = true; snd(SND_BEEP); say("सतर्कता बटन दबाएँ।", 2); }
            if (vcdAlarm && vcdT > 60 + 8) {
                penalty = true; penaltyHold = 0; tp.emergency = true; score.vcd(); vcdAlarm = false;
                say("सतर्कता चूक! पेनल्टी ब्रेक लगा।", 2); snd(SND_ALARM);
                showBanner("सतर्कता (VCD) चूक — पेनल्टी ब्रेक", 5, 2);
            }
        } else if (kmh <= 1) { vcdT = 0; vcdAlarm = false; }
        // penalty brake release after standstill
        if (penalty && kmh < 0.1) {
            penaltyHold += dt;
            if (penaltyHold > 5) { penalty = false; tp.emergency = false; showBanner("ब्रेक रीसेट — आगे बढ़ सकते हैं", 3, 1); }
        }
        // passenger comfort (jerk / harsh braking)
        double a = tp.accel;
        jerkCool -= dt;
        if (!tp.emergency) {
            double j = Math.abs(a - lastAccel) / Math.max(dt, 0.016);
            if (Math.abs(a) > 0.75 && jerkCool <= 0) { score.jerk(1.0); jerkCool = 1; }
            if (j > 1.2 && kmh > 3 && jerkCool <= 0) { score.jerk(0.5); jerkCool = 1; }
        }
        lastAccel = a;
        // headlight at night / tunnel
        if (phase == PH_RUN && !headlight && isNight() && !darkWarned && kmh > 5) {
            darkWarned = true; say("रात है, हेडलाइट जलाइए।", 1);
        }
    }

    public int currentLimit() {
        int lim = Math.min(route.limitForTrain(tp.pos), (int) TrainPhysics.LOCO_MAX_KMH);
        if (permissiveSig >= 0) lim = Math.min(lim, 15);
        if (tp.reverser == -1) lim = Math.min(lim, 10);
        return lim;
    }

    private void checkMarks() {
        List<Route.Mark> M = route.marks;
        double front = tp.pos;
        // announce things just ahead
        while (markIdx < M.size() && M.get(markIdx).end < front - 50) markIdx++;
        for (int i = markIdx; i < M.size() && i < markIdx + 6; i++) {
            Route.Mark m = M.get(i);
            if (m.start - front > 1200) break;
            if (m.kind == Route.MK_LC) {
                double wb = m.start - (route.scale == 1 ? 600 : 400);
                if (whistleLC != m.start && front >= wb && front < m.start) { whistleLC = m.start; hornHeard = false; }
            }
        }
        if (whistleLC > 0) {
            if (horn) hornHeard = true;
            if (front >= whistleLC) {
                if (phase == PH_RUN && tp.speedKmh() > 5) {
                    score.horn(hornHeard);
                    if (!hornHeard) showBanner("सीटी बोर्ड (सी/फा) पर हॉर्न नहीं बजाया", 3, 2);
                }
                whistleLC = -1;
            }
        }
        if (phase != PH_RUN) return;
        // limits ahead
        int lim = currentLimit();
        double[] r = route.nextRestriction(front, 1300, Math.min(lim, (int) TrainPhysics.LOCO_MAX_KMH));
        if (r != null) {
            int key = (int) (front + r[0]);
            if (restrictCalled != key) { restrictCalled = key; say("आगे गति सीमा " + (int) r[1] + "।", 1); }
        }
        // passing station / bridge / tunnel callouts
        for (int i = markIdx; i < M.size() && i < markIdx + 4; i++) {
            Route.Mark m = M.get(i);
            if (m.start - front > 700) break;
            if (isDone(i)) continue;
            if (m.kind == Route.MK_PASS && front > m.start - 600 && front < m.start) {
                String[] nm = RouteData.PASS_NAMES[m.ref];
                say(nm[2] + " स्टेशन पार कर रहे हैं।", 0);
                showBanner(nm[2] + "  •  " + nm[1], 4, 0);
                markDone(i);
            } else if (m.kind == Route.MK_BRIDGE && front > m.start - 500 && front < m.start) {
                String[] nm = RouteData.BRIDGE_NAMES[m.ref];
                say(nm[1] + " का पुल।", 0); showBanner(nm[1], 4, 0); markDone(i);
            } else if (m.kind == Route.MK_TUNNEL && front > m.start - 400 && front < m.start) {
                if (!headlight) say("सुरंग आ रही है, हेडलाइट जलाइए।", 1);
                markDone(i);
            }
        }
    }
    private final java.util.HashSet<Integer> done = new java.util.HashSet<>();
    private void markDone(int i) { done.add(i); }
    public boolean isDone(int i) { return done.contains(i); }

    // ------------------------------------------------------------------ queries for HUD/render
    public double timeOfDayMin() { return ((clockMin % 1440) + 1440) % 1440; }
    public boolean isNight() { double t = timeOfDayMin(); return t < 5 * 60 + 30 || t > 18 * 60 + 15; }
    /** 0 = night, 1 = day, blended at dawn/dusk */
    public double daylight() {
        double t = timeOfDayMin() / 60.0;
        if (t < 4.8 || t > 19.0) return 0;
        if (t < 6.3) return (t - 4.8) / 1.5;
        if (t > 17.5) return (19.0 - t) / 1.5;
        return 1;
    }
    public boolean inTunnel() { return route.markAt(tp.pos - 2, Route.MK_TUNNEL) != null; }

    /** fraction 0..1 of boarding/alighting progress during a halt */
    public double boardingProgress() {
        if (phase != PH_HALT) return 1;
        return Math.max(0, Math.min(1, haltT / Math.max(1, haltLen - 13)));
    }
}
