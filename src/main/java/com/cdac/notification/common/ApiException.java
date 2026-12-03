package com.cdac.notification.common;

import org.springframework.http.HttpStatus;

/**
 * A business error with an HTTP status. {@link GlobalExceptionHandler} turns it into the
 * standard envelope, with {@code details} (if any) in {@code data}.
 *
 * <p>Use the factories so status codes stay consistent across services (SRS 5.3):
 * 400 bad input, 403 role not allowed, 404 missing <i>or not visible to this user</i>
 * (NFR-SEC-4: never reveal that a record exists), 409 state conflict, 429 rate limited.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final transient Object details;

    public ApiException(HttpStatus status, String message, Object details) {
        super(message);
        this.status = status;
        this.details = details;
    }

    public ApiException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public HttpStatus status() {
        return status;
    }

    public Object details() {
        return details;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    public static ApiException conflict(String message, Object details) {
        return new ApiException(HttpStatus.CONFLICT, message, details);
    }

    /**
     * Thrown by every endpoint stub until it is implemented, so the route exists, is secured and
     * answers {@code 501} with the requirement id instead of a misleading 200 or 404.
     */
    public static ApiException notImplemented(String requirement) {
        return new ApiException(HttpStatus.NOT_IMPLEMENTED, "Not implemented yet (" + requirement + ")");
    }
}
