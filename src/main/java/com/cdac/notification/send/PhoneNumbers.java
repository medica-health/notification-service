package com.cdac.notification.send;

import java.util.regex.Pattern;

/**
 * Turns a stored phone number into E.164 for Twilio. Phone-registered patients are already E.164;
 * numbers typed at sign-up may have spaces, dashes or brackets and may lack the country code.
 */
public final class PhoneNumbers {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern NOISE = Pattern.compile("[\\s().-]");

    private PhoneNumbers() {
    }

    /**
     * @param defaultCountryCode e.g. {@code +91}, prefixed to 10-digit national numbers (and 0-prefixed 11-digit ones)
     * @return the E.164 number, or null if it can't be made into one
     */
    public static String toE164(String phone, String defaultCountryCode) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String n = NOISE.matcher(phone.trim()).replaceAll("");
        if (n.startsWith("00")) {
            n = "+" + n.substring(2);
        } else if (!n.startsWith("+")) {
            if (n.length() == 11 && n.startsWith("0")) {
                n = n.substring(1);
            }
            if (n.length() == 10) {
                n = defaultCountryCode + n;
            }
        }
        return E164.matcher(n).matches() ? n : null;
    }
}
