package com.cdac.notification.client;

import com.cdac.notification.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Calls appointment-service for the reminder job (FR-NOT-3).
 * Contract: {@code GET /api/internal/appointments/due-reminders?from=&to=};
 * {@code POST /api/internal/appointments/{id}/reminder-sent}.
 */
@Component
public class AppointmentServiceClient {

    private final RestClient http;

    public AppointmentServiceClient(InternalClients clients, @Value("${app.services.appointment-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public List<DueAppointment> dueReminders(Instant from, Instant to) {
        ApiResponse<List<DueAppointment>> body = http.get()
                .uri("/api/internal/appointments/due-reminders?from={f}&to={t}", from, to)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        return body == null || body.data() == null ? List.of() : body.data();
    }

    public void markReminderSent(UUID appointmentId) {
        http.post().uri("/api/internal/appointments/{id}/reminder-sent", appointmentId)
                .retrieve()
                .toBodilessEntity();
    }

    public record DueAppointment(UUID id, UUID patientId, UUID doctorId, UUID clinicId, Instant startAt,
                                 Instant endAt, String status) {
    }
}
