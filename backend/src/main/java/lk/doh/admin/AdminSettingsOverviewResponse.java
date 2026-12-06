package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Unified, secret-free configuration overview powering all six sections of {@code /admin/settings}.
 */
public record AdminSettingsOverviewResponse(
    EventSettingsView eventSettings,
    RegistrationSettingsView registrationSettings,
    NotificationsSettingsView notifications,
    SecurityProfileView security,
    List<StaffAccountView> staffAccounts,
    DataAndAuditView dataAndAudit
) {

    public record EventSettingsView(
        int editionYear,
        String eventName,
        LocalDate eventDate,
        LocalTime startTime,
        LocalTime endTime,
        String venue,
        String venueAddress,
        String timeZone,
        String scheduleStatus,
        String publicContactEmail,
        String publicContactPhone,
        String notes,
        long assignedDonorsCount,
        long previouslyNotifiedCount,
        boolean operatingHoursLocked,
        long version
    ) {}

    public record RegistrationSettingsView(
        boolean registrationOpen,
        Instant registrationDeadline,
        String registrationAnnouncement,
        boolean autoSlotAllocationEnabled,
        boolean currentlyOpenEffective
    ) {}

    public record ChannelJobMetrics(
        long queued,
        long pending,
        long processing,
        long sent,
        long delivered,
        long failed,
        long deliveryDisabled,
        long cancelled
    ) {}

    public record NotificationsSettingsView(
        boolean emailConfigured,
        String emailProvider,
        String emailFromAddress,
        String emailFromName,
        String emailReplyTo,
        String smtpHost,
        int smtpPort,
        boolean smsConfigured,
        String smsProvider,
        boolean smsEnabled,
        String smsSenderId,
        boolean schedulerEnabled,
        int reminderDaysBeforeEvent,
        int maxRetries,
        ChannelJobMetrics emailMetrics,
        ChannelJobMetrics smsMetrics,
        String emailPreviewSubject,
        String emailPreviewBody,
        String smsPreviewBody
    ) {}

    public record SecurityProfileView(
        UUID id,
        String email,
        String fullName,
        String role,
        String accessLevel,
        Instant lastLoginAt,
        Instant createdAt
    ) {}

    public record StaffAccountView(
        UUID id,
        String email,
        String fullName,
        String role,
        String accessLevel,
        boolean active,
        Instant lastLoginAt,
        Instant createdAt
    ) {}

    public record AuditFeedEntry(
        UUID id,
        String source,
        String category,
        String action,
        String actorEmail,
        String summary,
        Instant occurredAt
    ) {}

    public record DataAndAuditView(
        GoogleSheetsStatusResponse googleSheetsStatus,
        long totalRegisteredDonors,
        long totalCheckIns,
        List<AuditFeedEntry> recentAudits
    ) {}
}
