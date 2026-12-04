package com.cdac.notification.send;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneNumbersTest {

    @Test
    void normalisesCommonFormats() {
        assertThat(PhoneNumbers.toE164("+919876543210", "+91")).isEqualTo("+919876543210");
        assertThat(PhoneNumbers.toE164("98765 43210", "+91")).isEqualTo("+919876543210");
        assertThat(PhoneNumbers.toE164("(098765) 43210", "+91")).isEqualTo("+919876543210");
        assertThat(PhoneNumbers.toE164("0091-98765-43210", "+91")).isEqualTo("+919876543210");
        assertThat(PhoneNumbers.toE164("+1 (415) 555-0100", "+91")).isEqualTo("+14155550100");
    }

    @Test
    void rejectsWhatCantBeE164() {
        assertThat(PhoneNumbers.toE164(null, "+91")).isNull();
        assertThat(PhoneNumbers.toE164("  ", "+91")).isNull();
        assertThat(PhoneNumbers.toE164("12345", "+91")).isNull();
        assertThat(PhoneNumbers.toE164("+0123456789", "+91")).isNull();
    }
}
