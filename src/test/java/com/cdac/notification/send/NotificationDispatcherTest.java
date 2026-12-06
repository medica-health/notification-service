package com.cdac.notification.send;

import com.cdac.notification.client.AuthServiceClient;
import com.cdac.notification.client.AuthServiceClient.Contact;
import com.cdac.notification.log.NotificationLog;
import com.cdac.notification.log.NotificationLog.Channel;
import com.cdac.notification.log.NotificationLog.Status;
import com.cdac.notification.log.NotificationLogRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationDispatcherTest {

    private static final String LINK = "http://localhost:3000/reset-password?token=t";

    private final AuthServiceClient auth = mock(AuthServiceClient.class);
    private final ResendEmailSender email = mock(ResendEmailSender.class);
    private final TwilioSmsSender sms = mock(TwilioSmsSender.class);
    private final NotificationLogRepository logs = mock(NotificationLogRepository.class);
    private final NotificationDispatcher dispatcher = new NotificationDispatcher(auth,
            new MessageTemplates("http://localhost:3000", "Asia/Kolkata"), email, sms, logs, "+91", Duration.ZERO);

    private final UUID userId = UUID.randomUUID();

    private void contact(String emailAddress, String phone) {
        when(auth.contact(userId)).thenReturn(Optional.of(new Contact(userId, emailAddress, "Asha", phone, true)));
    }

    private NotificationLog logged() {
        ArgumentCaptor<NotificationLog> row = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logs).save(row.capture());
        return row.getValue();
    }

    @Test
    void emailIsSentAndLoggedWithoutTheBody() {
        contact("asha@example.com", null);
        when(email.send(eq("asha@example.com"), anyString(), anyString())).thenReturn(SendResult.sent("re_123"));

        Status status = dispatcher.deliver(NotificationType.PASSWORD_RESET, userId, null, Map.of("link", LINK));

        assertThat(status).isEqualTo(Status.SENT);
        NotificationLog row = logged();
        assertThat(row.getChannel()).isEqualTo(Channel.EMAIL);
        assertThat(row.getRecipient()).isEqualTo("asha@example.com");
        assertThat(row.getSubject()).isEqualTo("Reset your MediCare password");
        assertThat(row.getProviderId()).isEqualTo("re_123");
        assertThat(row.getError()).isNull();
    }

    @Test
    void phonePatientsGetAnSmsToTheirE164Number() {
        contact("p-0123456789abcdef01234567@phone.medicare.invalid", "98765 43210");
        when(sms.send(eq("+919876543210"), anyString())).thenReturn(SendResult.skipped());

        Status status = dispatcher.deliver(NotificationType.APPOINTMENT_BOOKED, userId, UUID.randomUUID(),
                Map.of("doctorName", "Meera Iyer", "startAt", "2026-12-07T03:30:00Z"));

        assertThat(status).isEqualTo(Status.SKIPPED);
        verify(email, never()).send(any(), any(), any());
        NotificationLog row = logged();
        assertThat(row.getChannel()).isEqualTo(Channel.SMS);
        assertThat(row.getRecipient()).isEqualTo("+919876543210");
        assertThat(row.getSubject()).isNull();
    }

    @Test
    void linkMessagesToPhonePatientsFailWithoutSending() {
        contact("p-0123456789abcdef01234567@phone.medicare.invalid", "+919876543210");
        assertThat(dispatcher.deliver(NotificationType.PASSWORD_RESET, userId, null, Map.of("link", LINK)))
                .isEqualTo(Status.FAILED);
        verify(sms, never()).send(any(), any());
        assertThat(logged().getError()).isEqualTo("No deliverable email or phone");
    }

    @Test
    void unknownUsersAndLookupErrorsAreLoggedAsFailed() {
        when(auth.contact(userId)).thenReturn(Optional.empty());
        assertThat(dispatcher.deliver(NotificationType.DOCTOR_APPROVED, userId, null, Map.of())).isEqualTo(Status.FAILED);
        assertThat(logged().getError()).isEqualTo("Unknown user");

        UUID other = UUID.randomUUID();
        when(auth.contact(other)).thenThrow(new ResourceAccessException("connection refused"));
        assertThat(dispatcher.deliver(NotificationType.DOCTOR_APPROVED, other, null, Map.of())).isEqualTo(Status.FAILED);
    }

    @Test
    void aTransientFailureIsRetriedOnce() {
        contact("asha@example.com", null);
        when(email.send(anyString(), anyString(), anyString()))
                .thenReturn(SendResult.fromException(new ResourceAccessException("timeout")))
                .thenReturn(SendResult.sent("re_2"));

        assertThat(dispatcher.deliver(NotificationType.DOCTOR_APPROVED, userId, null, Map.of())).isEqualTo(Status.SENT);
        verify(email, times(2)).send(anyString(), anyString(), anyString());
    }

    @Test
    void aPermanentFailureIsNotRetried() {
        contact("asha@example.com", null);
        when(email.send(anyString(), anyString(), anyString())).thenReturn(SendResult.failed("422 invalid from"));

        assertThat(dispatcher.deliver(NotificationType.DOCTOR_APPROVED, userId, null, Map.of())).isEqualTo(Status.FAILED);
        verify(email, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void aForeignLinkIsRefusedAndLogged() {
        contact("asha@example.com", null);
        assertThat(dispatcher.deliver(NotificationType.PASSWORD_RESET, userId, null, Map.of("link", "https://evil.example/x")))
                .isEqualTo(Status.FAILED);
        verify(email, never()).send(any(), any(), any());
        assertThat(logged().getError()).contains("APP_BASE_URL");
    }
}
