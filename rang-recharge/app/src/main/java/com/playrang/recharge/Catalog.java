package com.playrang.recharge;

import com.playrang.recharge.ui.Ui;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** The services shown in the grid. Icons are emoji / drawn badges, never brand logos. */
final class Catalog {
    static final class Service {
        final String id, emoji, labelEn, labelHi, group; final int color; final boolean amountEntry;
        Service(String id, String emoji, String en, String hi, String group, int color, boolean amountEntry) {
            this.id = id; this.emoji = emoji; labelEn = en; labelHi = hi; this.group = group; this.color = color; this.amountEntry = amountEntry; }
        String label() { return I18n.isHi() ? labelHi : labelEn; }
        boolean matches(String q) { return q.isEmpty() || labelEn.toLowerCase(Locale.ROOT).contains(q) || labelHi.contains(q) || id.contains(q); }
        String billerLabel() {
            switch (id) { case "dth": return I18n.s("dth_operator"); case "fastag": return I18n.s("fastag_issuer");
                case "postpaid": case "mobile": return I18n.s("operator"); case "creditcard": return I18n.s("card_network"); default: return I18n.s("biller"); }
        }
        String accountHint() {
            switch (id) { case "dth": return I18n.s("hint_dth"); case "fastag": return I18n.s("hint_vehicle"); case "creditcard": return I18n.s("hint_card4");
                case "postpaid": case "landline": return I18n.s("hint_phone"); case "loan": return I18n.s("hint_loan"); default: return I18n.s("hint_consumer"); }
        }
        int accountType() {
            switch (id) { case "fastag": return Ui.T_PLAIN; case "creditcard": case "postpaid": case "dth": case "landline": return Ui.T_NUM; default: return Ui.T_PLAIN; }
        }
        boolean validAccount(String a) {
            switch (id) {
                case "fastag": return a.replace(" ", "").matches("[A-Z]{2}\\d{1,2}[A-Z]{0,3}\\d{4}");
                case "creditcard": return a.matches("\\d{4}");
                case "postpaid": return a.matches("[6-9]\\d{9}");
                case "dth": return a.matches("\\d{8,12}");
                default: return a.matches("[A-Z0-9]{5,20}");
            }
        }
        String accountError() {
            switch (id) { case "fastag": return I18n.s("err_vehicle"); case "creditcard": return I18n.s("err_card4"); case "postpaid": return I18n.s("err_mobile");
                case "dth": return I18n.s("err_dth"); default: return I18n.s("err_consumer"); }
        }
    }

    static final List<Service> ALL = Arrays.asList(
            new Service("mobile", "📱", "Mobile Recharge", "मोबाइल रिचार्ज", "R", 0xFF1E5BD8, false),
            new Service("dth", "📡", "DTH Recharge", "DTH रिचार्ज", "R", 0xFFF08A24, true),
            new Service("fastag", "🚗", "FASTag Recharge", "FASTag रिचार्ज", "R", 0xFF1EA35A, true),
            new Service("creditcard", "💳", "Credit Card Bill", "क्रेडिट कार्ड बिल", "B", 0xFF7E57C2, true),
            new Service("postpaid", "📲", "Mobile Postpaid", "मोबाइल पोस्टपेड", "B", 0xFF2D9CDB, false),
            new Service("electricity", "⚡", "Electricity", "बिजली बिल", "B", 0xFFF2B705, false),
            new Service("gas", "🔥", "Piped Gas", "पाइप्ड गैस", "B", 0xFFE65100, false),
            new Service("lpg", "🛢️", "LPG Cylinder", "LPG सिलेंडर", "B", 0xFFD84315, false),
            new Service("broadband", "🌐", "Broadband", "ब्रॉडबैंड", "B", 0xFF3949AB, false),
            new Service("water", "💧", "Water Bill", "पानी बिल", "B", 0xFF0288D1, false),
            new Service("landline", "☎️", "Landline", "लैंडलाइन", "B", 0xFF546E7A, false),
            new Service("loan", "🏦", "Loan Repayment", "लोन EMI", "B", 0xFF00897B, false),
            new Service("insurance", "🛡️", "Insurance", "बीमा प्रीमियम", "B", 0xFF5E35B1, false),
            new Service("cable", "📺", "Cable TV", "केबल टीवी", "B", 0xFFC2185B, false),
            new Service("education", "🎓", "Education Fees", "शिक्षा शुल्क", "B", 0xFF6D4C41, false),
            new Service("municipal", "🏛️", "Municipal Tax", "नगर निगम टैक्स", "B", 0xFF455A64, false),
            new Service("housing", "🏠", "Housing Society", "हाउसिंग सोसाइटी", "B", 0xFF8E24AA, false));

    static Service get(String id) { for (Service s : ALL) if (s.id.equals(id)) return s; return ALL.get(0); }
}
