package com.playrang.recharge;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.playrang.recharge.core.Auth;
import com.playrang.recharge.core.Crypto;
import com.playrang.recharge.core.Models;
import com.playrang.recharge.core.RechargeProvider;
import com.playrang.recharge.core.Services;
import com.playrang.recharge.core.Store;
import com.playrang.recharge.demo.DemoPaymentGateway;
import com.playrang.recharge.ui.SlideView;
import com.playrang.recharge.ui.Ui;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Single-activity app. Every screen is built in code; a simple stack handles Back. */
public final class MainActivity extends Activity implements DemoPaymentGateway.Ui {
    static final String SUPPORT_PHONE = "9876828610", SUPPORT_EMAIL = "mannukumarbank222@gmail.com";
    static final long RELOCK_MS = 60_000L;

    Ui u; Auth auth; Store store; RechargeProvider rp; SharedPreferences settings;
    FrameLayout root; final ArrayList<Screen> stack = new ArrayList<>();
    final Handler h = new Handler(Looper.getMainLooper());
    boolean unlocked; long stoppedAt;

    abstract class Screen {
        abstract View build();
        /** return true if handled */
        boolean onBack() { return false; }
        void onHide() {}
    }

    // ------------------------------------------------------------------ lifecycle
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = new Ui(this); auth = new Auth(this); store = new Store(this); rp = Services.recharge();
        settings = getSharedPreferences("settings", MODE_PRIVATE);
        I18n.lang = settings.getString("lang", "en");
        getWindow().setStatusBarColor(Ui.BLUE_DARK);
        root = new FrameLayout(this); root.setBackgroundColor(Ui.BG);
        setContentView(root);
        startFlow();
    }

    void startFlow() {
        stack.clear(); unlocked = false;
        if (!settings.getBoolean("langChosen", false)) go(new LanguageScreen(true));
        else if (!auth.registered()) go(settings.getBoolean("introDone", false) ? new RegisterScreen() : new IntroScreen());
        else go(new LockScreen());
    }

    @Override protected void onStop() { super.onStop(); stoppedAt = System.currentTimeMillis(); }
    @Override protected void onRestart() {
        super.onRestart();
        if (auth.registered() && unlocked && System.currentTimeMillis() - stoppedAt > RELOCK_MS && !(top() instanceof LockScreen)) {
            unlocked = false; go(new LockScreen());
        }
    }
    @Override public void onBackPressed() {
        Screen t = top();
        if (t != null && t.onBack()) return;
        if (t instanceof LockScreen || stack.size() <= 1) { moveTaskToBack(true); return; }
        back();
    }

    // ------------------------------------------------------------------ navigation
    Screen top() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }
    void go(Screen s) { if (top() != null) top().onHide(); stack.add(s); render(); }
    void replace(Screen s) { if (!stack.isEmpty()) { top().onHide(); stack.remove(stack.size() - 1); } stack.add(s); render(); }
    void resetTo(Screen s) { if (top() != null) top().onHide(); stack.clear(); stack.add(s); render(); }
    void back() { if (stack.size() > 1) { top().onHide(); stack.remove(stack.size() - 1); render(); } }
    void render() {
        hideKeyboard();
        root.removeAllViews();
        root.addView(top().build(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
    void home() { resetTo(new HomeScreen()); }
    void hideKeyboard() {
        View f = getCurrentFocus();
        if (f != null) ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(), 0);
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    static String s(String k) { return I18n.s(k); }
    static String f(String k, Object... a) { return String.format(Locale.ROOT, I18n.s(k), a); }

    // ------------------------------------------------------------------ common layouts
    /** Blue header + scrolling body. */
    LinearLayout page(String title, View body, View footer) {
        LinearLayout p = u.col(); p.setBackgroundColor(Ui.BG);
        LinearLayout bar = u.row(); bar.setBackgroundColor(Ui.BLUE); bar.setPadding(u.dp(8), u.dp(8), u.dp(16), u.dp(8)); bar.setMinimumHeight(u.dp(56));
        TextView backBtn = u.tv("←", 22, 0xFFFFFFFF, true); backBtn.setGravity(Gravity.CENTER);
        backBtn.setBackground(u.ripple(u.round(0x33FFFFFF, 12))); backBtn.setContentDescription(s("back"));
        backBtn.setOnClickListener(v -> onBackPressed());
        bar.addView(backBtn, u.lp(u.dp(40), u.dp(40)));
        TextView t = u.tv(title, 19, 0xFFFFFFFF, true); t.setPadding(u.dp(12), 0, 0, 0); t.setSingleLine(true);
        bar.addView(t, u.weight(1));
        p.addView(bar, u.mw());
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true);
        body.setPadding(u.dp(14), u.dp(14), u.dp(14), u.dp(20));
        sv.addView(body);
        p.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        if (footer != null) { footer.setPadding(u.dp(14), u.dp(8), u.dp(14), u.dp(12)); footer.setBackgroundColor(0xFFFFFFFF); p.addView(footer, u.mw()); }
        return p;
    }

    TextView demoBanner(String text) {
        TextView t = u.tv("⚠ " + text, 14, Ui.YELLOW_TX, true);
        t.setBackground(u.stroke(Ui.YELLOW_BG, 0xFFF0C64A, 12)); t.setPadding(u.dp(12), u.dp(10), u.dp(12), u.dp(10));
        return t;
    }
    TextView label(String t) { TextView v = u.tv(t, 14, Ui.MUTED, true); v.setPadding(u.dp(2), u.dp(12), 0, u.dp(6)); return v; }
    TextView errorText() { TextView e = u.tv("", 14, Ui.RED, true); e.setPadding(u.dp(2), u.dp(8), 0, 0); e.setVisibility(View.GONE); return e; }
    void showError(TextView e, String msg) { e.setText(msg); e.setVisibility(msg == null || msg.isEmpty() ? View.GONE : View.VISIBLE); }
    String text(EditText e) { return e.getText().toString().trim(); }
    String fmtTime(long t) { return new SimpleDateFormat("dd MMM yyyy, hh:mm a", I18n.locale()).format(new Date(t)); }
    String masked(String m) { return m.length() == 10 ? "+91 " + m.substring(0, 2) + "XXXXXX" + m.substring(8) : m; }

    String lockMsg(Auth.Check c) {
        if (c.code == Auth.LOCKED) return f("locked_wait", (int) Math.ceil(c.waitMs / 1000.0));
        return f("wrong_left", c.triesLeft);
    }

    // ------------------------------------------------------------------ language
    final class LanguageScreen extends Screen {
        final boolean first;
        LanguageScreen(boolean first) { this.first = first; }
        View build() {
            LinearLayout b = u.col(); b.setGravity(Gravity.CENTER_HORIZONTAL);
            if (first) {
                b.setBackground(u.grad(Ui.BLUE_DARK, Ui.BLUE, 0)); b.setPadding(u.dp(24), u.dp(48), u.dp(24), u.dp(24));
                ImageView ic = new ImageView(MainActivity.this); ic.setImageResource(R.mipmap.ic_launcher);
                b.addView(ic, u.lp(u.dp(96), u.dp(96)));
                TextView t = u.tv("Rang Recharge", 28, 0xFFFFFFFF, true); t.setPadding(0, u.dp(14), 0, u.dp(4)); b.addView(t);
                b.addView(u.tv("Choose your language\nअपनी भाषा चुनें", 18, 0xFFDCE6FF, false));
                ((TextView) b.getChildAt(b.getChildCount() - 1)).setGravity(Gravity.CENTER);
                b.addView(u.space(28));
            }
            for (final String[] l : new String[][]{{"en", "English"}, {"hi", "हिन्दी (Hindi)"}}) {
                TextView btn = u.button(l[1], false);
                btn.setTextSize(19);
                if (l[0].equals(I18n.lang) && !first) btn.setText("✓  " + l[1]);
                btn.setOnClickListener(v -> {
                    I18n.lang = l[0];
                    settings.edit().putString("lang", l[0]).putBoolean("langChosen", true).apply();
                    if (first) replace(new IntroScreen()); else { back(); toast(s("lang_changed")); }
                });
                b.addView(btn, u.mw(14));
            }
            if (first) {
                b.addView(u.space(24));
                TextView n = u.tv("You can change this later in More → Language.\nइसे बाद में More → भाषा में बदल सकते हैं।", 13, 0xFFC5D3F5, false);
                n.setGravity(Gravity.CENTER); b.addView(n);
                ScrollView sv = new ScrollView(MainActivity.this); sv.setFillViewport(true); sv.addView(b); return sv;
            }
            return page(s("language"), b, null);
        }
    }

    // ------------------------------------------------------------------ intro carousel
    final class IntroScreen extends Screen {
        int i = 0;
        final String[][] pages = {{"📱", "intro1_t", "intro1_d"}, {"⚡", "intro2_t", "intro2_d"}, {"🧾", "intro3_t", "intro3_d"}, {"🎧", "intro4_t", "intro4_d"}};
        View build() {
            LinearLayout b = u.col(); b.setBackground(u.grad(Ui.BLUE_DARK, Ui.BLUE, 0)); b.setGravity(Gravity.CENTER_HORIZONTAL);
            b.setPadding(u.dp(24), u.dp(20), u.dp(24), u.dp(20));
            LinearLayout topRow = u.row(); topRow.setGravity(Gravity.END);
            TextView skip = u.tv(s("skip"), 16, 0xFFFFFFFF, true); skip.setPadding(u.dp(12), u.dp(8), u.dp(12), u.dp(8));
            skip.setOnClickListener(v -> done()); topRow.addView(skip); b.addView(topRow, u.mw());
            final TextView title = u.tv("", 28, 0xFFFFFFFF, true); title.setGravity(Gravity.CENTER);
            final TextView art = u.tv("", 72, 0xFFFFFFFF, false); art.setGravity(Gravity.CENTER); art.setBackground(u.oval(0x33FFFFFF));
            final TextView desc = u.tv("", 17, 0xFFDCE6FF, false); desc.setGravity(Gravity.CENTER);
            final LinearLayout dots = u.row(); dots.setGravity(Gravity.CENTER);
            final TextView next = u.button("", false);
            b.addView(title, u.mw(24));
            LinearLayout.LayoutParams ap = u.lp(u.dp(180), u.dp(180)); ap.topMargin = u.dp(32); b.addView(art, ap);
            b.addView(desc, u.mw(28));
            View fill = new View(MainActivity.this); b.addView(fill, new LinearLayout.LayoutParams(1, 0, 1));
            b.addView(dots, u.mw(12));
            b.addView(next, u.mw(18));
            final Runnable show = new Runnable() { public void run() {
                title.setText(s(pages[i][1])); art.setText(pages[i][0]); desc.setText(s(pages[i][2]));
                next.setText(i == pages.length - 1 ? s("get_started") : s("next"));
                dots.removeAllViews();
                for (int k = 0; k < pages.length; k++) {
                    View dot = new View(MainActivity.this); dot.setBackground(u.round(k == i ? 0xFFFFFFFF : 0x66FFFFFF, 4));
                    LinearLayout.LayoutParams lp = u.lp(u.dp(k == i ? 22 : 8), u.dp(8)); lp.setMargins(u.dp(4), 0, u.dp(4), 0); dots.addView(dot, lp);
                }
            } };
            show.run();
            next.setOnClickListener(v -> { if (i < pages.length - 1) { i++; show.run(); } else done(); });
            final float[] downX = new float[1];
            b.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { downX[0] = e.getX(); return true; }
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - downX[0];
                    if (dx < -u.dp(60) && i < pages.length - 1) { i++; show.run(); }
                    else if (dx > u.dp(60) && i > 0) { i--; show.run(); }
                    return true;
                }
                return true;
            });
            return b;
        }
        void done() { settings.edit().putBoolean("introDone", true).apply(); replace(new RegisterScreen()); }
    }

    // ------------------------------------------------------------------ register
    final class RegisterScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            b.addView(demoBanner(s("demo_short")), u.mw());
            TextView h1 = u.tv(s("create_account"), 22, Ui.TEXT, true); h1.setPadding(0, u.dp(14), 0, u.dp(2)); b.addView(h1);
            b.addView(u.tv(s("create_account_d"), 14, Ui.MUTED, false));
            final EditText name = u.edit(s("full_name"), Ui.T_TEXT, 40);
            final EditText mob = u.edit(s("mobile_number"), Ui.T_PHONE, 10);
            final EditText pw = u.edit(s("password"), Ui.T_PASS, 32), pw2 = u.edit(s("confirm_password"), Ui.T_PASS, 32);
            final EditText pin = u.edit(s("set_pin"), Ui.T_PIN, 4), pin2 = u.edit(s("confirm_pin"), Ui.T_PIN, 4);
            final Spinner q = new Spinner(MainActivity.this);
            q.setAdapter(new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_dropdown_item, I18n.isHi() ? Auth.QUESTIONS_HI : Auth.QUESTIONS_EN));
            q.setBackground(u.stroke(0xFFFFFFFF, 0xFFC9D2E3, 12)); q.setMinimumHeight(u.dp(48));
            final EditText ans = u.edit(s("answer"), Ui.T_TEXT, 40);
            b.addView(label(s("full_name")), u.mw()); b.addView(name, u.mw());
            b.addView(label(s("mobile_number")), u.mw()); b.addView(mob, u.mw());
            b.addView(label(s("password_rule")), u.mw()); b.addView(pw, u.mw()); b.addView(pw2, u.mw(8));
            b.addView(label(s("pin_rule")), u.mw()); b.addView(pin, u.mw()); b.addView(pin2, u.mw(8));
            b.addView(label(s("security_q")), u.mw()); b.addView(q, u.mw()); b.addView(ans, u.mw(8));
            final TextView err = errorText(); b.addView(err, u.mw());
            TextView go = u.button(s("create_account"), true); b.addView(go, u.mw(16));
            go.setOnClickListener(v -> {
                String n = text(name), m = text(mob), p1 = pw.getText().toString(), p2 = pw2.getText().toString(), a = text(ans);
                String k1 = pin.getText().toString(), k2 = pin2.getText().toString();
                if (n.length() < 2) { showError(err, s("err_name")); return; }
                if (!m.matches("[6-9]\\d{9}")) { showError(err, s("err_mobile")); return; }
                if (!Crypto.isGoodPassword(p1)) { showError(err, s("password_rule")); return; }
                if (!p1.equals(p2)) { showError(err, s("err_pw_match")); return; }
                if (!Crypto.isGoodPin(k1)) { showError(err, s("err_pin_weak")); return; }
                if (!k1.equals(k2)) { showError(err, s("err_pin_match")); return; }
                if (Crypto.normAnswer(a).length() < 2) { showError(err, s("err_answer")); return; }
                auth.register(n, m, p1, k1, q.getSelectedItemPosition(), a);
                unlocked = true; toast(s("account_created")); home();
            });
            return page(s("create_account"), b, null);
        }
    }

    // ------------------------------------------------------------------ lock (PIN)
    final class LockScreen extends Screen {
        final StringBuilder pin = new StringBuilder();
        TextView msg; LinearLayout dots, pad; Runnable ticker; boolean wasLocked;
        View build() {
            LinearLayout b = u.col(); b.setGravity(Gravity.CENTER_HORIZONTAL); b.setBackgroundColor(0xFFFFFFFF);
            LinearLayout head = u.col(); head.setGravity(Gravity.CENTER_HORIZONTAL); head.setBackground(u.grad(Ui.BLUE_DARK, Ui.BLUE, 0));
            head.setPadding(u.dp(20), u.dp(28), u.dp(20), u.dp(24));
            ImageView ic = new ImageView(MainActivity.this); ic.setImageResource(R.mipmap.ic_launcher); head.addView(ic, u.lp(u.dp(64), u.dp(64)));
            TextView hi = u.tv(f("welcome_back", auth.name()), 20, 0xFFFFFFFF, true); hi.setGravity(Gravity.CENTER); hi.setPadding(0, u.dp(10), 0, 0); head.addView(hi);
            TextView sub = u.tv(s("enter_pin"), 15, 0xFFDCE6FF, false); sub.setGravity(Gravity.CENTER); head.addView(sub);
            b.addView(head, u.mw());
            dots = u.row(); dots.setGravity(Gravity.CENTER); dots.setPadding(0, u.dp(22), 0, u.dp(6)); b.addView(dots, u.mw());
            msg = u.tv("", 14, Ui.RED, true); msg.setGravity(Gravity.CENTER); msg.setMinHeight(u.dp(22)); b.addView(msg, u.mw());
            pad = u.col(); pad.setPadding(u.dp(28), u.dp(4), u.dp(28), 0);
            String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"", "0", "⌫"}};
            for (String[] r : keys) {
                LinearLayout row = u.row();
                for (final String k : r) {
                    TextView key = u.tv(k, 26, Ui.TEXT, false); key.setGravity(Gravity.CENTER);
                    if (!k.isEmpty()) { key.setBackground(u.ripple(u.round(0xFFF0F3F9, 30))); key.setOnClickListener(v -> press(k)); }
                    if (k.equals("⌫")) key.setContentDescription(s("delete"));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, u.dp(58), 1); lp.setMargins(u.dp(8), u.dp(6), u.dp(8), u.dp(6));
                    row.addView(key, lp);
                }
                pad.addView(row, u.mw());
            }
            b.addView(pad, u.mw());
            LinearLayout links = u.row(); links.setGravity(Gravity.CENTER); links.setPadding(0, u.dp(8), 0, 0);
            TextView forgot = u.link(s("forgot_pin")); forgot.setOnClickListener(v -> go(new RecoverScreen(true)));
            TextView pwl = u.link(s("login_password")); pwl.setOnClickListener(v -> go(new PasswordLoginScreen()));
            links.addView(forgot); links.addView(u.tv("  •  ", 14, Ui.MUTED, false)); links.addView(pwl);
            b.addView(links, u.mw());
            drawDots(); tick();
            ScrollView sv = new ScrollView(MainActivity.this); sv.setFillViewport(true); sv.setBackgroundColor(0xFFFFFFFF); sv.addView(b); return sv;
        }
        void drawDots() {
            dots.removeAllViews();
            for (int k = 0; k < 4; k++) {
                View d = new View(MainActivity.this);
                d.setBackground(k < pin.length() ? u.oval(Ui.BLUE) : u.stroke(0xFFFFFFFF, 0xFF9AA3B5, 9));
                LinearLayout.LayoutParams lp = u.lp(u.dp(18), u.dp(18)); lp.setMargins(u.dp(10), 0, u.dp(10), 0); dots.addView(d, lp);
            }
        }
        void tick() {
            long r = auth.lockRemaining();
            setPadEnabled(r == 0);
            if (r > 0) {
                wasLocked = true;
                msg.setText(f("locked_wait", (int) Math.ceil(r / 1000.0)));
                ticker = this::tick; h.postDelayed(ticker, 500);
            } else if (wasLocked) { wasLocked = false; msg.setText(s("try_again_now")); }
        }
        void setPadEnabled(boolean e) { pad.setAlpha(e ? 1f : 0.4f); for (int i = 0; i < pad.getChildCount(); i++) { ViewGroup r = (ViewGroup) pad.getChildAt(i); for (int j = 0; j < r.getChildCount(); j++) r.getChildAt(j).setEnabled(e); } }
        void press(String k) {
            if (k.equals("⌫")) { if (pin.length() > 0) pin.setLength(pin.length() - 1); drawDots(); return; }
            if (pin.length() >= 4) return;
            pin.append(k); drawDots();
            if (pin.length() == 4) {
                Auth.Check c = auth.checkPin(pin.toString());
                pin.setLength(0);
                if (c.code == Auth.OK) { unlocked = true; onHide(); if (stack.size() > 1) back(); else home(); return; }
                msg.setText(lockMsg(c)); drawDots();
                if (c.code == Auth.LOCKED) tick();
            }
        }
        @Override void onHide() { if (ticker != null) h.removeCallbacks(ticker); }
    }

    void unlockedFromAuthFlow() {
        unlocked = true;
        // If the lock screen sat on top of an existing stack, drop the auth screens and return there.
        int i = stack.size() - 1;
        while (i >= 0 && !(stack.get(i) instanceof LockScreen)) i--;
        if (i > 0) { while (stack.size() > i) stack.remove(stack.size() - 1); render(); }
        else home();
    }

    final class PasswordLoginScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            b.addView(u.tv(f("welcome_back", auth.name()), 20, Ui.TEXT, true));
            final EditText pw = u.edit(s("password"), Ui.T_PASS, 32);
            b.addView(label(s("password")), u.mw()); b.addView(pw, u.mw());
            final TextView err = errorText(); b.addView(err, u.mw());
            TextView go = u.button(s("login"), true); b.addView(go, u.mw(16));
            go.setOnClickListener(v -> {
                Auth.Check c = auth.checkPassword(pw.getText().toString());
                if (c.code == Auth.OK) unlockedFromAuthFlow(); else { pw.setText(""); showError(err, lockMsg(c)); }
            });
            TextView forgot = u.link(s("forgot_password")); forgot.setOnClickListener(v -> go(new RecoverScreen(false)));
            b.addView(forgot, u.mw(10));
            return page(s("login_password"), b, null);
        }
    }

    /** Forgot PIN / password: verify with demo OTP or the security question, then set a new one. */
    final class RecoverScreen extends Screen {
        final boolean pinMode; int step = 0; String otp; boolean viaOtp;
        RecoverScreen(boolean pinMode) { this.pinMode = pinMode; }
        View build() {
            final LinearLayout b = u.col();
            final TextView err = errorText();
            if (step == 0) {
                b.addView(u.tv(s("verify_it_is_you"), 18, Ui.TEXT, true));
                TextView o = u.button(f("otp_to", masked(auth.mobile())), true);
                o.setOnClickListener(v -> { viaOtp = true; otp = Crypto.otp(); step = 1; render(); });
                TextView qb = u.button(s("answer_security_q"), false);
                qb.setOnClickListener(v -> { viaOtp = false; step = 1; render(); });
                b.addView(o, u.mw(16)); b.addView(qb, u.mw(12));
            } else if (step == 1) {
                final EditText in;
                if (viaOtp) {
                    b.addView(demoBanner(f("demo_otp", otp)), u.mw());
                    in = u.edit(s("enter_otp"), Ui.T_NUM, 6);
                    b.addView(label(s("enter_otp")), u.mw());
                } else {
                    in = u.edit(s("answer"), Ui.T_TEXT, 40);
                    b.addView(label((I18n.isHi() ? Auth.QUESTIONS_HI : Auth.QUESTIONS_EN)[Math.min(2, auth.question())]), u.mw());
                }
                b.addView(in, u.mw()); b.addView(err, u.mw());
                TextView go = u.button(s("verify"), true); b.addView(go, u.mw(16));
                go.setOnClickListener(v -> {
                    Auth.Check c = viaOtp ? auth.recordOtp(otp != null && otp.equals(text(in))) : auth.checkAnswer(text(in));
                    if (c.code == Auth.OK) { otp = null; step = 2; render(); } else { in.setText(""); showError(err, lockMsg(c)); }
                });
            } else {
                b.addView(u.tv(pinMode ? s("set_new_pin") : s("set_new_password"), 18, Ui.TEXT, true));
                final EditText a = pinMode ? u.edit(s("new_pin"), Ui.T_PIN, 4) : u.edit(s("new_password"), Ui.T_PASS, 32);
                final EditText c2 = pinMode ? u.edit(s("confirm_pin"), Ui.T_PIN, 4) : u.edit(s("confirm_password"), Ui.T_PASS, 32);
                b.addView(label(pinMode ? s("pin_rule") : s("password_rule")), u.mw());
                b.addView(a, u.mw()); b.addView(c2, u.mw(8)); b.addView(err, u.mw());
                TextView go = u.button(s("save"), true); b.addView(go, u.mw(16));
                go.setOnClickListener(v -> {
                    String x = a.getText().toString(), y = c2.getText().toString();
                    if (pinMode ? !Crypto.isGoodPin(x) : !Crypto.isGoodPassword(x)) { showError(err, pinMode ? s("err_pin_weak") : s("password_rule")); return; }
                    if (!x.equals(y)) { showError(err, pinMode ? s("err_pin_match") : s("err_pw_match")); return; }
                    if (pinMode) auth.setPin(x); else auth.setPassword(x);
                    toast(pinMode ? s("pin_changed") : s("password_changed"));
                    unlockedFromAuthFlow();
                });
            }
            return page(pinMode ? s("forgot_pin") : s("forgot_password"), b, null);
        }
    }

    // ------------------------------------------------------------------ tabs: Home / Services / More
    LinearLayout withNav(String title, View body, int tab) {
        LinearLayout p = u.col(); p.setBackgroundColor(Ui.BG);
        LinearLayout bar = u.row(); bar.setBackgroundColor(Ui.BLUE); bar.setPadding(u.dp(16), u.dp(10), u.dp(12), u.dp(10)); bar.setMinimumHeight(u.dp(56));
        TextView t = u.tv(title, 20, 0xFFFFFFFF, true); bar.addView(t, u.weight(1));
        TextView wal = u.tv("👛 " + Store.rupees(store.wallet()), 14, 0xFFFFFFFF, true);
        wal.setBackground(u.ripple(u.round(0x33FFFFFF, 16))); wal.setPadding(u.dp(10), u.dp(6), u.dp(10), u.dp(6));
        wal.setOnClickListener(v -> showBalance());
        bar.addView(wal);
        p.addView(bar, u.mw());
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true);
        body.setPadding(u.dp(14), u.dp(14), u.dp(14), u.dp(20)); sv.addView(body);
        p.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout nav = u.row(); nav.setBackgroundColor(0xFFFFFFFF); nav.setElevation(u.dp(8)); nav.setPadding(0, u.dp(4), 0, u.dp(4));
        String[][] items = {{"🏠", s("home")}, {"₹", s("services")}, {"⋯", s("more")}};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout it = u.col(); it.setGravity(Gravity.CENTER); it.setBackground(u.ripple(null));
            TextView ic;
            if (i == 1) { ic = u.tv(items[i][0], 22, 0xFFFFFFFF, true); ic.setGravity(Gravity.CENTER); ic.setBackground(u.oval(Ui.BLUE)); it.addView(ic, u.lp(u.dp(44), u.dp(44))); }
            else { ic = u.tv(items[i][0], 20, tab == i ? Ui.BLUE : Ui.MUTED, true); ic.setGravity(Gravity.CENTER); it.addView(ic, u.lp(u.dp(44), u.dp(30))); }
            TextView l = u.tv(items[i][1], 12, tab == i ? Ui.BLUE : Ui.MUTED, tab == i); l.setGravity(Gravity.CENTER); it.addView(l);
            it.setContentDescription(items[i][1]);
            it.setOnClickListener(v -> { if (idx != tab) resetTo(idx == 0 ? new HomeScreen() : idx == 1 ? new ServicesScreen() : new MoreScreen()); });
            nav.addView(it, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        p.addView(nav, u.mw());
        return p;
    }

    /** A big coloured tile with an emoji icon. */
    LinearLayout tile(String emoji, String text, int color, View.OnClickListener l, boolean big) {
        LinearLayout t = u.col(); t.setGravity(Gravity.CENTER);
        t.setBackground(u.ripple(u.grad(color, (color & 0x00FFFFFF) | 0xCC000000, 16))); t.setElevation(u.dp(2));
        t.setPadding(u.dp(6), u.dp(big ? 16 : 12), u.dp(6), u.dp(big ? 16 : 12));
        TextView ic = u.tv(emoji, big ? 30 : 26, 0xFFFFFFFF, false); ic.setGravity(Gravity.CENTER); t.addView(ic);
        TextView tx = u.tv(text, 13, 0xFFFFFFFF, true); tx.setGravity(Gravity.CENTER); tx.setPadding(0, u.dp(6), 0, 0); tx.setMaxLines(2); t.addView(tx);
        t.setContentDescription(text); t.setClickable(true); t.setOnClickListener(l);
        return t;
    }
    LinearLayout.LayoutParams tileLp(int marginDp) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1); p.setMargins(u.dp(marginDp), 0, u.dp(marginDp), 0); return p; }

    final class HomeScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            // banner
            LinearLayout ban = u.col(); ban.setBackground(u.grad(0xFF0B1F6B, 0xFF2F6BEA, 18)); ban.setPadding(u.dp(18), u.dp(16), u.dp(18), u.dp(16)); ban.setElevation(u.dp(3));
            ban.addView(u.tv(f("namaste", firstName()), 15, 0xFFCFDcff, false));
            TextView bt = u.tv(s("banner_t"), 21, 0xFFFFFFFF, true); bt.setPadding(0, u.dp(4), 0, u.dp(4)); ban.addView(bt);
            ban.addView(u.tv(s("banner_d"), 14, 0xFFDCE6FF, false));
            TextView demo = u.tv(s("demo_tag"), 12, 0xFF0B1F6B, true); demo.setBackground(u.round(0xFFFFD54F, 10)); demo.setPadding(u.dp(10), u.dp(4), u.dp(10), u.dp(4));
            LinearLayout dr = u.row(); dr.setPadding(0, u.dp(10), 0, 0); dr.addView(demo); ban.addView(dr);
            b.addView(ban, u.mw());
            // tiles
            LinearLayout r1 = u.row(); r1.setPadding(0, u.dp(14), 0, 0);
            r1.addView(tile("👛", s("add_money"), 0xFF7E57C2, v -> go(new AddMoneyScreen()), true), tileLp(5));
            r1.addView(tile("📱", s("recharge"), 0xFFF08A24, v -> go(new MobileRechargeScreen()), true), tileLp(5));
            b.addView(r1, u.mw());
            LinearLayout r2 = u.row(); r2.setPadding(0, u.dp(10), 0, 0);
            r2.addView(tile("💬", s("chat_with_us"), 0xFF1EA35A, v -> openWhatsApp(), false), tileLp(5));
            r2.addView(tile("🎧", s("talk_to_us"), 0xFFE0457B, v -> go(new SupportScreen()), false), tileLp(5));
            r2.addView(tile("📊", s("reports"), 0xFF2D9CDB, v -> go(new ReportsScreen()), false), tileLp(5));
            b.addView(r2, u.mw());
            // quick services
            LinearLayout qc = u.card(); qc.addView(u.tv(s("quick_services"), 16, Ui.TEXT, true));
            LinearLayout qr = u.row(); qr.setPadding(0, u.dp(10), 0, 0);
            for (String id : new String[]{"mobile", "dth", "fastag", "electricity"}) qr.addView(serviceCell(Catalog.get(id), false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            qc.addView(qr, u.mw());
            TextView all = u.link(s("all_services") + " →"); all.setOnClickListener(v -> resetTo(new ServicesScreen())); qc.addView(all, u.mw(4));
            b.addView(qc, u.mw(14));
            // logo + buttons
            TextView logo = u.tv("Rang Recharge", 26, Ui.BLUE, true); logo.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)); logo.setGravity(Gravity.CENTER);
            b.addView(logo, u.mw(18));
            LinearLayout br = u.row(); br.setPadding(0, u.dp(10), 0, 0);
            TextView cb = u.button("🎁 " + s("cash_back"), true); cb.setTextSize(14); cb.setOnClickListener(v -> go(new CashbackScreen()));
            TextView bal = u.button("👛 " + s("check_balance"), true); bal.setTextSize(14); bal.setOnClickListener(v -> showBalance());
            br.addView(cb, tileLp(5)); br.addView(bal, tileLp(5));
            b.addView(br, u.mw());
            return withNav("Rang Recharge", b, 0);
        }
    }
    String firstName() { String n = auth.name(); int i = n.indexOf(' '); return i > 0 ? n.substring(0, i) : n; }

    LinearLayout serviceCell(final Catalog.Service sv, boolean boxed) {
        LinearLayout c = u.col(); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setPadding(u.dp(2), u.dp(8), u.dp(2), u.dp(8));
        c.setBackground(u.ripple(boxed ? u.round(0xFFFFFFFF, 14) : null)); if (boxed) c.setElevation(u.dp(1));
        c.addView(u.icon(sv.emoji, sv.color, 46));
        TextView l = u.tv(sv.label(), 12, Ui.TEXT, true); l.setGravity(Gravity.CENTER); l.setPadding(0, u.dp(6), 0, 0); l.setMaxLines(2); c.addView(l);
        c.setContentDescription(sv.label()); c.setClickable(true);
        c.setOnClickListener(v -> openService(sv));
        return c;
    }
    void openService(Catalog.Service sv) { if (sv.id.equals("mobile")) go(new MobileRechargeScreen()); else go(new BillScreen(sv)); }

    final class ServicesScreen extends Screen {
        String query = "";
        View build() {
            final LinearLayout b = u.col();
            final EditText search = u.edit("🔍 " + s("search_services"), Ui.T_TEXT, 30);
            search.setText(query);
            b.addView(search, u.mw());
            final LinearLayout grid = u.col(); b.addView(grid, u.mw());
            final Runnable fill = () -> {
                grid.removeAllViews();
                String qy = query.toLowerCase(Locale.ROOT);
                for (String[] sec : new String[][]{{"sec_recharge", "R"}, {"sec_bills", "B"}}) {
                    List<Catalog.Service> list = new ArrayList<>();
                    for (Catalog.Service sv : Catalog.ALL) if (sv.group.equals(sec[1]) && sv.matches(qy)) list.add(sv);
                    if (list.isEmpty()) continue;
                    grid.addView(label(s(sec[0])), u.mw());
                    LinearLayout row = null;
                    for (int i = 0; i < list.size(); i++) {
                        if (i % 3 == 0) { row = u.row(); row.setGravity(Gravity.TOP); grid.addView(row, u.mw(i == 0 ? 0 : 10)); }
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1); lp.setMargins(u.dp(5), 0, u.dp(5), 0);
                        row.addView(serviceCell(list.get(i), true), lp);
                    }
                    if (list.size() % 3 != 0) for (int k = list.size() % 3; k < 3; k++) { View e = new View(MainActivity.this); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1); lp.setMargins(u.dp(5), 0, u.dp(5), 0); row.addView(e, lp); }
                }
                if (grid.getChildCount() == 0) { TextView n = u.tv(s("no_results"), 15, Ui.MUTED, false); n.setPadding(0, u.dp(24), 0, 0); n.setGravity(Gravity.CENTER); grid.addView(n, u.mw()); }
            };
            fill.run();
            search.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence a, int b1, int c, int d) {}
                public void onTextChanged(CharSequence a, int b1, int c, int d) {}
                public void afterTextChanged(Editable e) { query = e.toString().trim(); fill.run(); }
            });
            return withNav(s("services"), b, 1);
        }
    }

    final class MoreScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            LinearLayout prof = u.card(); LinearLayout pr = u.row();
            pr.addView(u.badge(initials(auth.name()), Ui.BLUE, 52));
            LinearLayout pc = u.col(); pc.setPadding(u.dp(14), 0, 0, 0);
            pc.addView(u.tv(auth.name(), 18, Ui.TEXT, true)); pc.addView(u.tv(masked(auth.mobile()), 14, Ui.MUTED, false));
            pr.addView(pc, u.weight(1)); prof.addView(pr, u.mw()); b.addView(prof, u.mw());
            LinearLayout list = u.card(); list.setPadding(u.dp(6), u.dp(4), u.dp(6), u.dp(4));
            addRow(list, "🌐", s("language"), I18n.isHi() ? "हिन्दी" : "English", () -> go(new LanguageScreen(false)));
            addRow(list, "🔢", s("change_pin"), null, () -> go(new ChangeSecretScreen(true)));
            addRow(list, "🔑", s("change_password"), null, () -> go(new ChangeSecretScreen(false)));
            addRow(list, "📊", s("reports"), null, () -> go(new ReportsScreen()));
            addRow(list, "🎁", s("cash_back"), null, () -> go(new CashbackScreen()));
            addRow(list, "🎧", s("help_support"), null, () -> go(new SupportScreen()));
            addRow(list, "ℹ️", s("about"), null, () -> go(new AboutScreen()));
            addRow(list, "🔒", s("lock_now"), null, () -> { unlocked = false; resetTo(new LockScreen()); });
            addRow(list, "🗑️", s("reset_demo"), null, () -> new AlertDialog.Builder(MainActivity.this).setTitle(s("reset_demo"))
                    .setMessage(s("reset_demo_d")).setNegativeButton(s("cancel"), null)
                    .setPositiveButton(s("reset"), (d, w) -> { auth.wipe(); store.wipe(); settings.edit().putBoolean("introDone", false).apply(); startFlow(); }).show());
            b.addView(list, u.mw(14));
            TextView v = u.tv("Rang Recharge v1.0 • " + s("demo_short"), 12, Ui.MUTED, false); v.setGravity(Gravity.CENTER); b.addView(v, u.mw(14));
            return withNav(s("more"), b, 2);
        }
    }
    String initials(String n) { String[] p = n.trim().split("\\s+"); String r = ""; for (int i = 0; i < p.length && r.length() < 2; i++) if (!p[i].isEmpty()) r += p[i].substring(0, 1).toUpperCase(Locale.ROOT); return r.isEmpty() ? "R" : r; }
    void addRow(LinearLayout list, String emoji, String title, String right, final Runnable r) {
        if (list.getChildCount() > 0) list.addView(u.divider());
        LinearLayout row = u.row(); row.setPadding(u.dp(10), u.dp(12), u.dp(10), u.dp(12)); row.setBackground(u.ripple(null)); row.setMinimumHeight(u.dp(52));
        TextView e = u.tv(emoji, 18, Ui.TEXT, false); e.setGravity(Gravity.CENTER); row.addView(e, u.lp(u.dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(u.tv(title, 16, Ui.TEXT, false), u.weight(1));
        if (right != null) row.addView(u.tv(right, 14, Ui.MUTED, false));
        row.addView(u.tv("  ›", 20, Ui.MUTED, false));
        row.setOnClickListener(v -> r.run()); row.setContentDescription(title);
        list.addView(row, u.mw());
    }

    void showBalance() {
        new AlertDialog.Builder(this).setTitle(s("wallet_balance"))
                .setMessage(Store.rupees(store.wallet()) + "\n\n" + s("cashback_earned") + ": " + Store.rupees(store.cashback()) + "\n\n" + s("demo_wallet_note"))
                .setPositiveButton(s("add_money"), (d, w) -> go(new AddMoneyScreen())).setNegativeButton(s("close"), null).show();
    }

    // ------------------------------------------------------------------ change PIN / password
    final class ChangeSecretScreen extends Screen {
        final boolean pin; ChangeSecretScreen(boolean pin) { this.pin = pin; }
        View build() {
            LinearLayout b = u.col();
            final EditText cur = pin ? u.edit(s("current_pin"), Ui.T_PIN, 4) : u.edit(s("current_password"), Ui.T_PASS, 32);
            final EditText n1 = pin ? u.edit(s("new_pin"), Ui.T_PIN, 4) : u.edit(s("new_password"), Ui.T_PASS, 32);
            final EditText n2 = pin ? u.edit(s("confirm_pin"), Ui.T_PIN, 4) : u.edit(s("confirm_password"), Ui.T_PASS, 32);
            b.addView(label(pin ? s("current_pin") : s("current_password")), u.mw()); b.addView(cur, u.mw());
            b.addView(label(pin ? s("pin_rule") : s("password_rule")), u.mw()); b.addView(n1, u.mw()); b.addView(n2, u.mw(8));
            final TextView err = errorText(); b.addView(err, u.mw());
            TextView go = u.button(s("save"), true); b.addView(go, u.mw(16));
            go.setOnClickListener(v -> {
                String x = n1.getText().toString(), y = n2.getText().toString();
                if (pin ? !Crypto.isGoodPin(x) : !Crypto.isGoodPassword(x)) { showError(err, pin ? s("err_pin_weak") : s("password_rule")); return; }
                if (!x.equals(y)) { showError(err, pin ? s("err_pin_match") : s("err_pw_match")); return; }
                Auth.Check c = pin ? auth.checkPin(cur.getText().toString()) : auth.checkPassword(cur.getText().toString());
                if (c.code != Auth.OK) { cur.setText(""); showError(err, lockMsg(c)); return; }
                if (pin) auth.setPin(x); else auth.setPassword(x);
                toast(pin ? s("pin_changed") : s("password_changed")); back();
            });
            TextView forgot = u.link(pin ? s("forgot_pin") : s("forgot_password")); forgot.setOnClickListener(v -> go(new RecoverScreen(pin)));
            b.addView(forgot, u.mw(8));
            return page(pin ? s("change_pin") : s("change_password"), b, null);
        }
    }

    // ------------------------------------------------------------------ mobile recharge
    final class MobileRechargeScreen extends Screen {
        String number = "", circle = null, cat = "popular"; Models.Operator op;
        View build() {
            final LinearLayout b = u.col();
            final EditText num = u.edit(s("mobile_number"), Ui.T_PHONE, 10); num.setText(number);
            b.addView(label(s("enter_mobile")), u.mw()); b.addView(num, u.mw());
            TextView mine = u.link(s("my_number")); mine.setGravity(Gravity.START); b.addView(mine);
            mine.setOnClickListener(v -> num.setText(auth.mobile()));
            b.addView(label(s("operator")), u.mw());
            final LinearLayout ops = u.row(); b.addView(ops, u.mw());
            final TextView opHint = u.tv("", 12, Ui.MUTED, false); b.addView(opHint, u.mw());
            b.addView(label(s("circle")), u.mw());
            final Spinner cs = new Spinner(MainActivity.this);
            final List<String> circles = rp.circles();
            cs.setAdapter(new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_dropdown_item, circles));
            cs.setBackground(u.stroke(0xFFFFFFFF, 0xFFC9D2E3, 12)); cs.setMinimumHeight(u.dp(48));
            cs.setSelection(Math.max(0, circles.indexOf(circle == null ? "Bihar & Jharkhand" : circle)));
            b.addView(cs, u.mw());
            final LinearLayout tabs = u.row(); tabs.setPadding(0, u.dp(14), 0, u.dp(4)); b.addView(tabs, u.mw());
            final LinearLayout plans = u.col(); b.addView(plans, u.mw());
            final TextView err = errorText();
            final Runnable[] drawPlans = new Runnable[1];
            final Runnable drawOps = () -> {
                ops.removeAllViews();
                for (final Models.Operator o : rp.operators("mobile")) {
                    LinearLayout chip = u.col(); chip.setGravity(Gravity.CENTER); chip.setPadding(u.dp(4), u.dp(8), u.dp(4), u.dp(8));
                    boolean sel = op != null && op.id.equals(o.id);
                    chip.setBackground(u.ripple(sel ? u.stroke(0xFFE8EFFF, Ui.BLUE, 12) : u.stroke(0xFFFFFFFF, Ui.LINE, 12)));
                    chip.addView(u.badge(o.badge, o.color, 36));
                    TextView l = u.tv(o.name, 12, sel ? Ui.BLUE : Ui.TEXT, sel); l.setPadding(0, u.dp(4), 0, 0); chip.addView(l);
                    chip.setContentDescription(o.name);
                    chip.setOnClickListener(v -> { op = o; opHint.setText(""); render(); });
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); lp.setMargins(u.dp(3), 0, u.dp(3), 0);
                    ops.addView(chip, lp);
                }
            };
            drawOps.run();
            drawPlans[0] = () -> {
                tabs.removeAllViews(); plans.removeAllViews();
                if (op == null) { TextView t = u.tv(s("pick_operator_first"), 14, Ui.MUTED, false); t.setPadding(0, u.dp(10), 0, 0); plans.addView(t); return; }
                for (final String[] c : new String[][]{{"popular", s("cat_popular")}, {"long", s("cat_long")}, {"data", s("cat_data")}}) {
                    TextView t = u.tv(c[1], 14, cat.equals(c[0]) ? 0xFFFFFFFF : Ui.BLUE, true);
                    t.setBackground(u.ripple(cat.equals(c[0]) ? u.round(Ui.BLUE, 16) : u.stroke(0xFFFFFFFF, Ui.BLUE, 16)));
                    t.setPadding(u.dp(14), u.dp(7), u.dp(14), u.dp(7));
                    t.setOnClickListener(v -> { cat = c[0]; drawPlans[0].run(); });
                    LinearLayout.LayoutParams lp = u.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.rightMargin = u.dp(8);
                    tabs.addView(t, lp);
                }
                TextView note = u.tv(s("sample_plans_note"), 12, Ui.MUTED, false); note.setPadding(0, u.dp(4), 0, u.dp(4)); plans.addView(note);
                for (final Models.Plan p : rp.plans(op, circle)) {
                    if (!p.category.equals(cat)) continue;
                    LinearLayout card = u.card(); card.setBackground(u.ripple(u.round(0xFFFFFFFF, 14)));
                    LinearLayout r = u.row();
                    TextView amt = u.tv(Store.rupees(p.amountPaise), 22, Ui.TEXT, true); r.addView(amt, u.lp(u.dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
                    LinearLayout mid = u.col();
                    mid.addView(u.tv(s("validity") + ": " + p.validity, 14, Ui.TEXT, true));
                    mid.addView(u.tv(s("data") + ": " + p.data, 13, Ui.MUTED, false));
                    r.addView(mid, u.weight(1));
                    TextView pick = u.tv(s("select"), 14, Ui.BLUE, true); r.addView(pick);
                    card.addView(r, u.mw());
                    card.setContentDescription(Store.rupees(p.amountPaise));
                    card.setOnClickListener(v -> {
                        number = text(num);
                        if (!number.matches("[6-9]\\d{9}")) { showError(err, s("err_mobile")); num.requestFocus(); return; }
                        Models.Order o = new Models.Order(); o.serviceId = "mobile"; o.operator = op; o.account = number;
                        o.circle = circle; o.plan = p; o.amountPaise = p.amountPaise;
                        go(new ConfirmScreen(o));
                    });
                    plans.addView(card, u.mw(10));
                }
            };
            drawPlans[0].run();
            b.addView(err, b.indexOfChild(num) + 1);
            num.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence a, int x, int y, int z) {}
                public void onTextChanged(CharSequence a, int x, int y, int z) {}
                public void afterTextChanged(Editable e) {
                    number = e.toString(); showError(err, null);
                    if (number.length() == 10 && op == null) {
                        Models.Operator d = rp.detectOperator(number);
                        if (d != null) { op = d; drawOps.run(); drawPlans[0].run(); opHint.setText(s("op_detected")); }
                    }
                }
            });
            cs.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { circle = circles.get(pos); }
                public void onNothingSelected(android.widget.AdapterView<?> p) {}
            });
            return page(s("mobile_recharge"), b, null);
        }
    }

    // ------------------------------------------------------------------ DTH / FASTag / bills
    final class BillScreen extends Screen {
        final Catalog.Service sv; Models.Operator biller; String account = "", amount = ""; Models.Bill bill; boolean fetching;
        BillScreen(Catalog.Service sv) { this.sv = sv; }
        View build() {
            final LinearLayout b = u.col();
            final List<Models.Operator> billers = rp.operators(sv.id);
            int sel = 0;
            if (biller != null) for (int i = 0; i < billers.size(); i++) if (billers.get(i).id.equals(biller.id)) sel = i;
            biller = billers.get(sel);
            b.addView(label(sv.billerLabel()), u.mw());
            final Spinner sp = new Spinner(MainActivity.this);
            List<String> names = new ArrayList<>(); for (Models.Operator o : billers) names.add(o.name);
            sp.setAdapter(new ArrayAdapter<>(MainActivity.this, android.R.layout.simple_spinner_dropdown_item, names));
            sp.setBackground(u.stroke(0xFFFFFFFF, 0xFFC9D2E3, 12)); sp.setMinimumHeight(u.dp(48));
            sp.setSelection(sel);
            b.addView(sp, u.mw());
            final EditText acc = u.edit(sv.accountHint(), sv.accountType(), 24); acc.setText(account);
            b.addView(label(sv.accountHint()), u.mw()); b.addView(acc, u.mw());
            final TextView err = errorText(); b.addView(err, u.mw());
            final EditText amt = u.edit(s("amount_rs"), Ui.T_NUM, 6);
            if (sv.amountEntry) {
                amt.setText(amount);
                b.addView(label(s("amount_rs")), u.mw()); b.addView(amt, u.mw());
                LinearLayout q = u.row(); q.setPadding(0, u.dp(8), 0, 0);
                for (final int a : new int[]{200, 300, 500, 1000}) {
                    TextView c = u.tv("₹" + a, 14, Ui.BLUE, true); c.setBackground(u.ripple(u.stroke(0xFFFFFFFF, Ui.BLUE, 16)));
                    c.setPadding(u.dp(12), u.dp(6), u.dp(12), u.dp(6)); c.setOnClickListener(v -> amt.setText(String.valueOf(a)));
                    LinearLayout.LayoutParams lp = u.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.rightMargin = u.dp(8); q.addView(c, lp);
                }
                b.addView(q, u.mw());
            }
            sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { if (!billers.get(pos).id.equals(biller.id)) { biller = billers.get(pos); bill = null; } }
                public void onNothingSelected(android.widget.AdapterView<?> p) {}
            });
            if (bill != null) {
                LinearLayout bc = u.card();
                bc.addView(u.tv(s("bill_details"), 16, Ui.TEXT, true));
                bc.addView(u.kv(s("customer_name"), bill.customerName, false)); bc.addView(u.kv(s("bill_number"), bill.billNumber, false));
                bc.addView(u.kv(s("due_date"), bill.dueDate, false)); bc.addView(u.divider()); bc.addView(u.kv(s("bill_amount"), Store.rupees(bill.amountPaise), true));
                TextView n = u.tv(s("sample_bill_note"), 12, Ui.MUTED, false); bc.addView(n);
                b.addView(bc, u.mw(14));
            }
            final TextView go = u.button(sv.amountEntry || bill != null ? s("proceed") : (fetching ? s("fetching") : s("fetch_bill")), true);
            b.addView(go, u.mw(18));
            go.setOnClickListener(v -> {
                account = text(acc).toUpperCase(Locale.ROOT); amount = text(amt);
                if (!sv.validAccount(account)) { showError(err, sv.accountError()); return; }
                if (sv.amountEntry) {
                    long a; try { a = Long.parseLong(amount); } catch (Exception e) { a = 0; }
                    if (a < 10 || a > 100000) { showError(err, s("err_amount")); return; }
                    Models.Order o = new Models.Order(); o.serviceId = sv.id; o.operator = biller; o.account = account; o.amountPaise = a * 100;
                    go(new ConfirmScreen(o)); return;
                }
                if (bill != null) {
                    Models.Order o = new Models.Order(); o.serviceId = sv.id; o.operator = biller; o.account = account; o.bill = bill; o.amountPaise = bill.amountPaise;
                    go(new ConfirmScreen(o)); return;
                }
                if (fetching) return;
                fetching = true; go.setText(s("fetching"));
                final BillScreen self = this;
                rp.fetchBill(sv.id, biller, account, r -> { fetching = false; bill = r; if (top() == self) render(); });
            });
            return page(sv.label(), b, null);
        }
    }

    // ------------------------------------------------------------------ confirm payment
    final class ConfirmScreen extends Screen {
        final Models.Order o; boolean useWallet = true;
        ConfirmScreen(Models.Order o) { this.o = o; }
        long walletPart() { return useWallet ? Math.min(store.wallet(), o.amountPaise) : 0; }
        View build() {
            final Catalog.Service sv = Catalog.get(o.serviceId);
            LinearLayout b = u.col();
            LinearLayout head = u.row(); head.setBackground(u.grad(0xFF1A47B8, 0xFF3B6FE0, 16)); head.setPadding(u.dp(14), u.dp(14), u.dp(14), u.dp(14)); head.setElevation(u.dp(3));
            TextView logo = u.tv(o.operator.badge, o.operator.badge.length() > 2 ? 16 : 22, o.operator.color, true); logo.setGravity(Gravity.CENTER);
            logo.setBackground(u.round(0xFFFFFFFF, 14)); head.addView(logo, u.lp(u.dp(58), u.dp(58)));
            LinearLayout hc = u.col(); hc.setPadding(u.dp(14), 0, 0, 0);
            hc.addView(u.tv(o.account, 19, 0xFFFFFFFF, true));
            hc.addView(u.tv(o.operator.name + (o.serviceId.equals("mobile") ? " " + s("prepaid") : " • " + sv.label()), 14, 0xFFFFFFFF, false));
            if (o.circle != null) hc.addView(u.tv(o.circle, 13, 0xFFC9D7FF, false));
            head.addView(hc, u.weight(1));
            b.addView(head, u.mw());
            LinearLayout c = u.card();
            if (o.plan != null) {
                LinearLayout vr = u.row(); vr.setBackground(u.round(0xFFF3F5F9, 10)); vr.setPadding(u.dp(8), u.dp(10), u.dp(8), u.dp(10));
                vr.addView(stat(s("validity"), o.plan.validity), u.weight(1));
                View sep = new View(MainActivity.this); sep.setBackgroundColor(0xFFD5DBE6); vr.addView(sep, u.lp(u.dp(1), u.dp(36)));
                vr.addView(stat(s("data"), o.plan.data), u.weight(1.4f));
                c.addView(vr, u.mw());
            }
            if (o.bill != null) {
                c.addView(u.kv(s("customer_name"), o.bill.customerName, false)); c.addView(u.kv(s("bill_number"), o.bill.billNumber, false));
                c.addView(u.kv(s("due_date"), o.bill.dueDate, false));
            }
            LinearLayout ar = u.row(); ar.setPadding(0, u.dp(12), 0, u.dp(12));
            ar.addView(u.tv(o.plan != null ? s("recharge_amount") : s("amount"), 17, Ui.TEXT, false), u.weight(1));
            ar.addView(u.tv(Store.rupees(o.amountPaise), 26, Ui.TEXT, true));
            c.addView(ar, u.mw());
            if (o.plan != null) { c.addView(u.divider()); TextView ben = u.tv(o.plan.benefits, 13, Ui.MUTED, false); ben.setPadding(0, u.dp(10), 0, u.dp(10)); c.addView(ben); }
            c.addView(u.divider());
            final CheckBox cb = new CheckBox(MainActivity.this); cb.setChecked(useWallet); cb.setText(f("use_wallet", Store.rupees(store.wallet()))); cb.setTextSize(14);
            cb.setOnCheckedChangeListener((x, on) -> { useWallet = on; render(); });
            c.addView(cb, u.mw(6));
            c.addView(u.kv(s("transaction_amount"), Store.rupees(o.amountPaise), false));
            c.addView(u.kv(s("wallet_balance"), "-" + Store.rupees(walletPart()), false));
            c.addView(u.divider());
            c.addView(u.kv(s("payable_amount"), Store.rupees(o.amountPaise - walletPart()), true));
            b.addView(c, u.mw(12));
            b.addView(demoBanner(s("demo_no_money")), u.mw(12));
            LinearLayout foot = u.col();
            final SlideView slide = new SlideView(MainActivity.this); slide.setLabel(s("slide_to_proceed"));
            slide.setListener(() -> pay(o, walletPart(), slide));
            foot.addView(slide, u.mw());
            return page(s("confirm_payment"), b, foot);
        }
        LinearLayout stat(String k, String v) {
            LinearLayout l = u.col(); l.setGravity(Gravity.CENTER);
            TextView a = u.tv(k, 13, Ui.MUTED, false); a.setGravity(Gravity.CENTER); l.addView(a);
            TextView bb = u.tv(v, 15, Ui.TEXT, true); bb.setGravity(Gravity.CENTER); l.addView(bb);
            return l;
        }
    }

    // ------------------------------------------------------------------ payment flow
    void pay(final Models.Order o, final long wallet, final SlideView slide) {
        final long payable = o.amountPaise - wallet;
        final String orderId = store.newId("RR");
        if (payable <= 0) { finishOrder(o, orderId, wallet, 0, s("wallet"), "WALLET-" + orderId); return; }
        final Catalog.Service sv = Catalog.get(o.serviceId);
        Services.payment().pay(this, new Models.PaymentRequest(orderId, payable, sv.label() + " • " + o.account), r -> {
            if (r.status == Models.PaymentResult.SUCCESS) finishOrder(o, orderId, wallet, payable, r.appName, r.reference);
            else { if (top() instanceof DemoChooserScreen) back(); toast(s("payment_cancelled")); if (slide != null) slide.reset(); }
        });
    }

    void finishOrder(final Models.Order o, final String orderId, final long wallet, final long upi, final String app, final String payRef) {
        rp.fulfil(o, payRef, rr -> {
            Catalog.Service sv = Catalog.get(o.serviceId);
            long usedWallet = Math.min(wallet, store.wallet());
            store.addWallet(-usedWallet);
            Store.Txn t = new Store.Txn();
            t.id = orderId; t.type = sv.group.equals("R") ? "RECHARGE" : "BILL";
            t.title = o.serviceId.equals("mobile") ? o.operator.name + " " + s("prepaid") : sv.labelEn + " • " + o.operator.name;
            t.account = o.account; t.operator = o.operator.name; t.app = app; t.status = rr.success ? "SUCCESS" : "FAILED";
            t.amount = o.amountPaise; t.wallet = usedWallet; t.upi = upi; t.time = System.currentTimeMillis(); t.ref = payRef + " / " + rr.operatorRef;
            t.note = o.plan != null ? o.plan.validity + ", " + o.plan.data : (o.bill != null ? o.bill.billNumber : "");
            store.add(t);
            long cash = 0;
            if (rr.success && t.type.equals("RECHARGE")) {
                cash = Math.max(100, o.amountPaise / 100); // 1% demo cashback, at least ₹1
                cash = (cash / 100) * 100;
                store.addCashback(cash);
                Store.Txn c = new Store.Txn(); c.id = store.newId("CB"); c.type = "CASHBACK"; c.title = s("cash_back"); c.account = o.account;
                c.operator = ""; c.app = s("wallet"); c.status = "SUCCESS"; c.amount = cash; c.wallet = 0; c.upi = 0; c.time = System.currentTimeMillis() + 1; c.ref = orderId; c.note = "1%";
                store.add(c);
            }
            resetTo(new HomeScreen());
            go(new SuccessScreen(t, cash));
        });
    }

    @Override public void showDemoUpiChooser(Models.PaymentRequest req, Models.Callback<String> picked) {
        go(new DemoChooserScreen(req, picked));
    }

    /** DEMO: simulated "Open with" sheet. No UPI intent is created; no money moves. */
    final class DemoChooserScreen extends Screen {
        final Models.PaymentRequest req; final Models.Callback<String> picked; String chosen; boolean answered;
        DemoChooserScreen(Models.PaymentRequest req, Models.Callback<String> picked) { this.req = req; this.picked = picked; }
        View build() {
            LinearLayout b = u.col();
            b.addView(demoBanner(s("demo_no_money")), u.mw());
            LinearLayout c = u.card(); c.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView t1 = u.tv(s("complete_payment"), 19, Ui.TEXT, true); t1.setGravity(Gravity.CENTER); c.addView(t1, u.mw());
            TextView amt = u.tv(Store.rupees(req.amountPaise), 32, Ui.TEXT, true); amt.setGravity(Gravity.CENTER); c.addView(amt, u.mw(6));
            TextView pur = u.tv(req.purpose, 14, Ui.MUTED, false); pur.setGravity(Gravity.CENTER); c.addView(pur, u.mw());
            b.addView(c, u.mw(12));
            if (chosen == null) {
                TextView info = u.tv(s("upi_pin_info"), 14, Ui.TEXT, false); info.setPadding(u.dp(4), u.dp(12), u.dp(4), 0); b.addView(info);
                LinearLayout sheet = u.card(); sheet.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView ow = u.tv(s("open_with_sim"), 17, Ui.TEXT, true); ow.setGravity(Gravity.CENTER); sheet.addView(ow, u.mw());
                LinearLayout apps = u.row(); apps.setPadding(0, u.dp(12), 0, u.dp(4));
                String[][] list = {{"BHIM", "B", "#F47B20"}, {"PhonePe", "Pe", "#5F259F"}, {"GPay", "G", "#1A73E8"}, {"Paytm", "P", "#00B9F1"}};
                for (final String[] a : list) {
                    LinearLayout it = u.col(); it.setGravity(Gravity.CENTER); it.setPadding(u.dp(2), u.dp(8), u.dp(2), u.dp(8)); it.setBackground(u.ripple(null));
                    it.addView(u.badge(a[1], android.graphics.Color.parseColor(a[2]), 48));
                    TextView l = u.tv(a[0], 13, Ui.TEXT, false); l.setPadding(0, u.dp(6), 0, 0); it.addView(l);
                    it.setContentDescription(a[0]); it.setClickable(true);
                    it.setOnClickListener(v -> { chosen = a[0]; answered = true; render(); picked.onResult(a[0]); });
                    apps.addView(it, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                }
                sheet.addView(apps, u.mw());
                TextView n = u.tv(s("names_note"), 11, Ui.MUTED, false); n.setGravity(Gravity.CENTER); sheet.addView(n, u.mw());
                b.addView(sheet, u.mw(12));
                TextView cancel = u.button(s("cancel_payment"), false); cancel.setOnClickListener(v -> onBackPressed());
                b.addView(cancel, u.mw(16));
            } else {
                LinearLayout w = u.col(); w.setGravity(Gravity.CENTER_HORIZONTAL); w.setPadding(0, u.dp(28), 0, 0);
                ProgressBar pb = new ProgressBar(MainActivity.this); w.addView(pb);
                TextView m = u.tv(f("waiting_for", chosen), 16, Ui.TEXT, true); m.setGravity(Gravity.CENTER); m.setPadding(0, u.dp(14), 0, 0); w.addView(m);
                TextView m2 = u.tv(s("demo_simulating"), 14, Ui.MUTED, false); m2.setGravity(Gravity.CENTER); w.addView(m2);
                b.addView(w, u.mw());
            }
            return page(s("complete_payment"), b, null);
        }
        @Override boolean onBack() {
            if (chosen != null) return true; // processing: wait
            if (!answered) { answered = true; picked.onResult(null); }
            return true;
        }
    }

    final class SuccessScreen extends Screen {
        final Store.Txn t; final long cash;
        SuccessScreen(Store.Txn t, long cash) { this.t = t; this.cash = cash; }
        View build() {
            LinearLayout b = u.col(); b.setGravity(Gravity.CENTER_HORIZONTAL);
            boolean ok = "SUCCESS".equals(t.status);
            TextView tick = u.tv(ok ? "✓" : "!", 52, 0xFFFFFFFF, true); tick.setGravity(Gravity.CENTER); tick.setBackground(u.oval(ok ? Ui.GREEN : Ui.RED));
            LinearLayout.LayoutParams tp = u.lp(u.dp(96), u.dp(96)); tp.topMargin = u.dp(10); b.addView(tick, tp);
            String title = !ok ? s("failed") : t.type.equals("RECHARGE") ? s("recharge_success") : t.type.equals("ADD_MONEY") ? s("money_added") : s("payment_success");
            TextView h1 = u.tv(title, 23, ok ? Ui.GREEN : Ui.RED, true); h1.setGravity(Gravity.CENTER); h1.setPadding(0, u.dp(14), 0, 0); b.addView(h1, u.mw());
            TextView amt = u.tv(Store.rupees(t.amount), 34, Ui.TEXT, true); amt.setGravity(Gravity.CENTER); b.addView(amt, u.mw(4));
            LinearLayout c = u.card();
            if (!t.type.equals("ADD_MONEY")) { c.addView(u.kv(s("number_account"), t.account, true)); c.addView(u.kv(s("operator"), t.operator, false)); }
            if (t.note != null && !t.note.isEmpty() && !t.type.equals("ADD_MONEY")) c.addView(u.kv(s("details"), t.note, false));
            c.addView(u.kv(s("txn_id"), t.id, false));
            if (t.wallet > 0) c.addView(u.kv(s("paid_wallet"), Store.rupees(t.wallet), false));
            if (t.upi > 0) c.addView(u.kv(s("paid_upi_demo"), Store.rupees(t.upi) + " • " + t.app, false));
            c.addView(u.kv(s("date_time"), fmtTime(t.time), false));
            b.addView(c, u.mw(16));
            if (cash > 0) { TextView cb = u.tv("🎁 " + f("cashback_added", Store.rupees(cash)), 15, Ui.GREEN, true); cb.setGravity(Gravity.CENTER); b.addView(cb, u.mw(12)); }
            b.addView(demoBanner(s("demo_success_note")), u.mw(12));
            LinearLayout foot = u.row();
            TextView rep = u.button(s("reports"), false); rep.setOnClickListener(v -> { home(); go(new ReportsScreen()); });
            TextView done = u.button(s("done"), true); done.setOnClickListener(v -> home());
            foot.addView(rep, tileLp(5)); foot.addView(done, tileLp(5));
            return page(title, b, foot);
        }
        @Override boolean onBack() { home(); return true; }
    }

    // ------------------------------------------------------------------ add money / cashback / reports
    final class AddMoneyScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            LinearLayout c = u.card(); c.addView(u.tv(s("wallet_balance"), 14, Ui.MUTED, false)); c.addView(u.tv(Store.rupees(store.wallet()), 28, Ui.TEXT, true));
            b.addView(c, u.mw());
            final EditText amt = u.edit(s("amount_rs"), Ui.T_NUM, 5);
            b.addView(label(s("amount_rs")), u.mw()); b.addView(amt, u.mw());
            LinearLayout q = u.row(); q.setPadding(0, u.dp(8), 0, 0);
            for (final int a : new int[]{100, 200, 500, 1000}) {
                TextView ch = u.tv("+₹" + a, 14, Ui.BLUE, true); ch.setBackground(u.ripple(u.stroke(0xFFFFFFFF, Ui.BLUE, 16)));
                ch.setPadding(u.dp(12), u.dp(6), u.dp(12), u.dp(6)); ch.setOnClickListener(v -> amt.setText(String.valueOf(a)));
                LinearLayout.LayoutParams lp = u.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.rightMargin = u.dp(8); q.addView(ch, lp);
            }
            b.addView(q, u.mw());
            final TextView err = errorText(); b.addView(err, u.mw());
            b.addView(demoBanner(s("demo_wallet_note")), u.mw(14));
            TextView go = u.button(s("add_money"), true); b.addView(go, u.mw(16));
            go.setOnClickListener(v -> {
                long a; try { a = Long.parseLong(text(amt)); } catch (Exception e) { a = 0; }
                if (a < 10 || a > 10000) { showError(err, s("err_add_amount")); return; }
                final long paise = a * 100; final String id = store.newId("AM");
                Services.payment().pay(MainActivity.this, new Models.PaymentRequest(id, paise, s("add_money")), r -> {
                    if (r.status != Models.PaymentResult.SUCCESS) { if (top() instanceof DemoChooserScreen) back(); toast(s("payment_cancelled")); return; }
                    store.addWallet(paise);
                    Store.Txn t = new Store.Txn(); t.id = id; t.type = "ADD_MONEY"; t.title = s("add_money"); t.account = auth.mobile(); t.operator = "";
                    t.app = r.appName; t.status = "SUCCESS"; t.amount = paise; t.wallet = 0; t.upi = paise; t.time = System.currentTimeMillis(); t.ref = r.reference; t.note = "";
                    store.add(t);
                    resetTo(new HomeScreen()); go(new SuccessScreen(t, 0));
                });
            });
            return page(s("add_money"), b, null);
        }
    }

    final class CashbackScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            LinearLayout c = u.card(); c.setBackground(u.grad(0xFF1E9E5A, 0xFF4CC38A, 16));
            c.addView(u.tv(s("cashback_earned"), 14, 0xFFE8FFF1, false)); c.addView(u.tv(Store.rupees(store.cashback()), 30, 0xFFFFFFFF, true));
            c.addView(u.tv(s("cashback_rule"), 13, 0xFFE8FFF1, false));
            b.addView(c, u.mw());
            int n = 0;
            for (Store.Txn t : store.all()) if (t.type.equals("CASHBACK")) { b.addView(txnRow(t), u.mw(10)); n++; }
            if (n == 0) { TextView e = u.tv(s("no_cashback"), 15, Ui.MUTED, false); e.setGravity(Gravity.CENTER); e.setPadding(0, u.dp(24), 0, 0); b.addView(e, u.mw()); }
            return page(s("cash_back"), b, null);
        }
    }

    View txnRow(final Store.Txn t) {
        LinearLayout r = u.row(); r.setBackground(u.ripple(u.round(0xFFFFFFFF, 14))); r.setPadding(u.dp(12), u.dp(12), u.dp(12), u.dp(12)); r.setElevation(u.dp(1));
        String em = t.type.equals("RECHARGE") ? "📱" : t.type.equals("BILL") ? "🧾" : t.type.equals("CASHBACK") ? "🎁" : "👛";
        r.addView(u.icon(em, Ui.BLUE, 42));
        LinearLayout m = u.col(); m.setPadding(u.dp(12), 0, u.dp(8), 0);
        TextView tt = u.tv(t.title, 15, Ui.TEXT, true); tt.setMaxLines(1); m.addView(tt);
        if (!t.type.equals("ADD_MONEY") && !t.type.equals("CASHBACK")) m.addView(u.tv(t.account, 13, Ui.MUTED, false));
        m.addView(u.tv(fmtTime(t.time), 12, Ui.MUTED, false));
        r.addView(m, u.weight(1));
        LinearLayout rr = u.col(); rr.setGravity(Gravity.END);
        boolean credit = t.type.equals("ADD_MONEY") || t.type.equals("CASHBACK");
        TextView a = u.tv((credit ? "+" : "") + Store.rupees(t.amount), 16, credit ? Ui.GREEN : Ui.TEXT, true); a.setGravity(Gravity.END); rr.addView(a);
        TextView st = u.tv("SUCCESS".equals(t.status) ? s("success_demo") : s("failed"), 12, "SUCCESS".equals(t.status) ? Ui.GREEN : Ui.RED, false); st.setGravity(Gravity.END); rr.addView(st);
        r.addView(rr);
        r.setOnClickListener(v -> new AlertDialog.Builder(MainActivity.this).setTitle(t.title).setMessage(
                s("txn_id") + ": " + t.id + "\n" + (t.type.equals("ADD_MONEY") || t.type.equals("CASHBACK") ? "" : s("number_account") + ": " + t.account + "\n")
                        + s("amount") + ": " + Store.rupees(t.amount) + "\n"
                        + (t.wallet > 0 ? s("paid_wallet") + ": " + Store.rupees(t.wallet) + "\n" : "")
                        + (t.upi > 0 ? s("paid_upi_demo") + ": " + Store.rupees(t.upi) + " (" + t.app + ")\n" : "")
                        + (t.note != null && !t.note.isEmpty() ? s("details") + ": " + t.note + "\n" : "")
                        + s("reference") + ": " + t.ref + "\n" + s("date_time") + ": " + fmtTime(t.time) + "\n\n" + s("demo_success_note"))
                .setPositiveButton(s("close"), null).show());
        return r;
    }

    final class ReportsScreen extends Screen {
        String filter = "ALL";
        View build() {
            LinearLayout b = u.col();
            List<Store.Txn> all = store.all();
            long spent = 0; int count = 0;
            for (Store.Txn t : all) if ((t.type.equals("RECHARGE") || t.type.equals("BILL")) && "SUCCESS".equals(t.status)) { spent += t.amount; count++; }
            LinearLayout sum = u.card(); LinearLayout sr = u.row();
            LinearLayout a = u.col(); a.addView(u.tv(s("total_paid"), 13, Ui.MUTED, false)); a.addView(u.tv(Store.rupees(spent), 22, Ui.TEXT, true)); sr.addView(a, u.weight(1));
            LinearLayout bb = u.col(); bb.addView(u.tv(s("transactions"), 13, Ui.MUTED, false)); bb.addView(u.tv(String.valueOf(count), 22, Ui.TEXT, true)); sr.addView(bb, u.weight(1));
            sum.addView(sr, u.mw()); b.addView(sum, u.mw());
            HorizontalScrollView hs = new HorizontalScrollView(MainActivity.this); hs.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = u.row(); chips.setPadding(0, u.dp(12), 0, u.dp(4));
            for (final String[] fch : new String[][]{{"ALL", s("all")}, {"RECHARGE", s("recharge")}, {"BILL", s("bills")}, {"WALLET", s("wallet")}}) {
                TextView ch = u.tv(fch[1], 14, filter.equals(fch[0]) ? 0xFFFFFFFF : Ui.BLUE, true);
                ch.setBackground(u.ripple(filter.equals(fch[0]) ? u.round(Ui.BLUE, 16) : u.stroke(0xFFFFFFFF, Ui.BLUE, 16)));
                ch.setPadding(u.dp(14), u.dp(7), u.dp(14), u.dp(7)); ch.setOnClickListener(v -> { filter = fch[0]; render(); });
                LinearLayout.LayoutParams lp = u.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.rightMargin = u.dp(8); chips.addView(ch, lp);
            }
            hs.addView(chips); b.addView(hs, u.mw());
            int shown = 0;
            for (Store.Txn t : all) {
                boolean ok = filter.equals("ALL") || t.type.equals(filter) || (filter.equals("WALLET") && (t.type.equals("ADD_MONEY") || t.type.equals("CASHBACK")));
                if (!ok) continue;
                b.addView(txnRow(t), u.mw(10)); shown++;
            }
            if (shown == 0) { TextView e = u.tv(s("no_txns"), 15, Ui.MUTED, false); e.setGravity(Gravity.CENTER); e.setPadding(0, u.dp(28), 0, 0); b.addView(e, u.mw()); }
            return page(s("reports"), b, null);
        }
    }

    // ------------------------------------------------------------------ support / about
    void openWhatsApp() { open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91" + SUPPORT_PHONE + "?text=" + Uri.encode("Hi, I need help with Rang Recharge")))); }
    void open(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException e) { toast(s("no_app")); } }

    final class SupportScreen extends Screen {
        View build() {
            LinearLayout b = u.col(); b.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView art = u.tv("🎧", 64, Ui.TEXT, false); art.setGravity(Gravity.CENTER); art.setBackground(u.oval(0xFFE3ECFF));
            LinearLayout.LayoutParams ap = u.lp(u.dp(130), u.dp(130)); ap.topMargin = u.dp(6); b.addView(art, ap);
            TextView h1 = u.tv(s("connect_with_us"), 22, Ui.TEXT, true); h1.setGravity(Gravity.CENTER); h1.setPadding(0, u.dp(12), 0, u.dp(4)); b.addView(h1, u.mw());
            TextView d = u.tv(s("support_d"), 14, Ui.MUTED, false); d.setGravity(Gravity.CENTER); b.addView(d, u.mw());
            b.addView(supportBtn("📞", s("talk_to_us"), "+91 " + SUPPORT_PHONE, 0xFF1E5BD8, () -> open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + SUPPORT_PHONE)))), u.mw(18));
            b.addView(supportBtn("💬", s("whatsapp_support"), "wa.me/91" + SUPPORT_PHONE, 0xFF1EA35A, MainActivity.this::openWhatsApp), u.mw(12));
            b.addView(supportBtn("✉️", s("email_us"), SUPPORT_EMAIL, 0xFFD93A3A, () -> {
                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + SUPPORT_EMAIL));
                i.putExtra(Intent.EXTRA_SUBJECT, "Rang Recharge support"); open(i);
            }), u.mw(12));
            return page(s("help_support"), b, null);
        }
    }
    LinearLayout supportBtn(String emoji, String title, String sub, int color, final Runnable r) {
        LinearLayout row = u.row(); row.setBackground(u.ripple(u.stroke(0xFFFFFFFF, 0xFFD5DEEE, 16))); row.setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12)); row.setElevation(u.dp(2));
        row.addView(u.icon(emoji, color, 48));
        LinearLayout c = u.col(); c.setPadding(u.dp(14), 0, 0, 0);
        c.addView(u.tv(title, 18, Ui.TEXT, true)); c.addView(u.tv(sub, 13, Ui.MUTED, false));
        row.addView(c, u.weight(1)); row.addView(u.tv("›", 24, Ui.MUTED, false));
        row.setContentDescription(title); row.setClickable(true); row.setOnClickListener(v -> r.run());
        return row;
    }

    final class AboutScreen extends Screen {
        View build() {
            LinearLayout b = u.col();
            b.addView(demoBanner(s("demo_short")), u.mw());
            LinearLayout c = u.card();
            c.addView(u.tv("Rang Recharge v1.0", 18, Ui.TEXT, true));
            TextView t = u.tv(s("about_text"), 14, Ui.TEXT, false); t.setPadding(0, u.dp(8), 0, 0); t.setLineSpacing(0, 1.15f); c.addView(t);
            b.addView(c, u.mw(12));
            return page(s("about"), b, null);
        }
    }
}
