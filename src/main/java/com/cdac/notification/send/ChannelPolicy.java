package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Channel;

import java.util.Locale;
import java.util.Optional;

/**
 * Email or SMS? (FR-NOT-2; design 9.7 step 2). Pure, unit tested in {@code ChannelPolicyTest}.
 *
 * <p>Patients registered by phone have the placeholder address {@code p-<24 hex>@phone.medicare.invalid}.
 * It is never deliverable, so they get SMS. Everyone else gets email. Never "fix" the placeholder into a
 * real address, and never send to it.
 */
public final class ChannelPolicy {

    public static final String PLACEHOLDER_DOMAIN = "@phone.medicare.invalid";

    private ChannelPolicy() {
    }

    public static boolean isDeliverableEmail(String email) {
        return email != null && !email.isBlank()
                && !email.toLowerCase(Locale.ROOT).endsWith(PLACEHOLDER_DOMAIN);
    }

    /** The channel to use, or empty if the user can't be reached for this type. */
    public static Optional<Channel> choose(NotificationType type, String email, String phone) {
        if (isDeliverableEmail(email)) {
            return Optional.of(Channel.EMAIL);
        }
        if (!type.emailOnly() && phone != null && !phone.isBlank()) {
            return Optional.of(Channel.SMS);
        }
        return Optional.empty();
    }
}
