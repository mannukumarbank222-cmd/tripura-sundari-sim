package com.playrang.recharge.core;

import java.util.ArrayList;
import java.util.List;

/** Plain data classes shared by the UI, the providers and the payment gateways. Money is always in paise. */
public final class Models {
    private Models() {}

    public static final class Operator {
        public final String id, name, badge; public final int color;
        public Operator(String id, String name, String badge, int color) { this.id = id; this.name = name; this.badge = badge; this.color = color; }
    }

    public static final class Plan {
        public final long amountPaise; public final String validity, data, calls, benefits, category;
        public Plan(long amountPaise, String validity, String data, String calls, String benefits, String category) {
            this.amountPaise = amountPaise; this.validity = validity; this.data = data; this.calls = calls; this.benefits = benefits; this.category = category;
        }
    }

    public static final class Bill {
        public final String customerName, billNumber, dueDate; public final long amountPaise;
        public Bill(String customerName, String billNumber, String dueDate, long amountPaise) { this.customerName = customerName; this.billNumber = billNumber; this.dueDate = dueDate; this.amountPaise = amountPaise; }
    }

    /** What the user is paying for: a recharge or a bill. */
    public static final class Order {
        public String serviceId;      // e.g. "mobile", "dth", "electricity"
        public Operator operator;
        public String account;        // mobile number, subscriber ID, consumer number, vehicle number...
        public String circle;         // telecom circle (mobile only)
        public Plan plan;             // mobile prepaid only
        public Bill bill;             // bill payments only
        public long amountPaise;
        public final List<String[]> extraRows = new ArrayList<>(); // label/value pairs to show on confirm
    }

    public static final class PaymentRequest {
        public final String orderId; public final long amountPaise; public final String purpose;
        public PaymentRequest(String orderId, long amountPaise, String purpose) { this.orderId = orderId; this.amountPaise = amountPaise; this.purpose = purpose; }
    }

    public static final class PaymentResult {
        public static final int SUCCESS = 1, CANCELLED = 2, FAILED = 3;
        public final int status; public final String reference, appName, message;
        public PaymentResult(int status, String reference, String appName, String message) { this.status = status; this.reference = reference; this.appName = appName; this.message = message; }
    }

    public static final class RechargeResult {
        public final boolean success; public final String operatorRef, message;
        public RechargeResult(boolean success, String operatorRef, String message) { this.success = success; this.operatorRef = operatorRef; this.message = message; }
    }

    public interface Callback<T> { void onResult(T result); }
}
