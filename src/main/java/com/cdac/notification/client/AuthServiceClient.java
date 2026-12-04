package com.cdac.notification.client;

import com.cdac.notification.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Looks up a recipient's contact details in auth-service, which owns them.
 * Contract: {@code GET /api/internal/users/{id}} → {@link Contact} (subset of the user summary) or 404.
 */
@Component
public class AuthServiceClient {

    private final RestClient http;

    public AuthServiceClient(InternalClients clients, @Value("${app.services.auth-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public Optional<Contact> contact(UUID userId) {
        ApiResponse<Contact> body = http.get().uri("/api/internal/users/{id}", userId)
                .retrieve()
                // 404 = no such user (empty); any other error status throws, so a bad API key isn't mistaken for it
                .onStatus(status -> status.value() == 404, (req, res) -> { })
                .body(new ParameterizedTypeReference<>() { });
        return Optional.ofNullable(body).map(ApiResponse::data);
    }

    public record Contact(UUID id, String email, String fullName, String phone, boolean enabled) {
    }
}
