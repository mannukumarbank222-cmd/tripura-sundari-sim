package com.playrang.trainsim;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** Hindi voice via Android TextToSpeech (hi-IN). Falls back to on-screen text when Hindi TTS is missing. */
public final class Voice implements TextToSpeech.OnInitListener {
    private TextToSpeech tts;
    private volatile boolean ready, hindi;
    private volatile boolean speaking;
    private volatile int pending;
    public volatile boolean enabled = true;
    public volatile String status = "आवाज़ तैयार हो रही है…";
    private float volume = 1f;

    public Voice(Context c) {
        try { tts = new TextToSpeech(c.getApplicationContext(), this); } catch (Throwable t) { status = "TTS उपलब्ध नहीं"; }
    }
    @Override public void onInit(int st) {
        if (st != TextToSpeech.SUCCESS || tts == null) { status = "TTS उपलब्ध नहीं — स्क्रीन पर लिखा दिखेगा"; return; }
        int r = tts.setLanguage(new Locale("hi", "IN"));
        hindi = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
        if (!hindi) status = "हिंदी आवाज़ नहीं मिली — सेटिंग्स › Google TTS में हिंदी वॉइस डाउनलोड करें";
        else status = "";
        tts.setSpeechRate(0.95f);
        tts.setPitch(1.0f);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { speaking = true; }
            @Override public void onDone(String id) { if (--pending <= 0) { pending = 0; speaking = false; } }
            @Override public void onError(String id) { if (--pending <= 0) { pending = 0; speaking = false; } }
        });
        ready = true;
    }
    public boolean hasHindi() { return ready && hindi; }
    public boolean isReady() { return ready; }
    public boolean busy() { return speaking || pending > 0; }
    public void setVolume(float v) { volume = v; }

    /** prio 0: only if idle; 1: queue; 2: flush and speak now */
    public void say(String text, int prio) {
        if (!enabled || !ready || !hindi || tts == null) return;
        if (prio == 0 && busy()) return;
        if (prio == 1 && pending > 3) return; // do not pile up stale lines
        Bundle b = new Bundle();
        b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume);
        pending = prio == 2 ? 1 : pending + 1;
        speaking = true;
        try { tts.speak(text, prio == 2 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, b, "u" + System.nanoTime()); }
        catch (Throwable t) { pending = 0; speaking = false; }
    }
    public void stop() { try { if (tts != null) tts.stop(); } catch (Throwable ignored) { } pending = 0; speaking = false; }
    public void shutdown() { try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) { } tts = null; ready = false; }
}
