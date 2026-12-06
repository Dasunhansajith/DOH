package lk.doh.admin;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lk.doh.admin.AdminTimeSlotOverviewResponse.TimeSlotView;
import lk.doh.admin.AllocationPreviewResponse.DonorAllocationPreviewItem;
import lk.doh.admin.AllocationPreviewResponse.SlotAllocationProjection;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.notification.NotificationQueueService;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.TimeSlotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages event schedule drafts/confirmations, 30-minute time slot generation, safe capacity
 * adjustments, and explicit idempotent allocation of PENDING_SLOT and WAITLISTED donors.
 */
@Service
public class AdminTimeSlotService {

    private static final DateTimeFormatter LABEL_TIME_FMT =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final int MAX_PREVIEW_DONORS = 50;
    private static final Set<NotificationType> APPOINTMENT_NOTIFICATION_TYPES = EnumSet.of(
        NotificationType.REGISTRATION_CONFIRMATION,
        NotificationType.TIME_SLOT_ASSIGNED,
        NotificationType.TIME_SLOT_CHANGED,
        NotificationType.EVENT_DETAILS_UPDATED,
        NotificationType.APPOINTMENT_CONFIRMED
    );
    private static final Set<NotificationType> DATE_SENSITIVE_TYPES = EnumSet.of(
        NotificationType.REGISTRATION_CONFIRMATION,
        NotificationType.TIME_SLOT_ASSIGNED,
        NotificationType.TIME_SLOT_CHANGED,
        NotificationType.EVENT_DETAILS_UPDATED,
        NotificationType.APPOINTMENT_CONFIRMED,
        NotificationType.DONATION_REMINDER
    );

    private final EventConfigRepository eventConfigRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final NotificationQueueService notificationQueueService;
    private final RegistrationProperties registrationProperties;

    public AdminTimeSlotService(
        EventConfigRepository eventConfigRepository,
        TimeSlotRepository timeSlotRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        NotificationJobRepository notificationJobRepository,
        NotificationQueueService notificationQueueService,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.notificationQueueService = notificationQueueService;
        this.registrationProperties = registrationProperties;
    }

    @Transactional(readOnly = true)
    public AdminTimeSlotOverviewResponse getOverview() {
        EventConfig event = requireActiveEvent();
        UUID eventId = event.getId();

        List<TimeSlot> slots =
            timeSlotRepository.findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(eventId);
        List<TimeSlotView> slotViews = slots.stream().map(this::toSlotView).toList();

        long totalCapacity = 0;
        long totalAllocated = 0;
        long totalAvailableSeats = 0;
        for (TimeSlot slot : slots) {
            if (slot.isActive()) {
                int cap = slot.getMaxCapacity();
                int alloc = slot.getAllocatedCount();
                totalCapacity += cap;
                totalAllocated += alloc;
                totalAvailableSeats += Math.max(0, cap - alloc);
            }
        }

        long totalRegisteredDonors = donorRegistrationRepository.countByEventIdAndStatusNot(
            eventId,
            RegistrationStatus.DELETED
        );
        long assignedDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.CONFIRMED
        );
        long checkedInDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.CHECKED_IN
        );
        long pendingDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.PENDING_SLOT
        );
        long waitlistedDonors = donorRegistrationRepository.countByEventIdAndStatus(
            eventId,
            RegistrationStatus.WAITLISTED
        );

        long previouslyNotified = notificationJobRepository.countPreviouslyNotifiedDonors(
            eventId,
            APPOINTMENT_NOTIFICATION_TYPES
        );
        long needingUpdatedNotification =
            notificationJobRepository.countDonorsNeedingUpdatedNotification(
                eventId,
                APPOINTMENT_NOTIFICATION_TYPES
            );

        return new AdminTimeSlotOverviewResponse(
            event.getEditionYear(),
            event.getEventName(),
            event.getEventDate(),
            event.getVenue(),
            event.getVenueAddress(),
            event.getStartTime(),
            event.getEndTime(),
            event.getTimeZone(),
            event.getSlotDurationMinutes(),
            event.getDefaultSlotCapacity(),
            event.getScheduleStatus(),
            event.getScheduleConfirmedAt(),
            event.isRegistrationOpen(),
            totalRegisteredDonors,
            assignedDonors + checkedInDonors,
            pendingDonors,
            waitlistedDonors,
            totalCapacity,
            totalAllocated,
            totalAvailableSeats,
            previouslyNotified,
            needingUpdatedNotification,
            slotViews
        );
    }

    @Transactional(readOnly = true)
    public EventDateChangeImpactResponse previewDateChangeImpact(LocalDate newEventDate) {
        EventConfig event = requireActiveEvent();
        UUID eventId = event.getId();
        long assigned =
            donorRegistrationRepository.countByEventIdAndStatus(
                eventId,
                RegistrationStatus.CONFIRMED
            )
                + donorRegistrationRepository.countByEventIdAndStatus(
                    eventId,
                    RegistrationStatus.CHECKED_IN
                );
        long previouslyNotified = notificationJobRepository.countPreviouslyNotifiedDonors(
            eventId,
            APPOINTMENT_NOTIFICATION_TYPES
        );
        return new EventDateChangeImpactResponse(
            event.getEventDate(),
            newEventDate,
            assigned,
            previouslyNotified
        );
    }

    @Transactional
    public AdminTimeSlotOverviewResponse saveDraft(AdminSlotEventConfigRequest request) {
        EventConfig event = requireActiveEvent();
        ZoneId zoneId = resolveValidZone(request.timeZone());

        if (
            request.startTime() != null
                && request.endTime() != null
                && !request.endTime().isAfter(request.startTime())
        ) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "INVALID_EVENT_HOURS",
                "Event end time must be after the start time."
            );
        }

        if (
            event.getScheduleStatus() == EventScheduleStatus.CONFIRMED
                && request.eventDate() == null
        ) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Confirmed event date cannot be cleared."
            );
        }

        long currentlyAllocated = timeSlotRepository.sumActiveAllocatedByEventId(event.getId());
        boolean operatingWindowChanged =
            !Objects.equals(event.getStartTime(), request.startTime())
                || !Objects.equals(event.getEndTime(), request.endTime())
                || (request.slotDurationMinutes() != null
                    && !Objects.equals(event.getSlotDurationMinutes(), request.slotDurationMinutes()))
                || !Objects.equals(resolveValidZone(event.getTimeZone()), zoneId);

        if (currentlyAllocated > 0 && operatingWindowChanged) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "SLOTS_ALREADY_ALLOCATED",
                "Cannot change operating hours or slot duration while donors are already assigned to time slots."
            );
        }

        boolean eventDateChanged = !Objects.equals(event.getEventDate(), request.eventDate());

        event.setEventName(request.eventName().trim());
        event.setEventDate(request.eventDate());
        event.setVenue(trimToNull(request.venue()));
        event.setVenueAddress(trimToNull(request.venueAddress()));
        event.setStartTime(request.startTime());
        event.setEndTime(request.endTime());
        event.setTimeZone(zoneId.getId());
        if (request.slotDurationMinutes() != null) {
            event.setSlotDurationMinutes(request.slotDurationMinutes());
        }
        if (request.defaultSlotCapacity() != null) {
            event.setDefaultSlotCapacity(request.defaultSlotCapacity());
        }
        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            event.setScheduleStatus(EventScheduleStatus.DRAFT);
        }

        eventConfigRepository.saveAndFlush(event);

        if (eventDateChanged && request.eventDate() != null) {
            List<TimeSlot> existingSlots = timeSlotRepository.findAllActiveForUpdate(event.getId());
            if (!existingSlots.isEmpty()) {
                for (TimeSlot slot : existingSlots) {
                    LocalTime slotStartLocal = slot.getStartTime().atZone(zoneId).toLocalTime();
                    LocalTime slotEndLocal = slot.getEndTime().atZone(zoneId).toLocalTime();
                    slot.setStartTime(ZonedDateTime.of(request.eventDate(), slotStartLocal, zoneId).toInstant());
                    slot.setEndTime(ZonedDateTime.of(request.eventDate(), slotEndLocal, zoneId).toInstant());
                }
                timeSlotRepository.saveAllAndFlush(existingSlots);
            }

            if (event.getScheduleStatus() == EventScheduleStatus.CONFIRMED) {
                Instant now = Instant.now();
                notificationJobRepository.cancelPendingJobsForEvent(
                    event.getId(),
                    DATE_SENSITIVE_TYPES,
                    "Superseded by confirmed event date change to " + request.eventDate() + ".",
                    now
                );

                List<DonorRegistration> affectedDonors = donorRegistrationRepository
                    .findByEventIdOrderByCreatedAtDesc(event.getId())
                    .stream()
                    .filter(
                        d ->
                            d.getStatus() != RegistrationStatus.CANCELLED
                                && d.getStatus() != RegistrationStatus.DELETED
                                && d.getTimeSlot() != null
                    )
                    .toList();
                for (DonorRegistration donor : affectedDonors) {
                    int currentVer =
                        donor.getAppointmentVersion() == null ? 0 : donor.getAppointmentVersion();
                    donor.setAppointmentVersion(Math.max(1, currentVer) + 1);
                }
                if (!affectedDonors.isEmpty()) {
                    donorRegistrationRepository.saveAllAndFlush(affectedDonors);
                }
            }
        }

        return getOverview();
    }

    @Transactional
    public AdminTimeSlotOverviewResponse generateTimeSlots() {
        EventConfig event = requireActiveEvent();
        if (
            event.getEventDate() == null
                || event.getStartTime() == null
                || event.getEndTime() == null
        ) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "INCOMPLETE_SCHEDULE",
                "Save event date, start time, and end time before generating time slots."
            );
        }
        if (!event.getEndTime().isAfter(event.getStartTime())) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "INVALID_EVENT_HOURS",
                "Event end time must be after start time."
            );
        }

        List<TimeSlot> existingSlots =
            timeSlotRepository.findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(event.getId());
        boolean anyAllocated = existingSlots.stream().anyMatch(s -> s.getAllocatedCount() > 0);
        if (anyAllocated) {
            throw new SlotOperationException(
                HttpStatus.CONFLICT,
                "SLOTS_ALREADY_ALLOCATED",
                "Cannot regenerate time slots because donors are already assigned to existing slots."
            );
        }

        int durationMinutes =
            event.getSlotDurationMinutes() == null ? 30 : event.getSlotDurationMinutes();
        int defaultCapacity =
            event.getDefaultSlotCapacity() == null ? 20 : event.getDefaultSlotCapacity();
        ZoneId zoneId = resolveValidZone(event.getTimeZone());

        List<TimeSlot> generated = new ArrayList<>();
        LocalDate eventDate = event.getEventDate();
        LocalTime cursor = event.getStartTime();
        LocalTime endBoundary = event.getEndTime();

        while (!cursor.plusMinutes(durationMinutes).isAfter(endBoundary)) {
            LocalTime slotEndLocal = cursor.plusMinutes(durationMinutes);
            ZonedDateTime startZdt = ZonedDateTime.of(eventDate, cursor, zoneId);
            ZonedDateTime endZdt = ZonedDateTime.of(eventDate, slotEndLocal, zoneId);

            TimeSlot slot = new TimeSlot();
            slot.setEvent(event);
            slot.setSlotLabel(
                LABEL_TIME_FMT.format(cursor) + " - " + LABEL_TIME_FMT.format(slotEndLocal)
            );
            slot.setStartTime(startZdt.toInstant());
            slot.setEndTime(endZdt.toInstant());
            slot.setMaxCapacity(defaultCapacity);
            slot.setAllocatedCount(0);
            slot.setActive(true);
            generated.add(slot);

            cursor = slotEndLocal;
        }

        if (generated.isEmpty()) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "NO_SLOTS_GENERATED",
                "Operating hours are shorter than the configured "
                    + durationMinutes
                    + "-minute slot duration."
            );
        }

        if (!existingSlots.isEmpty()) {
            timeSlotRepository.deleteAllInBatch(existingSlots);
            timeSlotRepository.flush();
        }
        timeSlotRepository.saveAllAndFlush(generated);
        return getOverview();
    }

    @Transactional
    public AdminTimeSlotOverviewResponse confirmEventSchedule() {
        EventConfig event = requireActiveEvent();
        if (event.getEventName() == null || event.getEventName().isBlank()) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Event name must be configured before confirmation."
            );
        }
        if (event.getEventDate() == null) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Event date is required before confirming the schedule."
            );
        }
        if (
            event.getVenue() == null
                || event.getVenue().isBlank()
                || event.getVenueAddress() == null
                || event.getVenueAddress().isBlank()
        ) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Both venue name and venue address are required before confirming the schedule."
            );
        }
        if (
            event.getStartTime() == null
                || event.getEndTime() == null
                || !event.getEndTime().isAfter(event.getStartTime())
        ) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Valid operating start and end times are required before confirmation."
            );
        }

        long activeSlots = timeSlotRepository.countByEventIdAndActiveTrue(event.getId());
        if (activeSlots == 0) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "NO_ACTIVE_SLOTS",
                "Generate at least one active time slot before confirming the event schedule."
            );
        }

        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        if (event.getScheduleConfirmedAt() == null) {
            event.setScheduleConfirmedAt(Instant.now());
        }
        eventConfigRepository.saveAndFlush(event);
        return getOverview();
    }

    @Transactional
    public TimeSlotView updateSlotCapacity(UUID slotId, UpdateSlotCapacityRequest request) {
        EventConfig event = requireActiveEvent();
        TimeSlot slot = timeSlotRepository
            .findByIdForUpdate(slotId)
            .filter(found -> found.getEvent().getId().equals(event.getId()))
            .orElseThrow(
                () ->
                    new SlotOperationException(
                        HttpStatus.NOT_FOUND,
                        "SLOT_NOT_FOUND",
                        "Time slot was not found for this event."
                    )
            );

        int newCapacity = request.capacity();
        if (newCapacity < slot.getAllocatedCount()) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "CAPACITY_BELOW_ALLOCATED",
                "Capacity cannot be reduced to "
                    + newCapacity
                    + " because "
                    + slot.getAllocatedCount()
                    + " donor(s) are already assigned to this slot."
            );
        }

        if (request.active() != null) {
            if (!request.active() && slot.getAllocatedCount() > 0) {
                throw new SlotOperationException(
                    HttpStatus.BAD_REQUEST,
                    "SLOT_HAS_DONORS",
                    "Cannot deactivate a time slot that already has assigned donors."
                );
            }
            slot.setActive(request.active());
        }

        // Only updates this slot's capacity; never moves or rebalances previously assigned donors.
        slot.setMaxCapacity(newCapacity);
        TimeSlot saved = timeSlotRepository.saveAndFlush(slot);
        return toSlotView(saved);
    }

    @Transactional(readOnly = true)
    public List<SlotAssignedDonorResponse> getDonorsForSlot(UUID slotId) {
        EventConfig event = requireActiveEvent();
        timeSlotRepository
            .findById(slotId)
            .filter(found -> found.getEvent().getId().equals(event.getId()))
            .orElseThrow(
                () ->
                    new SlotOperationException(
                        HttpStatus.NOT_FOUND,
                        "SLOT_NOT_FOUND",
                        "Time slot was not found for this event."
                    )
            );

        return donorRegistrationRepository
            .findByTimeSlotIdAndStatusNotOrderByCreatedAtAscIdAsc(slotId, RegistrationStatus.DELETED)
            .stream()
            .map(
                reg ->
                    new SlotAssignedDonorResponse(
                        reg.getId(),
                        AdminDonorViewMapper.toRegistrationReference(reg.getId()),
                        reg.getFullName(),
                        reg.getEmail(),
                        reg.getPhone(),
                        reg.getStatus(),
                        reg.getAppointmentVersion(),
                        reg.isNotificationConsent(),
                        reg.getCreatedAt()
                    )
            )
            .toList();
    }

    @Transactional(readOnly = true)
    public AllocationPreviewResponse previewAllocation(RegistrationStatus sourceStatus) {
        EventConfig event = requireActiveEvent();
        String mode = sourceStatus == RegistrationStatus.PENDING_SLOT ? "PENDING" : "WAITLIST";

        List<TimeSlot> activeSlots = timeSlotRepository
            .findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(event.getId())
            .stream()
            .filter(TimeSlot::isActive)
            .toList();
        List<DonorRegistration> queue = donorRegistrationRepository
            .findByEventIdAndStatusOrderByCreatedAtAscIdAsc(event.getId(), sourceStatus);

        long totalAvailableBefore = activeSlots
            .stream()
            .mapToLong(s -> Math.max(0, s.getMaxCapacity() - s.getAllocatedCount()))
            .sum();

        int[] additions = new int[activeSlots.size()];
        int slotIdx = 0;
        int projectedAssigned = 0;
        int projectedWaitlisted = 0;
        List<DonorAllocationPreviewItem> sampleItems = new ArrayList<>();

        for (DonorRegistration donor : queue) {
            while (
                slotIdx < activeSlots.size()
                    && (activeSlots.get(slotIdx).getAllocatedCount() + additions[slotIdx])
                        >= activeSlots.get(slotIdx).getMaxCapacity()
            ) {
                slotIdx++;
            }

            String projectedStatus;
            String projectedSlotLabel = null;
            if (slotIdx < activeSlots.size()) {
                additions[slotIdx]++;
                projectedAssigned++;
                projectedStatus = RegistrationStatus.CONFIRMED.name();
                projectedSlotLabel = activeSlots.get(slotIdx).getSlotLabel();
            } else {
                projectedWaitlisted++;
                projectedStatus = RegistrationStatus.WAITLISTED.name();
            }

            if (sampleItems.size() < MAX_PREVIEW_DONORS) {
                sampleItems.add(
                    new DonorAllocationPreviewItem(
                        donor.getId(),
                        AdminDonorViewMapper.toRegistrationReference(donor.getId()),
                        donor.getFullName(),
                        donor.getCreatedAt(),
                        donor.getStatus(),
                        projectedStatus,
                        projectedSlotLabel
                    )
                );
            }
        }

        List<SlotAllocationProjection> slotProjections = new ArrayList<>(activeSlots.size());
        for (int i = 0; i < activeSlots.size(); i++) {
            TimeSlot s = activeSlots.get(i);
            int added = additions[i];
            slotProjections.add(
                new SlotAllocationProjection(
                    s.getId(),
                    s.getSlotLabel(),
                    s.getMaxCapacity(),
                    s.getAllocatedCount(),
                    added,
                    s.getAllocatedCount() + added
                )
            );
        }

        return new AllocationPreviewResponse(
            mode,
            event.getScheduleStatus() == EventScheduleStatus.CONFIRMED,
            queue.size(),
            projectedAssigned,
            projectedWaitlisted,
            totalAvailableSeats(activeSlots),
            slotProjections,
            sampleItems
        );
    }

    @Transactional
    public AllocationExecutionResponse executeAllocation(RegistrationStatus sourceStatus) {
        EventConfig event = requireActiveEvent();
        String mode = sourceStatus == RegistrationStatus.PENDING_SLOT ? "PENDING" : "WAITLIST";

        if (event.getScheduleStatus() != EventScheduleStatus.CONFIRMED) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_NOT_CONFIRMED",
                "Confirm the event schedule before running donor slot allocation."
            );
        }

        List<TimeSlot> lockedSlots = timeSlotRepository.findAllActiveForUpdate(event.getId());
        if (lockedSlots.isEmpty()) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "NO_ACTIVE_SLOTS",
                "No active time slots are configured for this event."
            );
        }

        List<DonorRegistration> queue = donorRegistrationRepository
            .findByEventIdAndStatusOrderByCreatedAtAscIdAsc(event.getId(), sourceStatus);
        if (queue.isEmpty()) {
            return new AllocationExecutionResponse(
                mode,
                0,
                0,
                0,
                "No "
                    + (sourceStatus == RegistrationStatus.PENDING_SLOT
                        ? "pending"
                        : "waitlisted")
                    + " donors require allocation."
            );
        }

        int slotIdx = 0;
        int assignedCount = 0;
        int waitlistedCount = 0;

        for (DonorRegistration donor : queue) {
            while (
                slotIdx < lockedSlots.size()
                    && lockedSlots.get(slotIdx).getAllocatedCount()
                        >= lockedSlots.get(slotIdx).getMaxCapacity()
            ) {
                slotIdx++;
            }

            if (slotIdx < lockedSlots.size()) {
                TimeSlot chosen = lockedSlots.get(slotIdx);
                chosen.setAllocatedCount(chosen.getAllocatedCount() + 1);
                donor.setTimeSlot(chosen);
                donor.setStatus(RegistrationStatus.CONFIRMED);
                donor.setAppointmentVersion(donor.getAppointmentVersion() + 1);
                assignedCount++;
            } else {
                donor.setTimeSlot(null);
                donor.setStatus(RegistrationStatus.WAITLISTED);
                waitlistedCount++;
            }
        }

        timeSlotRepository.saveAllAndFlush(lockedSlots);
        donorRegistrationRepository.saveAllAndFlush(queue);

        for (DonorRegistration donor : queue) {
            notificationQueueService.queueAppointmentSmsIfEligible(donor);
        }

        String summary =
            String.format(
                "Processed %d %s donor(s): %d assigned to earliest available slots, %d on waitlist. Notifications remain separate until you click Send Email or Send SMS.",
                queue.size(),
                sourceStatus == RegistrationStatus.PENDING_SLOT ? "pending" : "waitlisted",
                assignedCount,
                waitlistedCount
            );

        return new AllocationExecutionResponse(
            mode,
            queue.size(),
            assignedCount,
            waitlistedCount,
            summary
        );
    }

    private long totalAvailableSeats(List<TimeSlot> activeSlots) {
        return activeSlots
            .stream()
            .mapToLong(s -> Math.max(0, s.getMaxCapacity() - s.getAllocatedCount()))
            .sum();
    }

    private TimeSlotView toSlotView(TimeSlot slot) {
        int cap = slot.getMaxCapacity();
        int alloc = slot.getAllocatedCount();
        int avail = Math.max(0, cap - alloc);
        String status = !slot.isActive() ? "INACTIVE" : (avail == 0 ? "FULL" : "AVAILABLE");
        return new TimeSlotView(
            slot.getId(),
            slot.getSlotLabel(),
            slot.getStartTime(),
            slot.getEndTime(),
            cap,
            alloc,
            avail,
            slot.isActive(),
            status
        );
    }

    private ZoneId resolveValidZone(String rawZone) {
        String zoneStr = rawZone == null || rawZone.isBlank() ? "Asia/Colombo" : rawZone.trim();
        try {
            return ZoneId.of(zoneStr);
        } catch (Exception ex) {
            throw new SlotOperationException(
                HttpStatus.BAD_REQUEST,
                "INVALID_TIME_ZONE",
                "Unsupported time zone: " + zoneStr
            );
        }
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
