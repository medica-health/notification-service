package com.cdac.notification.send;

import com.cdac.notification.log.NotificationLog.Channel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Renders the subject and body for each {@link NotificationType} (design 9.7 step 1).
 *
 * <ul>
 *   <li>EMAIL: a subject and a short HTML body with inline styles. Every inserted value is HTML-escaped.</li>
 *   <li>SMS: one plain-text message of at most {@value #SMS_MAX} characters (two segments).</li>
 * </ul>
 * Times are shown in the clinic's zone ({@code data.clinicTimezone}, else {@code app.default-timezone}),
 * e.g. "Mon 7 Dec, 9:00 AM IST" (SRS 2.6).
 *
 * <p>Links sent by callers ({@code data.link}) must start with {@code APP_BASE_URL}: anything else is
 * refused, so a bad caller can't use MediCare's sender to mail someone a foreign link.
 */
@Component
public class MessageTemplates {

    static final int SMS_MAX = 320;
    private static final String BRAND = "MediCare";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a z", Locale.ENGLISH);

    private final String baseUrl;
    private final ZoneId defaultZone;

    public MessageTemplates(@Value("${app.mail.app-base-url}") String baseUrl,
                            @Value("${app.default-timezone:Asia/Kolkata}") String defaultZone) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.defaultZone = ZoneId.of(defaultZone);
    }

    /**
     * @throws IllegalArgumentException if a link-type message has no link, or a link outside {@code APP_BASE_URL}
     */
    public Rendered render(NotificationType type, Channel channel, String recipientName, UUID appointmentId,
                           Map<String, Object> data) {
        Message m = message(type, appointmentId, data == null ? Map.of() : data);
        return channel == Channel.EMAIL
                ? new Rendered(m.subject(), html(recipientName, m))
                : new Rendered(null, sms(m.sms()));
    }

    /** {@code subject} is null for SMS. */
    public record Rendered(String subject, String body) {
    }

    /** One message's content, before it is laid out for a channel. {@code details} are label/value rows. */
    private record Message(String subject, List<String> paragraphs, Map<String, String> details,
                           String actionLabel, String actionUrl, String sms) {
    }

    private Message message(NotificationType type, UUID appointmentId, Map<String, Object> data) {
        return switch (type) {
            case EMAIL_VERIFICATION -> new Message("Verify your " + BRAND + " email",
                    List.of("Thanks for signing up. Please confirm your email address to finish setting up your account.",
                            "This link expires in 24 hours. If you didn't create an account, you can ignore this email."),
                    Map.of(), "Verify email", link(data),
                    BRAND + ": verify your email using the link we sent to your inbox.");
            case PASSWORD_RESET -> new Message("Reset your " + BRAND + " password",
                    List.of("We received a request to reset your password.",
                            "This link expires in 30 minutes. If you didn't ask for it, ignore this email: your password won't change."),
                    Map.of(), "Reset password", link(data),
                    BRAND + ": use the link we emailed you to reset your password.");
            case ACCOUNT_CREATED -> new Message("Your " + BRAND + " account is ready",
                    List.of("An administrator has created a " + BRAND + " account for you.",
                            "Choose a password to sign in. This link expires in 72 hours."),
                    Map.of(), "Set your password", link(data),
                    BRAND + ": your account is ready. Use the link we emailed you to set a password.");
            case DOCTOR_APPROVED -> new Message("Your doctor profile is approved",
                    List.of("Your " + BRAND + " doctor profile has been verified. Patients can now find you and book appointments."),
                    Map.of(), "Open your dashboard", baseUrl + "/doctor",
                    BRAND + ": your doctor profile is approved. Patients can now book appointments with you.");
            case DOCTOR_REJECTED -> {
                String reason = text(data, "reason");
                List<String> p = new ArrayList<>();
                p.add("We couldn't verify your " + BRAND + " doctor profile yet.");
                p.add("Please update your profile and submit it again.");
                yield new Message("Your doctor profile needs changes", p,
                        reason == null ? Map.of() : Map.of("Reason", reason),
                        "Update your profile", baseUrl + "/doctor/profile",
                        BRAND + ": we couldn't verify your doctor profile"
                                + (reason == null ? "." : ": " + reason + ".") + " Please update it and resubmit.");
            }
            case APPOINTMENT_BOOKED -> {
                Appt a = appt(data, "startAt");
                yield new Message("Appointment booked with " + a.doctor() + ", " + a.when(),
                        List.of("Your appointment is booked."), a.details(), "View appointment",
                        appointmentUrl(appointmentId),
                        BRAND + ": appointment booked with " + a.doctor() + " on " + a.when() + a.at() + ".");
            }
            case APPOINTMENT_CANCELLED -> {
                Appt a = appt(data, "startAt");
                String reason = text(data, "cancelReason");
                Map<String, String> details = new LinkedHashMap<>(a.details());
                if (reason != null) {
                    details.put("Reason", reason);
                }
                yield new Message("Appointment cancelled: " + a.doctor() + ", " + a.when(),
                        List.of("Your appointment with " + a.doctor() + " on " + a.when() + " has been cancelled."),
                        details, "Book another appointment", baseUrl + "/patient/book",
                        BRAND + ": your appointment with " + a.doctor() + " on " + a.when() + " is cancelled"
                                + (reason == null ? "." : ": " + reason + "."));
            }
            case APPOINTMENT_RESCHEDULED -> {
                Appt a = appt(data, "startAt");
                String previous = when(data.get("previousStartAt"), a.zone());
                Map<String, String> details = new LinkedHashMap<>(a.details());
                if (previous != null) {
                    details.put("Previously", previous);
                }
                yield new Message("Appointment rescheduled: " + a.doctor() + ", " + a.when(),
                        List.of("Your appointment with " + a.doctor() + " has moved to " + a.when() + "."),
                        details, "View appointment", appointmentUrl(appointmentId),
                        BRAND + ": your appointment with " + a.doctor() + " has moved to " + a.when() + a.at() + ".");
            }
            case APPOINTMENT_REMINDER -> {
                Appt a = appt(data, "startAt");
                yield new Message("Reminder: appointment with " + a.doctor() + ", " + a.when(),
                        List.of("This is a reminder of your appointment with " + a.doctor() + " on " + a.when() + ".",
                                "If you can't make it, please cancel or reschedule so someone else can have the slot."),
                        a.details(), "View appointment", appointmentUrl(appointmentId),
                        BRAND + " reminder: appointment with " + a.doctor() + " on " + a.when() + a.at() + ".");
            }
        };
    }

    /** The appointment fields shared by the appointment messages. {@code at} is " at Clinic" or "". */
    private record Appt(String doctor, String when, String at, ZoneId zone, Map<String, String> details) {
    }

    private Appt appt(Map<String, Object> data, String startKey) {
        ZoneId zone = zone(text(data, "clinicTimezone"));
        String doctor = doctorName(text(data, "doctorName"));
        String when = when(data.get(startKey), zone);
        String clinic = text(data, "clinicName");
        String address = text(data, "clinicAddress");
        Map<String, String> details = new LinkedHashMap<>();
        details.put("Doctor", doctor);
        if (when != null) {
            details.put("When", when);
        }
        if (clinic != null) {
            details.put("Clinic", clinic);
        }
        if (address != null) {
            details.put("Address", address);
        }
        return new Appt(doctor, when == null ? "the booked time" : when, clinic == null ? "" : " at " + clinic,
                zone, details);
    }

    private ZoneId zone(String id) {
        if (id != null) {
            try {
                return ZoneId.of(id);
            } catch (DateTimeException ignored) {
                // fall through to the default zone
            }
        }
        return defaultZone;
    }

    /** Accepts an ISO instant or offset date-time; returns null if missing, the raw text if unparseable. */
    static String when(Object value, ZoneId zone) {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        String s = value.toString().trim();
        Instant instant;
        try {
            instant = Instant.parse(s);
        } catch (DateTimeException e) {
            try {
                instant = OffsetDateTime.parse(s).toInstant();
            } catch (DateTimeException e2) {
                return s;
            }
        }
        return WHEN.format(instant.atZone(zone));
    }

    private static String doctorName(String name) {
        if (name == null) {
            return "your doctor";
        }
        return name.matches("(?i)^dr\\.?\\s.*") ? name : "Dr " + name;
    }

    private String link(Map<String, Object> data) {
        String link = text(data, "link");
        if (link == null || !link.startsWith(baseUrl + "/")) {
            throw new IllegalArgumentException("data.link is missing or not on APP_BASE_URL");
        }
        return link;
    }

    private String appointmentUrl(UUID appointmentId) {
        return baseUrl + "/patient/appointments" + (appointmentId == null ? "" : "/" + appointmentId);
    }

    private static String text(Map<String, Object> data, String key) {
        Object v = data.get(key);
        return v == null || v.toString().isBlank() ? null : v.toString().trim();
    }

    private static String sms(String text) {
        return text.length() <= SMS_MAX ? text : text.substring(0, SMS_MAX - 3) + "...";
    }

    private static String html(String recipientName, Message m) {
        StringBuilder b = new StringBuilder(1024);
        b.append("<!doctype html><html><body style=\"margin:0;padding:24px;background:#f4f6f8;")
                .append("font-family:Arial,Helvetica,sans-serif;color:#1f2933;\">")
                .append("<div style=\"max-width:560px;margin:0 auto;background:#ffffff;border-radius:8px;padding:32px;\">")
                .append("<div style=\"font-size:20px;font-weight:bold;color:#0f766e;margin-bottom:24px;\">")
                .append(BRAND).append("</div>")
                .append("<p style=\"margin:0 0 16px;\">Hi")
                .append(recipientName == null || recipientName.isBlank() ? "" : " " + esc(recipientName.trim()))
                .append(",</p>");
        for (String p : m.paragraphs()) {
            b.append("<p style=\"margin:0 0 16px;line-height:1.5;\">").append(esc(p)).append("</p>");
        }
        if (!m.details().isEmpty()) {
            b.append("<table style=\"border-collapse:collapse;margin:0 0 16px;\">");
            m.details().forEach((label, value) -> b
                    .append("<tr><td style=\"padding:4px 16px 4px 0;color:#52606d;vertical-align:top;\">")
                    .append(esc(label)).append("</td><td style=\"padding:4px 0;\">").append(esc(value))
                    .append("</td></tr>"));
            b.append("</table>");
        }
        if (m.actionUrl() != null) {
            b.append("<p style=\"margin:24px 0;\"><a href=\"").append(esc(m.actionUrl()))
                    .append("\" style=\"background:#0f766e;color:#ffffff;text-decoration:none;padding:12px 20px;")
                    .append("border-radius:6px;display:inline-block;\">").append(esc(m.actionLabel())).append("</a></p>")
                    .append("<p style=\"margin:0 0 16px;font-size:12px;color:#52606d;word-break:break-all;\">")
                    .append("If the button doesn't work, open this link: ").append(esc(m.actionUrl())).append("</p>");
        }
        b.append("<p style=\"margin:24px 0 0;font-size:12px;color:#7b8794;\">This is an automated message from ")
                .append(BRAND).append(". Please don't reply with medical questions.</p>")
                .append("</div></body></html>");
        return b.toString();
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s, "UTF-8");
    }
}
