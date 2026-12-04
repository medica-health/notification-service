package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Status;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Outcome of one provider call, written to the notification log (FR-NOT-4).
 * {@code retryable} is true for failures worth one more try: timeouts, connection errors, 429 and 5xx.
 */
public record SendResult(Status status, String providerId, String error, boolean retryable) {

    public static SendResult sent(String providerId) {
        return new SendResult(Status.SENT, providerId, null, false);
    }

    public static SendResult failed(String error) {
        return new SendResult(Status.FAILED, null, truncate(error), false);
    }

    public static SendResult skipped() {
        return new SendResult(Status.SKIPPED, null, null, false);
    }

    /** Classifies a provider exception: 4xx (bad key, bad address) won't succeed on retry; the rest might. */
    public static SendResult fromException(RuntimeException e) {
        boolean retryable = e instanceof ResourceAccessException
                || (e instanceof RestClientResponseException r
                    && (r.getStatusCode().is5xxServerError() || r.getStatusCode().value() == 429));
        String error = e instanceof RestClientResponseException r
                ? r.getStatusCode().value() + " " + r.getResponseBodyAsString()
                : e.getMessage();
        return new SendResult(Status.FAILED, null, truncate(error), retryable);
    }

    private static String truncate(String error) {
        return error == null ? null : error.substring(0, Math.min(error.length(), 1000));
    }
}
