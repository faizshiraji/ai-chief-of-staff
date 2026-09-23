package com.stardust.assistant.util;

/**
 * Distinguishes real E.164-style numbers from WhatsApp internal @lid user IDs
 * (often stored as 14–17 digit strings with no valid country code).
 */
public final class PhoneNumberUtils {

    private PhoneNumberUtils() {}

    public static String digitsOnly(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String digits = raw.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    public static boolean looksLikeRealPhone(String raw) {
        String digits = digitsOnly(raw);
        if (digits == null) return false;
        int len = digits.length();
        if (len < 10 || len > 13) return false;
        if (digits.startsWith("880") && len == 13) return true;
        if (len >= 10 && len <= 12 && digits.charAt(0) != '0') return true;
        return len == 10 || len == 11;
    }

    public static boolean looksLikeWhatsAppLid(String raw) {
        String digits = digitsOnly(raw);
        if (digits == null) return false;
        return digits.length() >= 14;
    }
}
