package lk.doh.admin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lk.doh.admin.AdminRecentRegistrationsResponse.RecentDonorItem;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes real PostgreSQL dashboard statistics and privacy-preserving recent registration rows.
 */
@Service
public class AdminDashboardService {

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final QrTicketRepository qrTicketRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final RegistrationProperties registrationProperties;

    public AdminDashboardService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        QrTicketRepository qrTicketRepository,
        TimeSlotRepository timeSlotRepository,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.qrTicketRepository = qrTicketRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.registrationProperties = registrationProperties;
    }

    @Transactional(readOnly = true)
    public AdminDashboardOverviewResponse getOverview() {
        EventConfig event = requireActiveEvent();
        UUID eventId = event.getId();

        long totalRegisteredDonors = donorRegistrationRepository.countByEventId(eventId);
        long confirmedDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.CONFIRMED
        );
        long pendingSlotDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.PENDING_SLOT
        );
        long waitlistedDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.WAITLISTED
        );
        long cancelledDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.CANCELLED
        );

        long ticketCheckedIn = qrTicketRepository.countByEventIdAndStatus(
            eventId,
            TicketStatus.CHECKED_IN
        );
        long registrationCheckedIn = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.CHECKED_IN
        );
        long checkedInDonors = Math.max(ticketCheckedIn, registrationCheckedIn);

        long activeNonCancelled = donorRegistrationRepository.countByEventIdAndStatusNot(
            eventId,
            RegistrationStatus.CANCELLED
        );
        long awaitingCheckInDonors = Math.max(0L, activeNonCancelled - checkedInDonors);

        long activeTimeSlotCount = timeSlotRepository.countByEventIdAndActiveTrue(eventId);
        long totalSlotCapacity = timeSlotRepository.sumActiveCapacityByEventId(eventId);
        long totalSlotAllocated = timeSlotRepository.sumActiveAllocatedByEventId(eventId);

        return new AdminDashboardOverviewResponse(
            event.getEditionYear(),
            event.getEventName(),
            event.getEventDate(),
            event.getStartTime(),
            event.getEndTime(),
            event.getVenue(),
            event.isRegistrationOpen(),
            event.isAutoSlotAllocationEnabled(),
            event.getNotes(),
            totalRegisteredDonors,
            checkedInDonors,
            awaitingCheckInDonors,
            pendingSlotDonors,
            confirmedDonors,
            waitlistedDonors,
            cancelledDonors,
            checkedInDonors > 0,
            activeTimeSlotCount,
            totalSlotCapacity,
            totalSlotAllocated
        );
    }

    @Transactional(readOnly = true)
    public AdminRecentRegistrationsResponse getRecentRegistrations(int page, int size) {
        EventConfig event = requireActiveEvent();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        Page<DonorRegistration> registrationPage =
            donorRegistrationRepository.findByEventIdOrderByCreatedAtDesc(
                event.getId(),
                PageRequest.of(safePage, safeSize)
            );

        List<UUID> registrationIds = registrationPage
            .getContent()
            .stream()
            .map(DonorRegistration::getId)
            .toList();

        Map<UUID, QrTicket> ticketsByRegId = registrationIds.isEmpty()
            ? Map.of()
            : qrTicketRepository
                .findByDonorRegistrationIdIn(registrationIds)
                .stream()
                .collect(
                    Collectors.toMap(
                        qt -> qt.getDonorRegistration().getId(),
                        Function.identity(),
                        (a, b) -> a
                    )
                );

        List<RecentDonorItem> items = registrationPage
            .getContent()
            .stream()
            .map(reg -> AdminDonorViewMapper.toRecentItem(reg, ticketsByRegId.get(reg.getId())))
            .toList();

        return new AdminRecentRegistrationsResponse(
            items,
            registrationPage.getNumber(),
            registrationPage.getSize(),
            registrationPage.getTotalElements(),
            registrationPage.getTotalPages()
        );
    }

    private EventConfig requireActiveEvent() {
        int editionYear = registrationProperties.getEditionYear();
        return eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign edition " + editionYear + " is not configured."
                    )
            );
    }
}

