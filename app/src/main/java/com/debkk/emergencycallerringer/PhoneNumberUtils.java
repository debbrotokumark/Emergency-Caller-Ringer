package com.debkk.emergencycallerringer;

/**
 * Utility class for phone number normalization only.
 * Number matching is now done via NumberRepository against a dynamic list.
 */
public class PhoneNumberUtils {

    /**
     * Normalize any number to canonical digit-only form (no +, no spaces, no dashes).
     * Strips all non-digit characters, removes leading +.
     *
     * Examples:
     *   +8809638764881  →  8809638764881
     *   088-01234-56789 →  08801234567890
     *   01711-123456    →  01711123456
     *
     * @param number raw number string
     * @return digit-only normalized string, empty if null/blank
     */
    public static String normalize(String number) {
        if (number == null || number.trim().isEmpty()) {
            return "";
        }
        String stripped = number.replaceAll("[^+\\d]", "");
        if (stripped.startsWith("+")) {
            stripped = stripped.substring(1);
        }
        return stripped;
    }

    /**
     * Check whether two phone numbers refer to the same subscriber,
     * using suffix matching (last 10 digits).
     *
     * This handles:
     *  +8809638764881  vs  09638764881  → same (last 10: 9638764881)
     *  8801711123456   vs  01711123456  → same
     *
     * Minimum 7 digits required to avoid false positives on short fragments.
     *
     * @param a first number (any format)
     * @param b second number (any format)
     * @return true if they refer to the same subscriber
     */
    public static boolean isSameNumber(String a, String b) {
        String na = normalize(a);
        String nb = normalize(b);
        if (na.isEmpty() || nb.isEmpty()) return false;
        if (na.equals(nb)) return true;

        // Suffix match on last 10 digits (covers local vs international formats)
        int suffixLen = 10;
        if (na.length() >= suffixLen && nb.length() >= suffixLen) {
            return na.substring(na.length() - suffixLen)
                     .equals(nb.substring(nb.length() - suffixLen));
        }
        // For shorter numbers, suffix match on the shorter one's length (min 7)
        int minLen = Math.min(na.length(), nb.length());
        if (minLen >= 7) {
            return na.substring(na.length() - minLen)
                     .equals(nb.substring(nb.length() - minLen));
        }
        return false;
    }
}
