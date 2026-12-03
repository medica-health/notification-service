package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Status;

/** Outcome of one provider call, written to the notification log (FR-NOT-4). */
public record SendResult(Status status, String providerId, String error) {

    public static SendResult sent(String providerId) {
        return new SendResult(Status.SENT, providerId, null);
    }

    public static SendResult failed(String error) {
        return new SendResult(Status.FAILED, null, error == null ? null : error.substring(0, Math.min(error.length(), 1000)));
    }

    public static SendResult skipped() {
        return new SendResult(Status.SKIPPED, null, null);
    }
}
