package lk.doh.admin;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;

/**
 * Paginated Donor Management listing response.
 */
public record AdminDonorListResponse(
    List<DonorListItem> items,
    int page,
    int size,
    long totalItems,
    int totalPages
) {

    public record DonorListItem(
        UUID registrationId,
        String registrationReference,
        String donorName,
        String itNumber,
        Instant registeredAt,
        RegistrationStatus registrationStatus,
        String slotAssignmentStatus,
        String assignedSlotLabel,
        Instant assignedSlotStartTime,
        Instant assignedSlotEndTime,
        String qrTicketReference,
        TicketStatus qrTicketStatus,
        String checkInStatus,
        Instant checkedInAt
    ) {}
}
