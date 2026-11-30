package com.playrang.trainsim;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

public final class GameActivity extends Activity implements GameView.Host, Game.Listener {
    private Prefs prefs;
    private Game game;
    private GameView view;
    private SoundEngine sound;
    private Voice voice;
    private Vibrator vib;
    private boolean demo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        prefs = new Prefs(this);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        Intent it = getIntent();
        boolean resume = it.getBooleanExtra("resume", false);
        demo = it.getBooleanExtra("demo", false);
        Route route; int startK; double delay = 0; Score score = null; int onboard = 0;
        if (demo) {
            route = new Route(it.getIntExtra("dscale", 30), it.getIntExtra("dstart", 0), it.getIntExtra("dend", 33));
            startK = 0;
        } else if (resume && prefs.hasSave()) {
            route = new Route(prefs.saveScale(), prefs.saveFirst(), prefs.saveLast());
            startK = prefs.saveHalt() - route.first;
            delay = prefs.saveDelay(); score = prefs.saveScore(); onboard = prefs.saveOnboard();
        } else {
            route = new Route(prefs.scale(), prefs.startHalt(), prefs.endHalt());
            startK = 0;
        }
        game = new Game(route, startK, delay, score, onboard);
        voice = new Voice(this);
        voice.enabled = prefs.voice();
        voice.setVolume(Math.min(1f, prefs.volume() / 100f + 0.2f));
        sound = new SoundEngine();
        sound.enabled = prefs.sound();
        sound.master = prefs.volume() / 100f;
        game.setListener(this);
        view = new GameView(this, game, sound, voice, this, prefs.controlSize());
        view.autopilot = demo;
        setContentView(view);
        hideSystemUi();
    }

    private void hideSystemUi() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideSystemUi(); }

    @Override protected void onResume() {
        super.onResume();
        sound.start();
        view.start();
    }
    @Override protected void onPause() {
        super.onPause();
        if (!game.ended) view.paused = true;
        synchronized (game) { game.setHorn(false); }
        sound.stop();
        voice.stop();
        saveIfAtHalt();
    }
    @Override protected void onDestroy() { super.onDestroy(); voice.shutdown(); view.stop(); }
    @Override public void onBackPressed() { if (game.ended) { finish(); return; } view.paused = !view.paused; }

    private void saveIfAtHalt() {
        if (game.ended || demo) return;
        if (game.phase == Game.PH_HALT && game.haltIdx < game.route.n - 1) {
            prefs.save(game.route.first, game.route.last, game.route.scale, game.route.dataIndex(game.haltIdx), game.delayMin, game.score, game.onboard);
        }
    }

    // ---- GameView.Host
    @Override public void onHaltSaved(Game g) { runOnUiThread(this::saveIfAtHalt); }
    @Override public void onJourneyEnd(Game g) {
        if (demo) return;
        runOnUiThread(() -> { prefs.clearSave(); prefs.setBest(g.score.percent()); });
    }
    @Override public void onExit(boolean save) {
        runOnUiThread(() -> {
            if (save) saveIfAtHalt();
            else if (!game.ended && !demo) prefs.clearSave();
            finish();
        });
    }
    @Override public void openTtsSettings() {
        runOnUiThread(() -> {
            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Throwable t) {
                try { startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable ignored) { }
            }
        });
    }

    // ---- Game.Listener (called on the game thread)
    @Override public void say(String text, int prio) { if (voice != null) voice.say(text, prio); }
    @Override public void sound(int id) { if (sound != null) sound.trigger(id); }
    @Override public void vibrate(int ms) {
        if (!prefs.vibrate() || vib == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else vib.vibrate(ms);
        } catch (Throwable ignored) { }
    }
}
