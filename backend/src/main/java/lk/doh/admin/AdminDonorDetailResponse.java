package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.Faculty;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.Semester;
import lk.doh.entity.TicketStatus;

/**
 * Detailed authorized organizer view for a single donor registration (never includes token hashes).
 */
public record AdminDonorDetailResponse(
    UUID registrationId,
    String registrationReference,
    String fullName,
    String email,
    String phone,
    LocalDate dateOfBirth,
    BloodGroup bloodGroup,
    boolean sliitStudent,
    String itNumber,
    Faculty faculty,
    AcademicYear academicYear,
    Semester semester,
    RegistrationStatus registrationStatus,
    String slotAssignmentStatus,
    UUID assignedSlotId,
    String assignedSlotLabel,
    Instant assignedSlotStartTime,
    Instant assignedSlotEndTime,
    LocalDate eventDate,
    String eventVenue,
    int appointmentVersion,
    boolean previouslyNotified,
    boolean pendingUpdatedNotification,
    String qrTicketReference,
    TicketStatus qrTicketStatus,
    Instant qrTicketIssuedAt,
    String checkInStatus,
    Instant checkedInAt,
    Instant registeredAt,
    List<SlotAuditEntry> slotChangeHistory
) {

    public record SlotAuditEntry(
        UUID auditId,
        UUID previousSlotId,
        String previousSlotLabel,
        UUID newSlotId,
        String newSlotLabel,
        String adminEmail,
        String reason,
        int appointmentVersion,
        Instant changedAt
    ) {}
}

