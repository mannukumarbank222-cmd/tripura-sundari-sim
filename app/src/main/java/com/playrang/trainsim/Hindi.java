package com.playrang.trainsim;

/** Hindi text helpers for announcements and HUD. Pure Java. */
public final class Hindi {
    private Hindi() {}
    static final String[] DIGIT = {"शून्य", "एक", "दो", "तीन", "चार", "पाँच", "छह", "सात", "आठ", "नौ"};

    /** "14619" -> "एक चार छह एक नौ" (railway announcement style) */
    public static String digits(String num) {
        StringBuilder sb = new StringBuilder();
        for (char c : num.toCharArray()) {
            if (c >= '0' && c <= '9') { if (sb.length() > 0) sb.append(' '); sb.append(DIGIT[c - '0']); }
        }
        return sb.toString();
    }
    /** absolute minutes -> "HH:MM" */
    public static String hhmm(double absMin) {
        long m = Math.round(Math.floor(absMin));
        long d = ((m % 1440) + 1440) % 1440;
        return String.format(java.util.Locale.US, "%02d:%02d", d / 60, d % 60);
    }
    /** day number (1-based) of absolute minutes */
    public static int day(double absMin) { return (int) Math.floor(absMin / 1440.0) + 1; }
    /** spoken time "सत्रह बजकर अड़तीस मिनट" style is long; TTS reads "17:38" fine as "सत्रह अड़तीस" in hi-IN. */
    public static String spokenTime(double absMin) {
        long m = Math.round(Math.floor(absMin));
        long d = ((m % 1440) + 1440) % 1440;
        long h = d / 60, mm = d % 60;
        return h + " बजकर " + mm + " मिनट";
    }
    public static String delayText(double delayMin) {
        long d = Math.round(delayMin);
        if (d <= 0 && d >= -1) return "समय पर";
        if (d < 0) return (-d) + " मिनट पहले";
        return d + " मिनट देरी";
    }
    public static String km(double km) {
        if (km < 1) return Math.round(km * 1000) + " मी";
        if (km < 10) return String.format(java.util.Locale.US, "%.1f किमी", km);
        return Math.round(km) + " किमी";
    }
    public static String dist(double m) {
        if (m < 1000) return Math.max(0, Math.round(m)) + " मी";
        return String.format(java.util.Locale.US, "%.1f किमी", m / 1000.0);
    }
    public static final String TRAIN_NAME = "त्रिपुरा सुंदरी एक्सप्रेस";
    public static final String FROM = "अगरतला", TO = "फ़िरोज़पुर कैंट";

    public static String arrivalAnnouncement(String stationSpoken, int pf, double delayMin, boolean terminating) {
        StringBuilder sb = new StringBuilder();
        sb.append("यात्रीगण कृपया ध्यान दें। गाड़ी संख्या ").append(digits(RouteData.TRAIN_NO))
          .append(", ").append(FROM).append(" से ").append(TO).append(" जाने वाली ").append(TRAIN_NAME)
          .append(", प्लेटफ़ॉर्म संख्या ").append(DIGIT[Math.max(0, Math.min(9, pf))]).append(" पर ")
          .append(terminating ? "आ रही है। यह गाड़ी यहीं समाप्त होगी।" : "आ रही है।");
        long d = Math.round(delayMin);
        if (d > 5) sb.append(" यह गाड़ी अपने निर्धारित समय से ").append(d).append(" मिनट देरी से चल रही है।");
        return sb.toString();
    }
    public static String departureAnnouncement(String stationSpoken, int pf, String nextSpoken) {
        return "यात्रीगण कृपया ध्यान दें। गाड़ी संख्या " + digits(RouteData.TRAIN_NO) + ", " + TRAIN_NAME
                + ", प्लेटफ़ॉर्म संख्या " + DIGIT[Math.max(0, Math.min(9, pf))] + " से छूटने के लिए तैयार है। इसका अगला ठहराव "
                + nextSpoken + " है। यात्री कृपया अपनी सीट पर बैठ जाएँ।";
    }
    public static String welcomeEnd(String stationSpoken) {
        return "यात्रीगण कृपया ध्यान दें। गाड़ी संख्या " + digits(RouteData.TRAIN_NO) + ", " + TRAIN_NAME + ", " + stationSpoken
                + " पहुँच चुकी है। भारतीय रेल आपकी सुखद एवं मंगलमय यात्रा की कामना करती है।";
    }
    public static String aspectName(int a) {
        switch (a) { case 0: return "लाल"; case 1: return "पीला"; case 2: return "दोहरा पीला"; default: return "हरा"; }
    }
}
