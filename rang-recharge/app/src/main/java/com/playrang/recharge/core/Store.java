package com.playrang.recharge.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Demo wallet, cashback and transaction history, kept in app-private storage. */
public final class Store {
    public static final long START_DEMO_WALLET = 2500; // ₹25.00 of pretend money
    private final SharedPreferences sp;
    public Store(Context c) { sp = c.getSharedPreferences("data", Context.MODE_PRIVATE); }

    public static final class Txn {
        public String id, type, title, account, operator, app, status, note, ref; public long amount, wallet, upi, time;
        JSONObject json() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id).put("type", type).put("title", title).put("account", account).put("operator", operator)
             .put("app", app).put("status", status).put("note", note).put("ref", ref)
             .put("amount", amount).put("wallet", wallet).put("upi", upi).put("time", time);
            return o;
        }
        static Txn from(JSONObject o) {
            Txn t = new Txn(); t.id = o.optString("id"); t.type = o.optString("type"); t.title = o.optString("title");
            t.account = o.optString("account"); t.operator = o.optString("operator"); t.app = o.optString("app");
            t.status = o.optString("status"); t.note = o.optString("note"); t.ref = o.optString("ref");
            t.amount = o.optLong("amount"); t.wallet = o.optLong("wallet"); t.upi = o.optLong("upi"); t.time = o.optLong("time");
            return t;
        }
    }

    public long wallet() { return sp.getLong("wallet", START_DEMO_WALLET); }
    public long cashback() { return sp.getLong("cashback", 0); }
    public void addWallet(long paise) { sp.edit().putLong("wallet", Math.max(0, wallet() + paise)).commit(); }
    public void addCashback(long paise) { sp.edit().putLong("cashback", cashback() + paise).commit(); addWallet(paise); }

    public synchronized void add(Txn t) {
        try {
            JSONArray a = new JSONArray(sp.getString("txns", "[]"));
            JSONArray n = new JSONArray(); n.put(t.json());
            for (int i = 0; i < a.length() && i < 299; i++) n.put(a.get(i));
            sp.edit().putString("txns", n.toString()).commit();
        } catch (Exception ignored) { }
    }
    public synchronized List<Txn> all() {
        List<Txn> out = new ArrayList<>();
        try { JSONArray a = new JSONArray(sp.getString("txns", "[]")); for (int i = 0; i < a.length(); i++) out.add(Txn.from(a.getJSONObject(i))); }
        catch (Exception ignored) { }
        return out;
    }
    public String newId(String prefix) {
        long n = sp.getLong("seq", 1000) + 1; sp.edit().putLong("seq", n).commit();
        return prefix + (System.currentTimeMillis() / 1000 % 100000000L) + n;
    }
    public void wipe() { sp.edit().clear().commit(); }

    public static String rupees(long paise) {
        long r = paise / 100, p = Math.abs(paise % 100);
        String s = (paise < 0 && r == 0 ? "-" : "") + "₹" + groupIndian(r);
        return p == 0 ? s : s + String.format(".%02d", p);
    }
    static String groupIndian(long v) {
        boolean neg = v < 0; String s = Long.toString(Math.abs(v));
        if (s.length() > 3) {
            String last = s.substring(s.length() - 3), rest = s.substring(0, s.length() - 3);
            StringBuilder b = new StringBuilder();
            while (rest.length() > 2) { b.insert(0, "," + rest.substring(rest.length() - 2)); rest = rest.substring(0, rest.length() - 2); }
            s = rest + b + "," + last;
        }
        return neg ? "-" + s : s;
    }
}
