package com.playrang.recharge.core;

import java.util.List;

/**
 * Source of operators, plans and bills, and the place a paid order is fulfilled.
 * Today only {@link com.playrang.recharge.demo.DemoRechargeProvider} exists.
 * To go live, implement this against a licensed recharge / BBPS aggregator API
 * (calls must go through YOUR server, never with API keys inside the app) and
 * return it from {@link Services#recharge()}.
 */
public interface RechargeProvider {
    boolean isDemo();
    List<Models.Operator> operators(String serviceId);
    /** Best guess of the operator for a mobile number, or null. */
    Models.Operator detectOperator(String mobile);
    List<String> circles();
    List<Models.Plan> plans(Models.Operator operator, String circle);
    /** Fetch a due bill (BBPS-style services). Asynchronous. */
    void fetchBill(String serviceId, Models.Operator biller, String account, Models.Callback<Models.Bill> cb);
    /** Called only after the payment succeeded. Asynchronous. */
    void fulfil(Models.Order order, String paymentRef, Models.Callback<Models.RechargeResult> cb);
}
