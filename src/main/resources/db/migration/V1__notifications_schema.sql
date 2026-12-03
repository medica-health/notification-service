-- notification-service owns the `notifications` schema: the log of every email and SMS attempt
-- (design document 8.0 and 9.7; FR-NOT-4).
--
-- user_id and appointment_id are UUIDs owned by auth- and appointment-service: no foreign keys (SRS 7).

CREATE SCHEMA IF NOT EXISTS notifications;

CREATE TABLE notifications.notifications_log (
  id             bigserial PRIMARY KEY,
  user_id        uuid,                                   -- recipient's auth.users.id
  appointment_id uuid,                                   -- related appointment, if any
  type           varchar(40) NOT NULL,                   -- e.g. APPOINTMENT_BOOKED, PASSWORD_RESET
  channel        varchar(5)  NOT NULL CHECK (channel IN ('EMAIL', 'SMS')),
  recipient      varchar(254) NOT NULL,                  -- email address or E.164 phone
  subject        varchar(255),                           -- email subject; null for SMS
  -- SKIPPED = provider keys not configured (local dev): the message is only logged
  status         varchar(7)  NOT NULL CHECK (status IN ('SENT', 'FAILED', 'SKIPPED')),
  provider_id    varchar(100),                           -- Resend email id or Twilio message SID
  error          varchar(1000),
  created_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX notifications_log_user_idx        ON notifications.notifications_log (user_id, created_at DESC);
CREATE INDEX notifications_log_appointment_idx ON notifications.notifications_log (appointment_id);
