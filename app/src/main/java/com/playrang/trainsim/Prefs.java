package com.playrang.trainsim;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings and saved journey (SharedPreferences). */
public final class Prefs {
    private final SharedPreferences sp;
    public Prefs(Context c) { sp = c.getSharedPreferences("trainsim", Context.MODE_PRIVATE); }

    public static final int[] SCALES = {1, 10, 30};
    public static final String[] SCALE_NAMES = {"वास्तविक 1:1 (पूरी दूरी, असली समय)", "तेज़ 1:10", "बहुत तेज़ 1:30"};
    public static final String[] SIZE_NAMES = {"छोटा", "मध्यम", "बड़ा"};

    public int scale() { return sp.getInt("scale", 10); }
    public void setScale(int s) { sp.edit().putInt("scale", s).apply(); }
    public int startHalt() { return sp.getInt("start", 0); }
    public int endHalt() { return sp.getInt("end", RouteData.HALT_DATA.length - 1); }
    public void setStations(int a, int b) { sp.edit().putInt("start", a).putInt("end", b).apply(); }
    public boolean voice() { return sp.getBoolean("voice", true); }
    public void setVoice(boolean v) { sp.edit().putBoolean("voice", v).apply(); }
    public boolean sound() { return sp.getBoolean("sound", true); }
    public void setSound(boolean v) { sp.edit().putBoolean("sound", v).apply(); }
    public int volume() { return sp.getInt("vol", 80); }
    public void setVolume(int v) { sp.edit().putInt("vol", v).apply(); }
    public int controlSize() { return sp.getInt("csize", 1); }
    public void setControlSize(int v) { sp.edit().putInt("csize", v).apply(); }
    public boolean vibrate() { return sp.getBoolean("vib", true); }
    public void setVibrate(boolean v) { sp.edit().putBoolean("vib", v).apply(); }

    // ---- saved journey (at a halt) ----
    public boolean hasSave() { return sp.getBoolean("save_on", false); }
    public void clearSave() { sp.edit().putBoolean("save_on", false).apply(); }
    public void save(int first, int last, int scale, int dataHalt, double delay, Score s, int onboard) {
        sp.edit().putBoolean("save_on", true).putInt("save_first", first).putInt("save_last", last)
                .putInt("save_scale", scale).putInt("save_halt", dataHalt).putFloat("save_delay", (float) delay)
                .putString("save_score", s.serialize()).putInt("save_onboard", onboard).apply();
    }
    public int saveFirst() { return sp.getInt("save_first", 0); }
    public int saveLast() { return sp.getInt("save_last", RouteData.HALT_DATA.length - 1); }
    public int saveScale() { return sp.getInt("save_scale", 10); }
    public int saveHalt() { return sp.getInt("save_halt", 0); }
    public double saveDelay() { return sp.getFloat("save_delay", 0); }
    public Score saveScore() { return Score.parse(sp.getString("save_score", "")); }
    public int saveOnboard() { return sp.getInt("save_onboard", 0); }
    public int bestPercent() { return sp.getInt("best", 0); }
    public void setBest(int p) { if (p > bestPercent()) sp.edit().putInt("best", p).apply(); }
}
