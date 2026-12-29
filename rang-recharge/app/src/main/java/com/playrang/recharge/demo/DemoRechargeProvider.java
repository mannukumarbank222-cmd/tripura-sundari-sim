package com.playrang.recharge.demo;

import android.os.Handler;
import android.os.Looper;
import com.playrang.recharge.core.Models;
import com.playrang.recharge.core.RechargeProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Offline sample data. Nothing here talks to an operator; plans and bills are examples only. */
public final class DemoRechargeProvider implements RechargeProvider {
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public boolean isDemo() { return true; }

    private static Models.Operator op(String id, String name, String badge, int color) { return new Models.Operator(id, name, badge, color); }

    @Override public List<Models.Operator> operators(String s) {
        switch (s) {
            case "mobile": case "postpaid":
                return Arrays.asList(op("jio", "Jio", "Jio", 0xFF0A3D91), op("airtel", "Airtel", "A", 0xFFD7141A),
                        op("vi", "Vi", "Vi", 0xFFE21B3C), op("bsnl", "BSNL", "B", 0xFF1A73B8));
            case "dth":
                return Arrays.asList(op("tataplay", "Tata Play", "TP", 0xFF4B2C82), op("airteldth", "Airtel Digital TV", "A", 0xFFD7141A),
                        op("dishtv", "Dish TV", "D", 0xFFE5671E), op("sundirect", "Sun Direct", "S", 0xFFF29A00), op("d2h", "d2h", "d2h", 0xFF6A1B9A));
            case "fastag":
                return Arrays.asList(op("sbi_ft", "SBI FASTag", "S", 0xFF1E5BD8), op("icici_ft", "ICICI Bank FASTag", "I", 0xFFB5432A),
                        op("hdfc_ft", "HDFC Bank FASTag", "H", 0xFF1F4E9C), op("airtel_ft", "Airtel Payments Bank FASTag", "A", 0xFFD7141A));
            case "electricity":
                return Arrays.asList(op("nbpdcl", "North Bihar Power Distribution (NBPDCL)", "N", 0xFF00897B),
                        op("sbpdcl", "South Bihar Power Distribution (SBPDCL)", "S", 0xFF00796B), op("jbvnl", "Jharkhand Bijli Vitran (JBVNL)", "J", 0xFF2E7D32));
            case "creditcard":
                return Arrays.asList(op("cc_any", "Any bank credit card (demo)", "CC", 0xFF37474F));
            default:
                List<Models.Operator> l = new ArrayList<>();
                l.add(op(s + "_1", "Sample Biller A (demo)", "A", 0xFF5C6BC0));
                l.add(op(s + "_2", "Sample Biller B (demo)", "B", 0xFF26A69A));
                return l;
        }
    }

    @Override public Models.Operator detectOperator(String m) {
        if (m == null || m.length() < 1) return null;
        List<Models.Operator> ops = operators("mobile");
        switch (m.charAt(0)) { case '9': return ops.get(0); case '8': return ops.get(1); case '7': return ops.get(2); case '6': return ops.get(3); default: return null; }
    }

    @Override public List<String> circles() {
        return Arrays.asList("Bihar & Jharkhand", "Andhra Pradesh", "Assam", "Delhi NCR", "Gujarat", "Haryana", "Himachal Pradesh",
                "Jammu & Kashmir", "Karnataka", "Kerala", "Kolkata", "Madhya Pradesh", "Maharashtra", "Mumbai", "North East",
                "Odisha", "Punjab", "Rajasthan", "Tamil Nadu", "UP East", "UP West", "West Bengal");
    }

    private static Models.Plan p(long rs, String v, String d, String c, String b, String cat) { return new Models.Plan(rs * 100, v, d, c, b, cat); }

    @Override public List<Models.Plan> plans(Models.Operator o, String circle) {
        String n = o == null ? "" : o.name;
        List<Models.Plan> l = new ArrayList<>();
        l.add(p(199, "28 days", "1.5GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "popular"));
        l.add(p(249, "28 days", "1GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "popular"));
        l.add(p(299, "28 days", "2GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "popular"));
        l.add(p(349, "28 days", "Unlimited 5G + 2GB/day", "Unlimited", n + " sample plan: Unlimited 5G where available + 2GB/day, unlimited calls, 100 SMS/day. Example benefits only.", "popular"));
        l.add(p(449, "28 days", "3GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "popular"));
        l.add(p(666, "84 days", "1.5GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "long"));
        l.add(p(899, "90 days", "2GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day.", "long"));
        l.add(p(3599, "365 days", "2.5GB/day", "Unlimited", n + " sample plan: Unlimited calls, 100 SMS/day for a year.", "long"));
        l.add(p(19, "1 day", "1GB", "-", "Data add-on (needs an active plan).", "data"));
        l.add(p(29, "2 days", "2GB", "-", "Data add-on (needs an active plan).", "data"));
        l.add(p(69, "7 days", "6GB", "-", "Data add-on (needs an active plan).", "data"));
        return l;
    }

    @Override public void fetchBill(String serviceId, Models.Operator biller, String account, final Models.Callback<Models.Bill> cb) {
        int h = Math.abs((serviceId + account).hashCode());
        final Models.Bill b = new Models.Bill("Demo Customer", "BL" + (100000 + h % 900000),
                new java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH).format(new java.util.Date(System.currentTimeMillis() + 9L * 86400000L)),
                (150 + h % 1850) * 100L);
        main.postDelayed(new Runnable() { public void run() { cb.onResult(b); } }, 900);
    }

    @Override public void fulfil(Models.Order order, String paymentRef, final Models.Callback<Models.RechargeResult> cb) {
        final String ref = "DEMOOP" + (System.currentTimeMillis() % 10000000L);
        main.postDelayed(new Runnable() { public void run() { cb.onResult(new Models.RechargeResult(true, ref, "Demo: no real recharge was sent to the operator.")); } }, 900);
    }
}
