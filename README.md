# notification-service

MediCare's email (Resend), SMS (Twilio), 24-hour reminders and notification log. Spring Boot 4.2, Java 21, port **8085**. **Internal only**: the gateway routes nothing here. Owns the `notifications` schema (Flyway). Design document 9.7; SRS 4.8.

## Status

- **Channel choice** (`send/ChannelPolicy`) is done and unit tested. Phone-registered patients have the undeliverable placeholder `p-…@phone.medicare.invalid` and get SMS. Messages that contain a link go by email only.
- **Resend and Twilio senders** (`send/ResendEmailSender`, `send/TwilioSmsSender`) are written. Without keys they report `SKIPPED`. They haven't been run against the live APIs yet.
- **Stubs:** message templates (`send/MessageTemplates`), the dispatcher that ties it together (`send/NotificationDispatcher`) and the hourly reminder job (`reminder/ReminderJob`). Each one's steps are in its Javadoc.

## API

`POST /api/internal/notifications` (`X-Api-Key`) → `202`:

```json
{ "type": "APPOINTMENT_BOOKED", "userId": "…", "appointmentId": "…", "data": { "doctorName": "…", "startAt": "…" } }
```

The types, and which service sends each one, are listed in `send/NotificationType`. Every attempt is logged in `notifications.notifications_log` as `SENT`, `FAILED` or `SKIPPED`, with the provider id. The message body is never logged.

## Run

```bash
cp .env.example .env              # RESEND_API_KEY / TWILIO_* optional: without them messages are SKIPPED
./mvnw spring-boot:run
./mvnw test
```

Set `JOBS_ENABLED=false` on every replica but one: the reminder job has no distributed lock yet.
