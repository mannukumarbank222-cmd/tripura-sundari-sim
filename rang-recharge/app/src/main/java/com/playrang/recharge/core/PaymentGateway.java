package com.playrang.recharge.core;

import android.app.Activity;

/**
 * Collects money for an order. Today only {@link com.playrang.recharge.demo.DemoPaymentGateway}
 * exists: it shows a simulated UPI app chooser and never collects money.
 *
 * A real gateway (e.g. Razorpay or Cashfree UPI Intent) would: create the order on your server,
 * open the gateway SDK / UPI intent from {@code activity}, let the customer type the UPI PIN
 * inside their own UPI app (never in this app), then VERIFY the payment status on your server
 * before calling {@code cb} with SUCCESS.
 */
public interface PaymentGateway {
    boolean isDemo();
    void pay(Activity activity, Models.PaymentRequest request, Models.Callback<Models.PaymentResult> cb);
}
