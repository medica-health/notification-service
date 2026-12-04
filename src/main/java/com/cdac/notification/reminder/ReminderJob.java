package com.cdac.notification.reminder;

import com.cdac.notification.client.AppointmentServiceClient;
import com.cdac.notification.client.AppointmentServiceClient.DueAppointment;
import com.cdac.notification.client.AuthServiceClient;
import com.cdac.notification.client.ClinicServiceClient;
import com.cdac.notification.client.ClinicServiceClient.ClinicInfo;
import com.cdac.notification.log.NotificationLog.Status;
import com.cdac.notification.send.NotificationDispatcher;
import com.cdac.notification.send.NotificationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Hourly 24-hour reminders (FR-NOT-3). Enabled by {@code JOBS_ENABLED} (default true); run it on one
 * replica only, or add a Redis lock ({@code SET reminders:lock NX PX 3000000}) before scaling out.
 *
 * <p>Each run:
 * <ol>
 *   <li>asks appointment-service for active appointments starting 23 to 25 hours from now without
 *       {@code reminder_sent_at}. The 2-hour window means a missed or failed run is retried an hour later;</li>
 *   <li>adds the doctor's name (auth-service) and the clinic's name, address and zone (clinic-doctor-service).
 *       If a lookup fails the reminder still goes out, with less detail;</li>
 *   <li>sends synchronously, then marks the appointment reminded unless delivery FAILED. SKIPPED (no
 *       provider keys) counts as done, so local runs don't retry every hour;</li>
 *   <li>one appointment's failure never stops the rest.</li>
 * </ol>
 */
@Component
@ConditionalOnProperty(name = "app.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);
    static final Duration WINDOW_START = Duration.ofHours(23);
    static final Duration WINDOW_END = Duration.ofHours(25);

    private final AppointmentServiceClient appointments;
    private final AuthServiceClient auth;
    private final ClinicServiceClient clinics;
    private final NotificationDispatcher dispatcher;

    public ReminderJob(AppointmentServiceClient appointments, AuthServiceClient auth, ClinicServiceClient clinics,
                       NotificationDispatcher dispatcher) {
        this.appointments = appointments;
        this.auth = auth;
        this.clinics = clinics;
        this.dispatcher = dispatcher;
    }

    @Scheduled(cron = "${app.reminders.cron}")
    public void sendDueReminders() {
        run(Instant.now());
    }

    /** One pass; returns how many appointments were marked reminded. */
    int run(Instant now) {
        List<DueAppointment> due;
        try {
            due = appointments.dueReminders(now.plus(WINDOW_START), now.plus(WINDOW_END));
        } catch (RestClientException e) {
            log.warn("Reminder job: could not fetch due appointments: {}", e.getMessage());
            return 0;
        }
        int done = 0;
        int failed = 0;
        for (DueAppointment a : due) {
            try {
                Status status = dispatcher.deliver(NotificationType.APPOINTMENT_REMINDER, a.patientId(), a.id(), details(a));
                if (status == Status.FAILED) {
                    failed++;
                    continue;
                }
                appointments.markReminderSent(a.id());
                done++;
            } catch (RuntimeException e) {
                failed++;
                log.warn("Reminder for appointment {} failed: {}", a.id(), e.getMessage());
            }
        }
        if (!due.isEmpty()) {
            log.info("Reminder job: {} reminded, {} failed (will retry next run while in the window)", done, failed);
        }
        return done;
    }

    private Map<String, Object> details(DueAppointment a) {
        Map<String, Object> data = new HashMap<>();
        data.put("startAt", a.startAt().toString());
        try {
            auth.contact(a.doctorId()).ifPresent(d -> data.put("doctorName", d.fullName()));
        } catch (RestClientException e) {
            log.debug("Reminder {}: doctor lookup failed: {}", a.id(), e.getMessage());
        }
        try {
            clinics.clinic(a.clinicId()).ifPresent(c -> {
                data.put("clinicName", c.name());
                data.put("clinicAddress", address(c));
                data.put("clinicTimezone", c.timezone());
            });
        } catch (RestClientException e) {
            log.debug("Reminder {}: clinic lookup failed: {}", a.id(), e.getMessage());
        }
        data.values().removeIf(Objects::isNull);
        return data;
    }

    private static String address(ClinicInfo c) {
        String cityLine = Stream.of(c.city(), c.pincode()).filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" "));
        return Stream.of(c.addressLine(), cityLine).filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(", "));
    }
}
