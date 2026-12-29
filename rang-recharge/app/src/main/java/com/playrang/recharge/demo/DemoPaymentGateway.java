package com.playrang.recharge.demo;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import com.playrang.recharge.core.Models;
import com.playrang.recharge.core.PaymentGateway;

/**
 * DEMO ONLY. Never builds a UPI intent and never collects money. It asks the host
 * screen to show a simulated UPI app chooser, then reports a fake success.
 */
public final class DemoPaymentGateway implements PaymentGateway {
    /** Implemented by the activity that can draw the simulated chooser. */
    public interface Ui { void showDemoUpiChooser(Models.PaymentRequest req, Models.Callback<String> picked); }

    @Override public boolean isDemo() { return true; }

    @Override public void pay(Activity activity, final Models.PaymentRequest req, final Models.Callback<Models.PaymentResult> cb) {
        if (!(activity instanceof Ui)) { cb.onResult(new Models.PaymentResult(Models.PaymentResult.FAILED, null, null, "No demo UI")); return; }
        ((Ui) activity).showDemoUpiChooser(req, new Models.Callback<String>() {
            @Override public void onResult(final String app) {
                if (app == null) { cb.onResult(new Models.PaymentResult(Models.PaymentResult.CANCELLED, null, null, "Cancelled")); return; }
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { public void run() {
                    cb.onResult(new Models.PaymentResult(Models.PaymentResult.SUCCESS, "DEMOUPI" + (System.currentTimeMillis() % 100000000L), app, "Demo: no money was deducted."));
                } }, 1500);
            }
        });
    }
}
