package com.playrang.trainsim;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Hindi main menu. */
public final class MainActivity extends Activity {
    private Prefs prefs;
    private TextView info;
    private Button resumeBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        prefs = new Prefs(this);
        build();
        Intent in = getIntent();
        if (in != null && in.getBooleanExtra("demo", false)) { // hidden demo (autopilot) used by the emulator smoke test
            Intent i = new Intent(this, GameActivity.class);
            i.putExtras(in);
            startActivity(i);
        }
    }
    @Override protected void onResume() { super.onResume(); refresh(); }

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Color.rgb(12, 30, 70), Color.rgb(20, 60, 110), Color.rgb(150, 70, 20)});
        root.setBackground(bg);
        root.setPadding(dp(18), dp(12), dp(18), dp(12));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        left.addView(logo, new LinearLayout.LayoutParams(dp(84), dp(84)));
        TextView title = tv("त्रिपुरा सुंदरी एक्सप्रेस", 30, Color.rgb(255, 210, 60), true);
        left.addView(title);
        left.addView(tv("गाड़ी संख्या 14619 • लोको पायलट सिम्युलेटर", 17, Color.WHITE, true));
        left.addView(tv("अगरतला → फ़िरोज़पुर कैंट • 2918 किमी • 34 ठहराव • लगभग 56 घंटे", 14, Color.rgb(210, 220, 235), false));
        left.addView(tv("WDG4G डीज़ल इंजन + 23 LHB डिब्बे", 14, Color.rgb(210, 220, 235), false));
        info = tv("", 15, Color.rgb(140, 255, 170), true);
        info.setPadding(0, dp(10), 0, 0);
        left.addView(info);
        root.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.2f));

        ScrollView sv = new ScrollView(this);
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER);
        right.addView(btn("नई यात्रा", Color.rgb(230, 120, 20), v -> start(false)));
        resumeBtn = btn("यात्रा जारी रखें", Color.rgb(40, 140, 80), v -> start(true));
        right.addView(resumeBtn);
        right.addView(btn("स्टेशन चुनें", Color.rgb(40, 90, 170), v -> chooseStations()));
        right.addView(btn("सेटिंग्स", Color.rgb(70, 80, 100), v -> settings()));
        right.addView(btn("कैसे खेलें", Color.rgb(70, 80, 100), v -> help()));
        sv.addView(right);
        root.addView(sv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        setContentView(root);
    }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setShadowLayer(4, 0, 2, Color.argb(160, 0, 0, 0));
        return t;
    }
    private Button btn(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(20); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(14));
        b.setBackground(d);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private String haltLabel(int i) {
        int[] d = RouteData.HALT_DATA[i];
        String t = d[2] >= 0 ? Hindi.hhmm(d[2]) : Hindi.hhmm(d[1]);
        return (i + 1) + ". " + RouteData.HALT_NAMES[i][2] + " (" + RouteData.HALT_NAMES[i][0] + ")  " + d[0] + " किमी  " + t + "  दिन " + Hindi.day(d[2] >= 0 ? d[2] : d[1]);
    }
    private String scaleName(int s) { return s == 1 ? "1:1 वास्तविक" : "1:" + s; }

    private void refresh() {
        int a = prefs.startHalt(), z = prefs.endHalt();
        String s = "यात्रा: " + RouteData.HALT_NAMES[a][2] + " → " + RouteData.HALT_NAMES[z][2] + "  •  पैमाना " + scaleName(prefs.scale());
        if (prefs.bestPercent() > 0) s += "\nसबसे अच्छा स्कोर: " + prefs.bestPercent() + "%";
        info.setText(s);
        if (prefs.hasSave()) {
            resumeBtn.setEnabled(true); resumeBtn.setAlpha(1f);
            resumeBtn.setText("यात्रा जारी रखें — " + RouteData.HALT_NAMES[prefs.saveHalt()][2]);
        } else { resumeBtn.setEnabled(false); resumeBtn.setAlpha(0.45f); resumeBtn.setText("यात्रा जारी रखें"); }
    }

    private void start(boolean resume) {
        if (!resume && prefs.hasSave()) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("नई यात्रा?")
                    .setMessage("सहेजी हुई यात्रा मिट जाएगी। नई यात्रा शुरू करें?")
                    .setPositiveButton("हाँ, शुरू करें", (d, w) -> { prefs.clearSave(); launch(false); })
                    .setNegativeButton("नहीं", null).show();
            return;
        }
        launch(resume);
    }
    private void launch(boolean resume) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra("resume", resume);
        startActivity(i);
    }

    private void chooseStations() {
        final int n = RouteData.HALT_DATA.length;
        String[] items = new String[n - 1];
        for (int i = 0; i < n - 1; i++) items[i] = haltLabel(i);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("कहाँ से शुरू करें?")
                .setSingleChoiceItems(items, Math.min(prefs.startHalt(), n - 2), (d, w) -> { d.dismiss(); chooseEnd(w); })
                .setNegativeButton("रद्द", null).show();
    }
    private void chooseEnd(final int from) {
        final int n = RouteData.HALT_DATA.length;
        String[] items = new String[n - 1 - from];
        for (int i = from + 1; i < n; i++) items[i - from - 1] = haltLabel(i);
        int sel = Math.max(0, Math.min(items.length - 1, prefs.endHalt() - from - 1));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("कहाँ तक जाना है?")
                .setSingleChoiceItems(items, sel, (d, w) -> { d.dismiss(); prefs.setStations(from, from + 1 + w); refresh(); })
                .setNegativeButton("रद्द", null).show();
    }

    private void settings() {
        String[] items = {
                "गति पैमाना: " + scaleName(prefs.scale()),
                "आवाज़ (हिंदी घोषणा): " + (prefs.voice() ? "चालू" : "बंद"),
                "ध्वनि प्रभाव (इंजन, हॉर्न): " + (prefs.sound() ? "चालू" : "बंद"),
                "आवाज़ का स्तर: " + prefs.volume() + "%",
                "कंट्रोल आकार: " + Prefs.SIZE_NAMES[prefs.controlSize()],
                "कंपन: " + (prefs.vibrate() ? "चालू" : "बंद"),
                "हिंदी आवाज़ (TTS) सेटिंग खोलें",
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("सेटिंग्स")
                .setItems(items, (d, w) -> {
                    switch (w) {
                        case 0: pickScale(); return;
                        case 1: prefs.setVoice(!prefs.voice()); break;
                        case 2: prefs.setSound(!prefs.sound()); break;
                        case 3: { int v = prefs.volume(); prefs.setVolume(v >= 100 ? 40 : v + 20); break; }
                        case 4: prefs.setControlSize((prefs.controlSize() + 1) % 3); break;
                        case 5: prefs.setVibrate(!prefs.vibrate()); break;
                        case 6:
                            try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); } catch (Throwable t) {
                                try { startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); } catch (Throwable ignored) { }
                            }
                            return;
                    }
                    refresh(); settings();
                })
                .setNegativeButton("बंद करें", null).show();
    }
    private void pickScale() {
        int cur = 0; for (int i = 0; i < Prefs.SCALES.length; i++) if (Prefs.SCALES[i] == prefs.scale()) cur = i;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("गति पैमाना (स्टेशनों के बीच की दूरी)")
                .setSingleChoiceItems(Prefs.SCALE_NAMES, cur, (d, w) -> { prefs.setScale(Prefs.SCALES[w]); d.dismiss(); refresh(); settings(); })
                .show();
    }

    private void help() {
        String s = "आप WDG4G डीज़ल इंजन के लोको पायलट हैं। गाड़ी 14619 त्रिपुरा सुंदरी एक्सप्रेस को अगरतला से फ़िरोज़पुर कैंट तक समय पर पहुँचाना है।\n\n"
                + "• बायाँ लीवर — थ्रॉटल (नॉच 0 से 8)। ऊपर खिसकाने पर ताक़त बढ़ती है। नीचे पीला 'हॉर्न' बटन दबाए रखें।\n"
                + "• दायाँ लीवर — ट्रेन ब्रेक। नीचे खींचने पर ब्रेक बढ़ता है (एयर ब्रेक धीरे-धीरे लगता है)। लाल बटन — आपातकालीन ब्रेक; रुकने के बाद दोबारा दबाकर रीसेट करें।\n"
                + "• ब्रेक 25% से ज़्यादा लगे हों तो इंजन की ताक़त अपने-आप कट जाती है।\n\n"
                + "स्टेशन पर:\n• यात्रियों के उतरने-चढ़ने तक थ्रॉटल लॉक रहता है। स्टेशन मास्टर लाल झंडी दिखाता है।\n"
                + "• ठहराव पूरा होने पर स्टार्टर सिग्नल हरा/पीला होगा, गार्ड सीटी बजाकर हरी झंडी देगा। तब हॉर्न देकर चलें।\n"
                + "• अगले स्टेशन पर इंजन को सफ़ेद-काले '24' स्टॉप बोर्ड के पास रोकें — जितना पास, उतने ज़्यादा अंक।\n"
                + "• अगर गाड़ी जल्दी पहुँचे तो निर्धारित समय तक रुकना पड़ता है।\n\n"
                + "सिग्नल:\n• हरा — पूरी गति।  दोहरा पीला — सावधान, अगला सिग्नल पीला।  पीला — अगले सिग्नल पर रुकने को तैयार।  लाल — रुकें!\n"
                + "• लाल सिग्नल पार करना (SPAD) सबसे बड़ी गलती है — आपातकालीन ब्रेक और 500 अंक कटेंगे।\n"
                + "• 'A' प्लेट वाले स्वचालित सिग्नल पर लाल हो तो रुकें, प्रतीक्षा करें, फिर 15 किमी/घं से सावधानी से आगे बढ़ सकते हैं।\n\n"
                + "गति सीमा:\n• पीले बोर्ड पर लिखी गति से ज़्यादा न चलें। पहाड़ी खंड (बदरपुर–लमडिंग) में 50, स्टेशन यार्ड में 50, लंबे पुलों पर 75।\n"
                + "• ज़्यादा गति पर चेतावनी, फिर पेनल्टी ब्रेक।\n"
                + "• 'सी/फा' (W/L) सीटी बोर्ड दिखे तो हॉर्न बजाएँ — आगे फाटक है।\n"
                + "• हर 60 सेकंड में कोई कंट्रोल न छुएँ तो 'सतर्कता' अलार्म बजेगा — 'सतर्कता' बटन दबाएँ, वरना पेनल्टी ब्रेक।\n"
                + "• रात में और सुरंग में हेडलाइट जलाएँ।\n\n"
                + "पैमाना: 1:1 में पूरी असली दूरी है (पूरी यात्रा लगभग 40–56 घंटे)। 1:10 और 1:30 में स्टेशनों के बीच की दूरी छोटी हो जाती है, पर हर स्टेशन, सिग्नल और ठहराव वैसा ही रहता है।\n"
                + "हर स्टेशन पर यात्रा अपने-आप सहेजी जाती है — 'यात्रा जारी रखें' से वहीं से शुरू करें।\n\n"
                + "हिंदी आवाज़ के लिए फ़ोन में Google Text-to-Speech की हिंदी (भारत) वॉइस होनी चाहिए। न हो तो सेटिंग्स से डाउनलोड करें — तब तक सब कुछ स्क्रीन पर लिखा दिखेगा।\n\n"
                + "समय-सारणी स्रोत: erail.in / confirmtkt.com (14619)। यह एक खेल है — असली रेल संचालन के नियम सरल किए गए हैं।";
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(15); t.setTextColor(Color.WHITE); t.setPadding(dp(18), dp(12), dp(18), dp(12));
        ScrollView sv = new ScrollView(this); sv.addView(t);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("कैसे खेलें").setView(sv).setPositiveButton("ठीक है", null).show();
    }
}
