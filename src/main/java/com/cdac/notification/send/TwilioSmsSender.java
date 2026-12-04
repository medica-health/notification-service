package com.cdac.notification.send;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Sends SMS through Twilio Programmable Messaging
 * ({@code POST /2010-04-01/Accounts/{sid}/Messages.json}, form-encoded, basic auth SID:token).
 * Uses {@code TWILIO_MESSAGING_SERVICE_SID} if set, else {@code TWILIO_SMS_FROM}. Without SID and token
 * it reports {@link SendResult#skipped()}.
 *
 */
@Component
public class TwilioSmsSender {

    private final String accountSid;
    private final String authToken;
    private final String from;
    private final String messagingServiceSid;
    private final RestClient http;

    public TwilioSmsSender(@Value("${app.sms.account-sid:}") String accountSid,
                           @Value("${app.sms.auth-token:}") String authToken,
                           @Value("${app.sms.from:}") String from,
                           @Value("${app.sms.messaging-service-sid:}") String messagingServiceSid,
                           @Value("${app.sms.twilio-url:https://api.twilio.com}") String twilioUrl) {
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.from = from;
        this.messagingServiceSid = messagingServiceSid;
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(5));
        timeouts.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().baseUrl(twilioUrl).requestFactory(timeouts).build();
    }

    private boolean configured() {
        return !accountSid.isBlank() && !authToken.isBlank() && (!from.isBlank() || !messagingServiceSid.isBlank());
    }

    public SendResult send(String toE164, String text) {
        if (!configured()) {
            return SendResult.skipped();
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("To", toE164);
            form.add("Body", text);
            if (!messagingServiceSid.isBlank()) {
                form.add("MessagingServiceSid", messagingServiceSid);
            } else {
                form.add("From", from);
            }
            String basic = Base64.getEncoder()
                    .encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
            Map<?, ?> response = http.post().uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                    .header("Authorization", "Basic " + basic)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            return SendResult.sent(response == null ? null : String.valueOf(response.get("sid")));
        } catch (RuntimeException e) {
            return SendResult.fromException(e);
        }
    }
}
