package com.cdac.notification.client;

import com.cdac.notification.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Looks up a clinic's name, address and time zone in clinic-doctor-service, for reminder text.
 * Contract: {@code GET /api/internal/clinics/{id}} → {@link ClinicInfo} or 404.
 */
@Component
public class ClinicServiceClient {

    private final RestClient http;

    public ClinicServiceClient(InternalClients clients, @Value("${app.services.clinic-doctor-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public Optional<ClinicInfo> clinic(UUID clinicId) {
        ApiResponse<ClinicInfo> body = http.get().uri("/api/internal/clinics/{id}", clinicId)
                .retrieve()
                .onStatus(status -> status.value() == 404, (req, res) -> { })
                .body(new ParameterizedTypeReference<>() { });
        return Optional.ofNullable(body).map(ApiResponse::data);
    }

    public record ClinicInfo(UUID id, String name, String addressLine, String city, String pincode, String timezone) {
    }
}
