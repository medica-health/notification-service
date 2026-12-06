package com.cdac.notification.send;

import com.cdac.notification.client.AuthServiceClient;
import com.cdac.notification.client.AuthServiceClient.Contact;
import com.cdac.notification.log.NotificationLog;
import com.cdac.notification.log.NotificationLog.Channel;
import com.cdac.notification.log.NotificationLog.Status;
import com.cdac.notification.log.NotificationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Sends one notification and logs it (design 9.7, FR-NOT-1, 2, 4):
 * <ol>
 *   <li>looks up the recipient's email, phone and name in auth-service;</li>
 *   <li>picks email or SMS with {@link ChannelPolicy};</li>
 *   <li>renders it with {@link MessageTemplates};</li>
 *   <li>sends it with {@link ResendEmailSender} or {@link TwilioSmsSender} (both SKIPPED without keys),
 *       retrying once after a short pause if the provider failure looks transient;</li>
 *   <li>saves one {@link NotificationLog} row: SENT, FAILED or SKIPPED. The body is never stored or
 *       logged, because it can contain reset links or appointment details.</li>
 * </ol>
 * A row's {@code channel} is EMAIL when delivery failed before a channel could be chosen.
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);
    private static final String NO_RECIPIENT = "-";

    private final AuthServiceClient auth;
    private final MessageTemplates templates;
    private final ResendEmailSender email;
    private final TwilioSmsSender sms;
    private final NotificationLogRepository logs;
    private final String defaultCountryCode;
    private final Duration retryDelay;

    public NotificationDispatcher(AuthServiceClient auth, MessageTemplates templates, ResendEmailSender email,
                                  TwilioSmsSender sms, NotificationLogRepository logs,
                                  @Value("${app.sms.default-country-code:+91}") String defaultCountryCode,
                                  @Value("${app.notifications.retry-delay:2s}") Duration retryDelay) {
        this.auth = auth;
        this.templates = templates;
        this.email = email;
        this.sms = sms;
        this.logs = logs;
        this.defaultCountryCode = defaultCountryCode;
        this.retryDelay = retryDelay;
    }

    /** Fire and forget, for the internal endpoint: runs on {@link AsyncConfig#EXECUTOR}. */
    @Async(AsyncConfig.EXECUTOR)
    public void dispatch(NotificationType type, UUID userId, UUID appointmentId, Map<String, Object> data) {
        deliver(type, userId, appointmentId, data);
    }

    /** Sends now, on the caller's thread, and returns the logged outcome. Never throws. */
    public Status deliver(NotificationType type, UUID userId, UUID appointmentId, Map<String, Object> data) {
        NotificationLog entry = new NotificationLog();
        entry.setUserId(userId);
        entry.setAppointmentId(appointmentId);
        entry.setType(type.name());
        entry.setChannel(Channel.EMAIL);
        entry.setRecipient(NO_RECIPIENT);
        try {
            Optional<Contact> found;
            try {
                found = auth.contact(userId);
            } catch (RestClientException e) {
                return save(entry, SendResult.failed("Contact lookup failed: " + e.getMessage()));
            }
            if (found.isEmpty()) {
                return save(entry, SendResult.failed("Unknown user"));
            }
            Contact contact = found.get();
            Optional<Channel> channel = ChannelPolicy.choose(type, contact.email(), contact.phone());
            if (channel.isEmpty()) {
                if (ChannelPolicy.isDeliverableEmail(contact.email())) {
                    entry.setRecipient(contact.email());
                }
                return save(entry, SendResult.failed("No deliverable email or phone"));
            }
            entry.setChannel(channel.get());

            String to;
            if (channel.get() == Channel.SMS) {
                to = PhoneNumbers.toE164(contact.phone(), defaultCountryCode);
                if (to == null) {
                    entry.setRecipient(contact.phone());
                    return save(entry, SendResult.failed("Phone number can't be converted to E.164"));
                }
            } else {
                to = contact.email();
            }
            entry.setRecipient(to);

            MessageTemplates.Rendered message = templates.render(type, channel.get(), contact.fullName(), appointmentId, data);
            entry.setSubject(message.subject());

            SendResult result = send(channel.get(), to, message);
            if (result.retryable()) {
                sleep(retryDelay);
                result = send(channel.get(), to, message);
            }
            return save(entry, result);
        } catch (RuntimeException e) {
            return save(entry, SendResult.failed(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private SendResult send(Channel channel, String to, MessageTemplates.Rendered message) {
        return channel == Channel.EMAIL
                ? email.send(to, message.subject(), message.body())
                : sms.send(to, message.body());
    }

    private Status save(NotificationLog entry, SendResult result) {
        entry.setStatus(result.status());
        entry.setProviderId(result.providerId());
        entry.setError(result.error());
        entry.setRecipient(clip(entry.getRecipient(), 254));
        entry.setSubject(clip(entry.getSubject(), 255));
        if (result.status() == Status.FAILED) {
            log.warn("Notification {} for user {} via {} failed: {}", entry.getType(), entry.getUserId(),
                    entry.getChannel(), result.error());
        } else {
            log.info("Notification {} for user {} via {}: {}", entry.getType(), entry.getUserId(),
                    entry.getChannel(), result.status());
        }
        try {
            logs.save(entry);
        } catch (RuntimeException e) {
            // The message may have gone out; losing its log row must not hide that from the caller.
            log.error("Could not save the notification log row for {} / user {}", entry.getType(), entry.getUserId(), e);
        }
        return result.status();
    }

    private static String clip(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
