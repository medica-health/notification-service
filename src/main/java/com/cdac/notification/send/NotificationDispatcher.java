package com.cdac.notification.send;

import com.cdac.notification.client.AuthServiceClient;
import com.cdac.notification.common.ApiException;
import com.cdac.notification.log.NotificationLogRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Sends one notification and logs it (design 9.7, FR-NOT-1, 2, 4).
 *
 * <p>TODO:
 * <ol>
 *   <li>{@code auth.contact(userId)}: email, phone, full name. Unknown user: log FAILED "Unknown user" and stop.</li>
 *   <li>{@code ChannelPolicy.choose(type, email, phone)}. Empty: log FAILED "No deliverable email or phone".</li>
 *   <li>{@code templates.render(type, channel, name, data)}.</li>
 *   <li>Send with {@link ResendEmailSender} or {@link TwilioSmsSender}; both return SKIPPED without keys.</li>
 *   <li>Save a {@code NotificationLog} with type, channel, recipient, subject, status, providerId, error.
 *       Never log the body: it can contain reset links or appointment details.</li>
 * </ol>
 * Runs asynchronously so the internal endpoint answers 202 at once; callers never wait on providers.
 * (Add {@code @EnableAsync} and a bounded executor when implementing; consider one retry on FAILED.)
 */
@Service
public class NotificationDispatcher {

    private final AuthServiceClient auth;
    private final MessageTemplates templates;
    private final ResendEmailSender email;
    private final TwilioSmsSender sms;
    private final NotificationLogRepository log;

    public NotificationDispatcher(AuthServiceClient auth, MessageTemplates templates, ResendEmailSender email,
                                  TwilioSmsSender sms, NotificationLogRepository log) {
        this.auth = auth;
        this.templates = templates;
        this.email = email;
        this.sms = sms;
        this.log = log;
    }

    @Async
    public void dispatch(NotificationType type, UUID userId, UUID appointmentId, Map<String, Object> data) {
        throw ApiException.notImplemented("FR-NOT-1, FR-NOT-2, FR-NOT-4");
    }
}
