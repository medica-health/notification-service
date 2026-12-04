package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Channel;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MessageTemplatesTest {

    private final MessageTemplates templates = new MessageTemplates("http://localhost:3000/", "Asia/Kolkata");

    @Test
    void verificationEmailCarriesTheLinkAndEscapesTheName() {
        var r = templates.render(NotificationType.EMAIL_VERIFICATION, Channel.EMAIL, "<b>Asha</b>", null,
                Map.of("link", "http://localhost:3000/verify-email?token=abc&x=1"));
        assertThat(r.subject()).isEqualTo("Verify your MediCare email");
        assertThat(r.body())
                .contains("href=\"http://localhost:3000/verify-email?token=abc&amp;x=1\"")
                .contains("Hi &lt;b&gt;Asha&lt;/b&gt;,")
                .doesNotContain("<b>Asha</b>");
    }

    @Test
    void linksOutsideTheAppAreRefused() {
        assertThatThrownBy(() -> templates.render(NotificationType.PASSWORD_RESET, Channel.EMAIL, "Asha", null,
                Map.of("link", "https://evil.example/reset")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> templates.render(NotificationType.PASSWORD_RESET, Channel.EMAIL, "Asha", null,
                Map.of("link", "http://localhost:3000.evil.example/reset")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> templates.render(NotificationType.ACCOUNT_CREATED, Channel.EMAIL, "Asha", null, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void appointmentTimesUseTheClinicZone() {
        UUID id = UUID.randomUUID();
        Map<String, Object> data = Map.of("doctorName", "Meera Iyer", "clinicName", "City Care",
                "clinicAddress", "12 MG Road, Pune", "startAt", "2026-12-07T03:30:00Z", "clinicTimezone", "Asia/Kolkata");

        var email = templates.render(NotificationType.APPOINTMENT_BOOKED, Channel.EMAIL, "Asha", id, data);
        assertThat(email.subject()).startsWith("Appointment booked with Dr Meera Iyer, Mon 7 Dec, 9:00").endsWith("IST");
        assertThat(email.body()).contains("City Care").contains("http://localhost:3000/patient/appointments/" + id);

        var sms = templates.render(NotificationType.APPOINTMENT_BOOKED, Channel.SMS, "Asha", id, data);
        assertThat(sms.subject()).isNull();
        assertThat(sms.body()).contains("Dr Meera Iyer").contains("Mon 7 Dec, 9:00").contains("at City Care")
                .doesNotContain("<");
    }

    @Test
    void missingDetailsStillRenderAndUnknownZonesFallBack() {
        var r = templates.render(NotificationType.APPOINTMENT_REMINDER, Channel.SMS, null, null,
                Map.of("startAt", "2026-12-07T03:30:00Z", "clinicTimezone", "Not/AZone"));
        assertThat(r.body()).contains("your doctor").contains("9:00");

        var none = templates.render(NotificationType.APPOINTMENT_CANCELLED, Channel.EMAIL, "Asha", null, Map.of());
        assertThat(none.subject()).contains("your doctor").contains("the booked time");
    }

    @Test
    void doctorTitleIsNotDoubled() {
        var r = templates.render(NotificationType.APPOINTMENT_REMINDER, Channel.SMS, "Asha", null,
                Map.of("doctorName", "Dr. Meera Iyer"));
        assertThat(r.body()).contains("Dr. Meera Iyer").doesNotContain("Dr Dr");
    }

    @Test
    void smsIsCappedAtTwoSegments() {
        var r = templates.render(NotificationType.DOCTOR_REJECTED, Channel.SMS, "Meera", null,
                Map.of("reason", "x".repeat(1000)));
        assertThat(r.body()).hasSizeLessThanOrEqualTo(MessageTemplates.SMS_MAX).endsWith("...");
    }

    @Test
    void everyTypeRendersOnBothChannels() {
        Map<String, Object> data = Map.of("link", "http://localhost:3000/x", "startAt", "2026-12-07T03:30:00Z");
        for (NotificationType type : NotificationType.values()) {
            for (Channel channel : Channel.values()) {
                var r = templates.render(type, channel, "Asha", UUID.randomUUID(), data);
                assertThat(r.body()).as(type + "/" + channel).isNotBlank();
            }
        }
    }
}
