package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Channel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** FR-NOT-2: SMS for phone-only patients; never mail the placeholder address. */
class ChannelPolicyTest {

    private static final String PLACEHOLDER = "p-0123456789abcdef01234567@phone.medicare.invalid";

    @Test
    void realEmailGetsEmail() {
        assertThat(ChannelPolicy.choose(NotificationType.APPOINTMENT_BOOKED, "asha@example.com", "+919800000000"))
                .contains(Channel.EMAIL);
    }

    @Test
    void phonePatientGetsSms() {
        assertThat(ChannelPolicy.choose(NotificationType.APPOINTMENT_BOOKED, PLACEHOLDER, "+919800000000"))
                .contains(Channel.SMS);
        assertThat(ChannelPolicy.choose(NotificationType.APPOINTMENT_REMINDER, PLACEHOLDER.toUpperCase(), "+919800000000"))
                .contains(Channel.SMS);
    }

    @Test
    void linkMessagesAreNeverSentBySms() {
        assertThat(ChannelPolicy.choose(NotificationType.PASSWORD_RESET, PLACEHOLDER, "+919800000000")).isEmpty();
    }

    @Test
    void unreachableUser() {
        assertThat(ChannelPolicy.choose(NotificationType.APPOINTMENT_BOOKED, PLACEHOLDER, null)).isEmpty();
        assertThat(ChannelPolicy.choose(NotificationType.APPOINTMENT_BOOKED, null, " ")).isEmpty();
    }
}
