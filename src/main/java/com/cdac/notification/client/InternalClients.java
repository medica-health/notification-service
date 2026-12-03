package com.cdac.notification.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Builds the {@link RestClient}s used to call other services' {@code /api/internal/**} endpoints.
 * Each one sends the shared {@code X-Api-Key} and has short timeouts, so a slow neighbour can't
 * tie up this service's request threads.
 *
 * <p>Base URLs come from {@code *_SERVICE_URL} env vars (docker-compose sets them to the
 * container names). Clients for each neighbour are in this package.
 */
@Configuration
public class InternalClients {

    private final String apiKey;

    public InternalClients(@Value("${app.internal.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    /** A client for one neighbour service. */
    public RestClient forService(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("X-Api-Key", apiKey)
                .build();
    }
}
