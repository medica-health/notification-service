package com.cdac.notification.internal;

import com.cdac.notification.common.ApiResponse;
import com.cdac.notification.send.NotificationDispatcher;
import com.cdac.notification.send.NotificationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * {@code POST /api/internal/notifications} (SRS 8.7): the only way other services send a message.
 * Requires {@code X-Api-Key}. Answers 202 at once; delivery is logged as SENT, FAILED or SKIPPED.
 *
 * <pre>{ "type": "APPOINTMENT_BOOKED", "userId": "...", "appointmentId": "...", "data": { ... } }</pre>
 * See {@link NotificationType} for each type's {@code data}.
 */
@RestController
@RequestMapping("/api/internal/notifications")
public class InternalNotificationController {

    private final NotificationDispatcher dispatcher;

    public InternalNotificationController(NotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> send(@Valid @RequestBody NotificationRequest request) {
        dispatcher.dispatch(request.type(), request.userId(), request.appointmentId(),
                request.data() == null ? Map.of() : request.data());
        return ApiResponse.ok("Accepted", null);
    }

    public record NotificationRequest(@NotNull NotificationType type, @NotNull UUID userId, UUID appointmentId,
                                      Map<String, Object> data) {
    }
}
