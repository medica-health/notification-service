package com.cdac.notification.send;

/**
 * Every message MediCare sends (FR-NOT-1, 3) and which service triggers it. The template for each
 * lives in {@link MessageTemplates}.
 */
public enum NotificationType {
    /** auth-service, after registration. data: {@code link} (verify-email URL with the token). */
    EMAIL_VERIFICATION,
    /** auth-service, forgot password. data: {@code link} (reset-password URL, 30-minute token). */
    PASSWORD_RESET,
    /** auth-service, admin-created account without a password. data: {@code link}. */
    ACCOUNT_CREATED,
    /** clinic-doctor-service, FR-DOC-3. */
    DOCTOR_APPROVED,
    /** clinic-doctor-service, FR-DOC-3. data: {@code reason}. */
    DOCTOR_REJECTED,
    /** appointment-service. data: doctorName, clinicName, clinicAddress, startAt, clinicTimezone. */
    APPOINTMENT_BOOKED,
    /** appointment-service. data: as BOOKED plus {@code cancelReason}. */
    APPOINTMENT_CANCELLED,
    /** appointment-service. data: as BOOKED plus {@code previousStartAt}. */
    APPOINTMENT_RESCHEDULED,
    /** the reminder job here, 24 h before (FR-NOT-3). */
    APPOINTMENT_REMINDER;

    /** Messages that must go to a real email address (they contain a link the user must open). */
    public boolean emailOnly() {
        return this == EMAIL_VERIFICATION || this == PASSWORD_RESET || this == ACCOUNT_CREATED;
    }
}
