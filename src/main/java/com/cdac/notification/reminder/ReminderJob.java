package com.cdac.notification.reminder;

import com.cdac.notification.client.AppointmentServiceClient;
import com.cdac.notification.send.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Hourly 24-hour reminders (FR-NOT-3). Enabled by {@code JOBS_ENABLED} (default true); run it on one
 * replica only, or add a Redis lock ({@code SET reminders:lock NX PX 3000000}) before scaling out.
 *
 * <p>TODO, each run:
 * <ol>
 *   <li>{@code appointments.dueReminders(now + 23h, now + 25h)}: active appointments in that window
 *       without {@code reminder_sent_at}. The 2-hour window tolerates a missed run.</li>
 *   <li>For each: {@code dispatcher.dispatch(APPOINTMENT_REMINDER, patientId, appointmentId, data)}, then
 *       {@code appointments.markReminderSent(id)} (idempotent; a reschedule clears it so the new time is
 *       reminded again).</li>
 *   <li>Log how many were sent; one failure must not stop the rest.</li>
 * </ol>
 */
@Component
@ConditionalOnProperty(name = "app.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);

    private final AppointmentServiceClient appointments;
    private final NotificationDispatcher dispatcher;

    public ReminderJob(AppointmentServiceClient appointments, NotificationDispatcher dispatcher) {
        this.appointments = appointments;
        this.dispatcher = dispatcher;
    }

    @Scheduled(cron = "${app.reminders.cron}")
    public void sendDueReminders() {
        log.info("Reminder job: not implemented yet (FR-NOT-3)");
    }
}
