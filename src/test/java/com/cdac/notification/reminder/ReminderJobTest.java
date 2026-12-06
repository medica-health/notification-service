package com.cdac.notification.reminder;

import com.cdac.notification.client.AppointmentServiceClient;
import com.cdac.notification.client.AppointmentServiceClient.DueAppointment;
import com.cdac.notification.client.AuthServiceClient;
import com.cdac.notification.client.AuthServiceClient.Contact;
import com.cdac.notification.client.ClinicServiceClient;
import com.cdac.notification.client.ClinicServiceClient.ClinicInfo;
import com.cdac.notification.log.NotificationLog.Status;
import com.cdac.notification.send.NotificationDispatcher;
import com.cdac.notification.send.NotificationType;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReminderJobTest {

    private final AppointmentServiceClient appointments = mock(AppointmentServiceClient.class);
    private final AuthServiceClient auth = mock(AuthServiceClient.class);
    private final ClinicServiceClient clinics = mock(ClinicServiceClient.class);
    private final NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
    private final ReminderJob job = new ReminderJob(appointments, auth, clinics, dispatcher);

    private final Instant now = Instant.parse("2026-12-06T03:00:00Z");

    private DueAppointment due() {
        return new DueAppointment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                now.plusSeconds(24 * 3600), now.plusSeconds(24 * 3600 + 900), "BOOKED");
    }

    @Test
    void asksForTheTwentyThreeToTwentyFiveHourWindow() {
        when(appointments.dueReminders(any(), any())).thenReturn(List.of());
        job.run(now);
        verify(appointments).dueReminders(now.plusSeconds(23 * 3600), now.plusSeconds(25 * 3600));
    }

    @Test
    void sendsWithDetailsAndMarksOnlyNonFailedOnes() {
        DueAppointment sent = due();
        DueAppointment skipped = due();
        DueAppointment failed = due();
        when(appointments.dueReminders(any(), any())).thenReturn(List.of(sent, skipped, failed));
        when(auth.contact(any())).thenReturn(Optional.of(new Contact(UUID.randomUUID(), "d@example.com", "Meera Iyer", null, true)));
        when(clinics.clinic(any())).thenReturn(Optional.of(
                new ClinicInfo(UUID.randomUUID(), "City Care", "12 MG Road", "Pune", "411001", "Asia/Kolkata")));
        when(dispatcher.deliver(eq(NotificationType.APPOINTMENT_REMINDER), eq(sent.patientId()), eq(sent.id()), any()))
                .thenReturn(Status.SENT);
        when(dispatcher.deliver(eq(NotificationType.APPOINTMENT_REMINDER), eq(skipped.patientId()), eq(skipped.id()), any()))
                .thenReturn(Status.SKIPPED);
        when(dispatcher.deliver(eq(NotificationType.APPOINTMENT_REMINDER), eq(failed.patientId()), eq(failed.id()), any()))
                .thenReturn(Status.FAILED);

        assertThat(job.run(now)).isEqualTo(2);

        verify(appointments).markReminderSent(sent.id());
        verify(appointments).markReminderSent(skipped.id());
        verify(appointments, never()).markReminderSent(failed.id());
        verify(dispatcher).deliver(eq(NotificationType.APPOINTMENT_REMINDER), eq(sent.patientId()), eq(sent.id()),
                argThat((Map<String, Object> d) -> "Meera Iyer".equals(d.get("doctorName"))
                        && "City Care".equals(d.get("clinicName"))
                        && "12 MG Road, Pune 411001".equals(d.get("clinicAddress"))
                        && sent.startAt().toString().equals(d.get("startAt"))));
    }

    @Test
    void lookupFailuresDegradeAndOneErrorDoesNotStopTheRest() {
        DueAppointment first = due();
        DueAppointment second = due();
        when(appointments.dueReminders(any(), any())).thenReturn(List.of(first, second));
        when(auth.contact(any())).thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE));
        when(clinics.clinic(any())).thenThrow(new HttpServerErrorException(HttpStatus.NOT_IMPLEMENTED));
        when(dispatcher.deliver(any(), any(), any(), any())).thenReturn(Status.SENT);
        doThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY)).when(appointments).markReminderSent(first.id());

        assertThat(job.run(now)).isEqualTo(1);
        verify(appointments).markReminderSent(second.id());
        verify(dispatcher).deliver(eq(NotificationType.APPOINTMENT_REMINDER), eq(first.patientId()), eq(first.id()),
                argThat((Map<String, Object> d) -> d.keySet().equals(java.util.Set.of("startAt"))));
    }

    @Test
    void anUnreachableAppointmentServiceSkipsTheRun() {
        when(appointments.dueReminders(any(), any())).thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY));
        assertThat(job.run(now)).isZero();
        verify(dispatcher, never()).deliver(any(), any(), any(), any());
    }
}
