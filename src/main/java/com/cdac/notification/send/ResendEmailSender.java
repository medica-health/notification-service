package com.cdac.notification.send;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends email through the Resend API ({@code POST https://api.resend.com/emails}).
 * Without {@code RESEND_API_KEY} it reports {@link SendResult#skipped()}, and the caller logs SKIPPED.
 * {@code MAIL_FROM} must be on a domain verified in Resend.
 *
 */
@Component
public class ResendEmailSender {

    private final String apiKey;
    private final String from;
    private final String replyTo;
    private final RestClient http;

    public ResendEmailSender(@Value("${app.mail.resend-api-key:}") String apiKey,
                             @Value("${app.mail.from}") String from,
                             @Value("${app.mail.reply-to:}") String replyTo,
                             @Value("${app.mail.resend-url:https://api.resend.com}") String resendUrl) {
        this.apiKey = apiKey;
        this.from = from;
        this.replyTo = replyTo;
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(5));
        timeouts.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().baseUrl(resendUrl).requestFactory(timeouts).build();
    }

    public SendResult send(String to, String subject, String html) {
        if (apiKey == null || apiKey.isBlank()) {
            return SendResult.skipped();
        }
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("from", from);
            body.put("to", List.of(to));
            body.put("subject", subject);
            body.put("html", html);
            if (replyTo != null && !replyTo.isBlank()) {
                body.put("reply_to", replyTo);
            }
            Map<?, ?> response = http.post().uri("/emails")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return SendResult.sent(response == null ? null : String.valueOf(response.get("id")));
        } catch (RuntimeException e) {
            return SendResult.fromException(e);
        }
    }
}
