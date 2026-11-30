package com.playrang.trainsim;

/** Running score + report card (Hindi). Pure Java. */
public final class Score {
    public int stops, perfectStops;
    public double stopErrSum;
    public int stopPoints, punctPoints, signalPoints, speedPoints, comfortPoints, hornPoints;
    public int spads, penaltyBrakes, emergencyUses, vcdTrips, hornOk, hornMiss, departHornOk;
    public double overspeedSec, maxDelay, sumArrDelay; public int arrivals, onTimeArrivals;
    public double comfort = 100; // passenger comfort 0..100
    public double kmDriven;

    public void addStop(double errM) {
        stops++; double e = Math.abs(errM); stopErrSum += e;
        if (e <= 5) perfectStops++;
        stopPoints += (int) Math.max(-20, Math.round(100 - 2.5 * e));
    }
    public void addArrival(double delayMin) {
        arrivals++; sumArrDelay += Math.max(0, delayMin); if (delayMin > maxDelay) maxDelay = delayMin;
        if (delayMin <= 5) { onTimeArrivals++; punctPoints += 100; }
        else punctPoints += (int) Math.max(-50, 100 - 4 * (delayMin - 5));
    }
    public void spad() { spads++; signalPoints -= 500; }
    public void penaltyBrake() { penaltyBrakes++; speedPoints -= 100; }
    public void emergency() { emergencyUses++; comfortPoints -= 30; }
    public void vcd() { vcdTrips++; speedPoints -= 50; }
    public void overspeed(double dt) { overspeedSec += dt; }
    public void horn(boolean ok) { if (ok) { hornOk++; hornPoints += 5; } else { hornMiss++; hornPoints -= 5; } }
    public void departHorn() { departHornOk++; hornPoints += 10; }
    public void jerk(double amount) { comfort = Math.max(0, comfort - amount); }

    public int total() {
        int sp = speedPoints - (int) Math.round(overspeedSec * 2);
        int cp = comfortPoints + (int) Math.round((comfort - 60) * 3);
        return stopPoints + punctPoints + signalPoints + sp + cp + hornPoints + (spads == 0 ? 200 : 0);
    }
    /** 0..100 percentage for the grade */
    public int percent() {
        int max = Math.max(1, stops * 100 + arrivals * 100 + 200 + 120 + (hornOk + hornMiss) * 5 + departHornOk * 10);
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * total() / max)));
    }
    public String grade() {
        int p = percent();
        if (spads > 0) return p >= 60 ? "C" : "D";
        if (p >= 92) return "A+"; if (p >= 80) return "A"; if (p >= 65) return "B"; if (p >= 50) return "C"; return "D";
    }
    public String title() {
        switch (grade()) {
            case "A+": return "वरिष्ठ लोको पायलट (मेल/एक्सप्रेस)";
            case "A": return "लोको पायलट (मेल/एक्सप्रेस)";
            case "B": return "लोको पायलट (पैसेंजर)";
            case "C": return "सहायक लोको पायलट";
            default: return "प्रशिक्षु (फिर से ट्रेनिंग चाहिए)";
        }
    }

    /** lines of the Hindi report card */
    public String[] reportLines() {
        double avgErr = stops == 0 ? 0 : stopErrSum / stops;
        return new String[]{
            "स्टेशनों पर रुके: " + stops + "   (बढ़िया स्टॉप ≤5 मी: " + perfectStops + ")",
            "औसत स्टॉप दूरी: " + Math.round(avgErr) + " मीटर   अंक: " + stopPoints,
            "समय पालन: " + onTimeArrivals + "/" + arrivals + " समय पर,  अधिकतम देरी " + Math.round(maxDelay) + " मिनट   अंक: " + punctPoints,
            "सिग्नल: लाल सिग्नल पार (SPAD) " + spads + " बार" + (spads == 0 ? "  ✓ +200" : "  अंक: " + signalPoints),
            "गति सीमा से अधिक: " + Math.round(overspeedSec) + " सेकंड,  पेनल्टी ब्रेक " + penaltyBrakes + ",  सतर्कता चूक " + vcdTrips,
            "यात्री आराम: " + Math.round(comfort) + "%,  आपातकालीन ब्रेक " + emergencyUses + " बार",
            "हॉर्न: सीटी बोर्ड पर सही " + hornOk + ", चूके " + hornMiss + ",  रवानगी हॉर्न " + departHornOk,
            "चलाई दूरी (वास्तविक): " + Math.round(kmDriven) + " किमी",
        };
    }

    public String serialize() {
        double[] a = {stops, perfectStops, stopErrSum, stopPoints, punctPoints, signalPoints, speedPoints, comfortPoints, hornPoints,
                spads, penaltyBrakes, emergencyUses, vcdTrips, hornOk, hornMiss, departHornOk, overspeedSec, maxDelay, sumArrDelay,
                arrivals, onTimeArrivals, comfort, kmDriven};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) { if (i > 0) sb.append(','); sb.append(a[i]); }
        return sb.toString();
    }
    public static Score parse(String s) {
        Score r = new Score();
        if (s == null || s.isEmpty()) return r;
        try {
            String[] p = s.split(",");
            double[] a = new double[23];
            for (int i = 0; i < Math.min(p.length, a.length); i++) a[i] = Double.parseDouble(p[i]);
            int i = 0;
            r.stops = (int) a[i++]; r.perfectStops = (int) a[i++]; r.stopErrSum = a[i++]; r.stopPoints = (int) a[i++]; r.punctPoints = (int) a[i++];
            r.signalPoints = (int) a[i++]; r.speedPoints = (int) a[i++]; r.comfortPoints = (int) a[i++]; r.hornPoints = (int) a[i++];
            r.spads = (int) a[i++]; r.penaltyBrakes = (int) a[i++]; r.emergencyUses = (int) a[i++]; r.vcdTrips = (int) a[i++];
            r.hornOk = (int) a[i++]; r.hornMiss = (int) a[i++]; r.departHornOk = (int) a[i++]; r.overspeedSec = a[i++]; r.maxDelay = a[i++];
            r.sumArrDelay = a[i++]; r.arrivals = (int) a[i++]; r.onTimeArrivals = (int) a[i++]; r.comfort = a[i++]; r.kmDriven = a[i];
        } catch (Exception ignored) { }
        return r;
    }
}
