package lk.doh.service;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import lk.doh.config.NotificationProperties;
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.PublicEventResponse;
import lk.doh.entity.EventConfig;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides live authoritative campaign configuration to the public website without exposing donor
 * details or provider secrets.
 */
@Service
public class PublicEventService {

    private static final String DEFAULT_ZONE = "Asia/Colombo";

    private final EventConfigRepository eventConfigRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final RegistrationProperties registrationProperties;
    private final NotificationProperties notificationProperties;

    public PublicEventService(
        EventConfigRepository eventConfigRepository,
        TimeSlotRepository timeSlotRepository,
        RegistrationProperties registrationProperties,
        NotificationProperties notificationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.registrationProperties = registrationProperties;
        this.notificationProperties = notificationProperties;
    }

    @Transactional(readOnly = true)
    public PublicEventResponse getPublicEventInfo() {
        int editionYear = registrationProperties.getEditionYear();
        EventConfig event = eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseThrow(
                () ->
                    new EventNotConfiguredException(
                        "Campaign edition " + editionYear + " is not configured."
                    )
            );

        ZoneId zoneId = resolveZone(event.getTimeZone());
        Instant now = Instant.now();
        Instant deadline = event.getRegistrationDeadline();
        boolean deadlinePassed = deadline != null && !now.isBefore(deadline);
        boolean registrationCurrentlyOpen = event.isRegistrationOpen() && !deadlinePassed;

        String closedReason = null;
        if (!event.isRegistrationOpen()) {
            closedReason = "Donor registration is currently closed by FCSC — SLIIT.";
        } else if (deadlinePassed) {
            closedReason = "The donor registration deadline has passed and submissions are closed.";
        }

        String countdownTargetIso = null;
        if (event.getEventDate() != null) {
            LocalTime anchorTime =
                event.getStartTime() != null ? event.getStartTime() : LocalTime.MIDNIGHT;
            countdownTargetIso = ZonedDateTime.of(event.getEventDate(), anchorTime, zoneId)
                .toOffsetDateTime()
                .toString();
        }

        long activeSlots = timeSlotRepository.countByEventIdAndActiveTrue(event.getId());
        long totalCapacity = timeSlotRepository.sumActiveCapacityByEventId(event.getId());
        long totalAllocated = timeSlotRepository.sumActiveAllocatedByEventId(event.getId());
        long remainingCapacity = Math.max(0L, totalCapacity - totalAllocated);

        String contactEmail = firstNonBlank(
            event.getPublicContactEmail(),
            notificationProperties.getSupport().getEmail()
        );
        String contactPhone = firstNonBlank(
            event.getPublicContactPhone(),
            notificationProperties.getSupport().getPhone()
        );

        return new PublicEventResponse(
            event.getEditionYear(),
            event.getEventName(),
            event.getEventDate(),
            event.getStartTime(),
            event.getEndTime(),
            event.getVenue(),
            event.getVenueAddress(),
            zoneId.getId(),
            event.getScheduleStatus().name(),
            contactEmail,
            contactPhone,
            event.getNotes(),
            event.isRegistrationOpen(),
            deadline,
            registrationCurrentlyOpen,
            closedReason,
            event.getRegistrationAnnouncement(),
            event.isAutoSlotAllocationEnabled(),
            activeSlots,
            remainingCapacity,
            countdownTargetIso
        );
    }

    private ZoneId resolveZone(String rawZone) {
        if (rawZone == null || rawZone.isBlank()) {
            return ZoneId.of(DEFAULT_ZONE);
        }
        try {
            return ZoneId.of(rawZone.trim());
        } catch (Exception ex) {
            return ZoneId.of(DEFAULT_ZONE);
        }
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }
}
