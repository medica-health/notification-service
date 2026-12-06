# notification-service

MediCare's email (Resend), SMS (Twilio), 24-hour reminders and notification log. Spring Boot 4.2, Java 21, port **8085**. **Internal only**: the gateway routes nothing here. Owns the `notifications` schema (Flyway). Design document 9.7; SRS 4.8.

## Status

- **Delivery works end to end.** `POST /api/internal/notifications` answers 202 and a bounded background pool (`send/AsyncConfig`) delivers it: look up the recipient in auth-service, pick the channel, render, send, log.
- **Channel choice** (`send/ChannelPolicy`): phone-registered patients have the undeliverable placeholder `p-…@phone.medicare.invalid` and get SMS. Messages that contain a link (verify, reset, invite) go by email only. Phone numbers are normalised to E.164 (`send/PhoneNumbers`, `SMS_DEFAULT_COUNTRY_CODE` for 10-digit numbers).
- **Templates** (`send/MessageTemplates`): every type has an HTML email and an SMS of at most 320 characters. Times are shown in the clinic's zone (else `APP_TIMEZONE`). Every value is HTML-escaped, and a `data.link` that isn't on `APP_BASE_URL` is refused.
- **Senders** (`send/ResendEmailSender`, `send/TwilioSmsSender`): without keys they report `SKIPPED`. Timeouts, 429 and 5xx are retried once; other errors are logged as `FAILED`. Checked against local fakes of both APIs, not yet against the live services.
- **Reminder job** (`reminder/ReminderJob`): every hour, appointments starting 23 to 25 hours ahead get a reminder with the doctor's name and the clinic's name, address and zone, and are then marked reminded. It needs two endpoints that are still stubs: appointment-service's `POST /api/internal/appointments/{id}/reminder-sent` (until then a reminder can go out twice) and clinic-doctor-service's `GET /api/internal/clinics/{id}` (until then reminders have no clinic details).

## API

`POST /api/internal/notifications` (`X-Api-Key`) → `202`:

```json
{ "type": "APPOINTMENT_BOOKED", "userId": "…", "appointmentId": "…", "data": { "doctorName": "…", "startAt": "…" } }
```

The types, which service sends each one and its `data` fields are listed in `send/NotificationType`. A full queue answers `503`. Every attempt is logged in `notifications.notifications_log` as `SENT`, `FAILED` or `SKIPPED`, with the provider id. The message body is never logged.

## Run

```bash
cp .env.example .env              # RESEND_API_KEY / TWILIO_* optional: without them messages are SKIPPED
./mvnw spring-boot:run
./mvnw test
```

Set `JOBS_ENABLED=false` on every replica but one: the reminder job has no distributed lock yet.
