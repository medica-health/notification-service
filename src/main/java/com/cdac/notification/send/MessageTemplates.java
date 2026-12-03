package com.cdac.notification.send;

import com.cdac.notification.common.ApiException;
import com.cdac.notification.log.NotificationLog.Channel;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Renders the subject and body for each {@link NotificationType} (design 9.7 step 1).
 *
 * <p>TODO: one method per type, producing
 * <ul>
 *   <li>EMAIL: a subject and a short HTML body (plain inline styles; the MediCare name; links built from
 *       {@code app.mail.app-base-url}, e.g. {@code /patient/appointments/{id}});</li>
 *   <li>SMS: one plain-text message under 320 characters (two segments), no links to verify/reset pages.</li>
 * </ul>
 * Times are rendered in the clinic's zone ({@code data.clinicTimezone}), e.g. "Mon 7 Dec, 9:00 AM IST"
 * (SRS 2.6). Escape every value inserted into HTML. Port the wording from express-api's notification text
 * so existing users see the same messages.
 */
@Component
public class MessageTemplates {

    public Rendered render(NotificationType type, Channel channel, String recipientName, Map<String, Object> data) {
        throw ApiException.notImplemented("FR-NOT-1 templates");
    }

    /** {@code subject} is null for SMS. */
    public record Rendered(String subject, String body) {
    }
}
