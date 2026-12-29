package com.playrang.recharge.core;

import com.playrang.recharge.demo.DemoPaymentGateway;
import com.playrang.recharge.demo.DemoRechargeProvider;

/** The one place that decides which provider and gateway the app uses. Swap the demo ones here. */
public final class Services {
    private Services() {}
    private static RechargeProvider recharge;
    private static PaymentGateway payment;

    public static synchronized RechargeProvider recharge() {
        if (recharge == null) recharge = new DemoRechargeProvider();
        return recharge;
    }
    public static synchronized PaymentGateway payment() {
        if (payment == null) payment = new DemoPaymentGateway();
        return payment;
    }
    /** For tests or a future live build. */
    public static synchronized void install(RechargeProvider r, PaymentGateway p) { recharge = r; payment = p; }
}
