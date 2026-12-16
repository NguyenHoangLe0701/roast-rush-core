package com.roastrush.common.util;

/**
 * Masks sensitive personal identifiers (email, phone) before emitting operational logs.
 */
public final class PiiMaskingUtil {

    private PiiMaskingUtil() {
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "***";
        }
        int atIdx = email.indexOf('@');
        if (atIdx <= 1) {
            return "***" + (atIdx >= 0 ? email.substring(atIdx) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIdx - 1);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***";
        }
        return "***" + phone.substring(phone.length() - 3);
    }
}

