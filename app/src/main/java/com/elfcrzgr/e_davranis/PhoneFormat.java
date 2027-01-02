package com.elfcrzgr.e_davranis;

final class PhoneFormat {
    private PhoneFormat() {}

    static String digits(String raw) {
        if (raw == null) return "";
        String digits = raw.replaceAll("\\D", "");
        if (digits.startsWith("90") && digits.length() >= 12) {
            digits = digits.substring(2);
        }
        if (digits.startsWith("5")) {
            digits = "0" + digits;
        }
        if (digits.length() > 11) digits = digits.substring(0, 11);
        return digits;
    }

    static String display(String raw) {
        String digits = digits(raw);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i == 1) out.append('(');
            if (i == 4) out.append(") ");
            if (i == 7 || i == 9) out.append(' ');
            out.append(digits.charAt(i));
        }
        return out.toString();
    }

    static boolean isValidMobile(String raw) {
        String digits = digits(raw);
        return digits.length() == 11 && digits.startsWith("05");
    }

    static String whatsappDigits(String raw) {
        String digits = digits(raw);
        if (digits.startsWith("0")) digits = "90" + digits.substring(1);
        return digits;
    }
}
