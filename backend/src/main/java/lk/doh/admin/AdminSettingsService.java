package lk.doh.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lk.doh.admin.AdminSettingsOverviewResponse.AuditFeedEntry;
import lk.doh.admin.AdminSettingsOverviewResponse.ChannelJobMetrics;
import lk.doh.admin.AdminSettingsOverviewResponse.DataAndAuditView;
import lk.doh.admin.AdminSettingsOverviewResponse.EventSettingsView;
import lk.doh.admin.AdminSettingsOverviewResponse.NotificationsSettingsView;
import lk.doh.admin.AdminSettingsOverviewResponse.RegistrationSettingsView;
import lk.doh.admin.AdminSettingsOverviewResponse.SecurityProfileView;
import lk.doh.admin.AdminSettingsOverviewResponse.StaffAccountView;
import lk.doh.config.NotificationProperties;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.AdminActivityAudit;
import lk.doh.entity.AdminUser;
import lk.doh.entity.DonorDeletionAudit;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.DonorSlotReassignmentAudit;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.notification.NotificationTemplateContent;
import lk.doh.notification.NotificationTemplateService;
import lk.doh.notification.TransactionalEmailProvider;
import lk.doh.notification.TransactionalSmsProvider;
import lk.doh.repository.AdminActivityAuditRepository;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorCheckInRepository;
import lk.doh.repository.DonorDeletionAuditRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.DonorSlotReassignmentAuditRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.security.AdminPrincipal;
import lk.doh.security.AdminRoleSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates all six Admin Settings sections: Event Settings, Registration Settings, Notifications
 * status & template previews, Admin Security password changes, Staff Access management, and
 * operational Audit feeds without duplicating {@code event_config} records or exposing secrets.
 */
@Service
public class AdminSettingsService {

    private static final Logger log = LoggerFactory.getLogger(AdminSettingsService.class);
    private static final String DEFAULT_ZONE = "Asia/Colombo";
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
    private final DonorCheckInRepository donorCheckInRepository;
    private final AdminUserRepository adminUserRepository;
    private final AdminActivityAuditRepository activityAuditRepository;
    private final DonorDeletionAuditRepository deletionAuditRepository;
    private final DonorSlotReassignmentAuditRepository slotAuditRepository;
    private final GoogleSheetsExportService googleSheetsExportService;
    private final TransactionalEmailProvider emailProvider;
    private final TransactionalSmsProvider smsProvider;
    private final NotificationTemplateService templateService;
    private final NotificationProperties notificationProperties;
    private final RegistrationProperties registrationProperties;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository =
        new HttpSessionSecurityContextRepository();

    public AdminSettingsService(
        EventConfigRepository eventConfigRepository,
        TimeSlotRepository timeSlotRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        NotificationJobRepository notificationJobRepository,
        DonorCheckInRepository donorCheckInRepository,
        AdminUserRepository adminUserRepository,
        AdminActivityAuditRepository activityAuditRepository,
        DonorDeletionAuditRepository deletionAuditRepository,
        DonorSlotReassignmentAuditRepository slotAuditRepository,
        GoogleSheetsExportService googleSheetsExportService,
        TransactionalEmailProvider emailProvider,
        TransactionalSmsProvider smsProvider,
        NotificationTemplateService templateService,
        NotificationProperties notificationProperties,
        RegistrationProperties registrationProperties,
        PasswordEncoder passwordEncoder
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.notificationJobRepository = notificationJobRepository;
        this.donorCheckInRepository = donorCheckInRepository;
        this.adminUserRepository = adminUserRepository;
        this.activityAuditRepository = activityAuditRepository;
        this.deletionAuditRepository = deletionAuditRepository;
        this.slotAuditRepository = slotAuditRepository;
        this.googleSheetsExportService = googleSheetsExportService;
        this.emailProvider = emailProvider;
        this.smsProvider = smsProvider;
        this.templateService = templateService;
        this.notificationProperties = notificationProperties;
        this.registrationProperties = registrationProperties;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AdminSettingsOverviewResponse getSettingsOverview(AdminPrincipal principal) {
        AdminUser currentAdmin = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();
        UUID eventId = event.getId();

        long assignedCount =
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
        long allocatedSeats = timeSlotRepository.sumActiveAllocatedByEventId(eventId);

        EventSettingsView eventView = new EventSettingsView(
            event.getEditionYear(),
            event.getEventName(),
            event.getEventDate(),
            event.getStartTime(),
            event.getEndTime(),
            event.getVenue(),
            event.getVenueAddress(),
            event.getTimeZone(),
            event.getScheduleStatus().name(),
            firstNonBlank(event.getPublicContactEmail(), notificationProperties.getSupport().getEmail()),
            firstNonBlank(event.getPublicContactPhone(), notificationProperties.getSupport().getPhone()),
            event.getNotes(),
            assignedCount,
            previouslyNotified,
            allocatedSeats > 0,
            event.getVersion() == null ? 0L : event.getVersion()
        );

        Instant now = Instant.now();
        boolean deadlinePassed =
            event.getRegistrationDeadline() != null && !now.isBefore(event.getRegistrationDeadline());
        RegistrationSettingsView regView = new RegistrationSettingsView(
            event.isRegistrationOpen(),
            event.getRegistrationDeadline(),
            event.getRegistrationAnnouncement(),
            event.isAutoSlotAllocationEnabled(),
            event.isRegistrationOpen() && !deadlinePassed
        );

        NotificationsSettingsView notifView = buildNotificationsView(event);

        SecurityProfileView securityView = new SecurityProfileView(
            currentAdmin.getId(),
            currentAdmin.getEmail(),
            currentAdmin.getFullName(),
            currentAdmin.getRole(),
            AdminRoleSupport.toAccessLevel(currentAdmin.getRole()),
            currentAdmin.getLastLoginAt(),
            currentAdmin.getCreatedAt()
        );

        List<StaffAccountView> staffList = adminUserRepository
            .findAllByOrderByCreatedAtAscIdAsc()
            .stream()
            .map(this::toStaffView)
            .toList();

        DataAndAuditView dataAndAudit = buildDataAndAuditView(eventId);

        return new AdminSettingsOverviewResponse(
            eventView,
            regView,
            notifView,
            securityView,
            staffList,
            dataAndAudit
        );
    }

    @Transactional
    public AdminSettingsOverviewResponse updateEventSettings(
        UpdateEventSettingsRequest request,
        AdminPrincipal principal
    ) {
        AdminUser admin = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();
        ZoneId zoneId = resolveValidZone(request.timeZone());

        if ((request.startTime() == null) != (request.endTime() == null)) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "INVALID_EVENT_HOURS",
                "Both start time and end time must be provided together."
            );
        }
        if (
            request.startTime() != null
                && request.endTime() != null
                && !request.endTime().isAfter(request.startTime())
        ) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "INVALID_EVENT_HOURS",
                "Event end time must be after start time."
            );
        }
        if (
            event.getScheduleStatus() == EventScheduleStatus.CONFIRMED
                && request.eventDate() == null
        ) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "SCHEDULE_VALIDATION_ERROR",
                "Confirmed event date cannot be cleared."
            );
        }

        long currentlyAllocated = timeSlotRepository.sumActiveAllocatedByEventId(event.getId());
        boolean hoursOrZoneChanged =
            !Objects.equals(event.getStartTime(), request.startTime())
                || !Objects.equals(event.getEndTime(), request.endTime())
                || !Objects.equals(resolveValidZone(event.getTimeZone()), zoneId);
        if (currentlyAllocated > 0 && hoursOrZoneChanged) {
            throw new AdminSettingsException(
                HttpStatus.CONFLICT,
                "SLOTS_ALREADY_ALLOCATED",
                "Cannot change operating hours or timezone while donors are already assigned to time slots."
            );
        }

        boolean eventDateChanged = !Objects.equals(event.getEventDate(), request.eventDate());

        event.setEventName(request.eventName().trim());
        event.setEventDate(request.eventDate());
        event.setStartTime(request.startTime());
        event.setEndTime(request.endTime());
        event.setVenue(trimToNull(request.venue()));
        event.setVenueAddress(trimToNull(request.venueAddress()));
        event.setTimeZone(zoneId.getId());
        event.setPublicContactEmail(trimToNull(request.publicContactEmail()));
        event.setPublicContactPhone(trimToNull(request.publicContactPhone()));
        event.setNotes(trimToNull(request.notes()));
        eventConfigRepository.saveAndFlush(event);

        if (eventDateChanged && request.eventDate() != null) {
            List<TimeSlot> existingSlots = timeSlotRepository.findAllActiveForUpdate(event.getId());
            if (!existingSlots.isEmpty()) {
                for (TimeSlot slot : existingSlots) {
                    LocalTime slotStartLocal = slot.getStartTime().atZone(zoneId).toLocalTime();
                    LocalTime slotEndLocal = slot.getEndTime().atZone(zoneId).toLocalTime();
                    slot.setStartTime(
                        ZonedDateTime.of(request.eventDate(), slotStartLocal, zoneId).toInstant()
                    );
                    slot.setEndTime(
                        ZonedDateTime.of(request.eventDate(), slotEndLocal, zoneId).toInstant()
                    );
                }
                timeSlotRepository.saveAllAndFlush(existingSlots);
            }

            if (event.getScheduleStatus() == EventScheduleStatus.CONFIRMED) {
                notificationJobRepository.cancelPendingJobsForEvent(
                    event.getId(),
                    DATE_SENSITIVE_TYPES,
                    "Superseded by confirmed event date change to " + request.eventDate() + ".",
                    Instant.now()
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

        recordAudit(
            event.getId(),
            admin,
            "EVENT_SETTINGS",
            "UPDATED_EVENT_SETTINGS",
            "Updated event details ("
                + event.getEventName()
                + ", date="
                + (event.getEventDate() != null ? event.getEventDate() : "TBA")
                + ", venue="
                + (event.getVenue() != null ? event.getVenue() : "TBA")
                + ")."
        );

        return getSettingsOverview(principal);
    }

    @Transactional
    public AdminSettingsOverviewResponse updateRegistrationSettings(
        UpdateRegistrationSettingsRequest request,
        AdminPrincipal principal
    ) {
        AdminUser admin = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();

        boolean open = Boolean.TRUE.equals(request.registrationOpen());
        event.setRegistrationOpen(open);
        event.setRegistrationDeadline(request.registrationDeadline());
        event.setRegistrationAnnouncement(trimToNull(request.registrationAnnouncement()));
        eventConfigRepository.saveAndFlush(event);

        recordAudit(
            event.getId(),
            admin,
            "REGISTRATION_SETTINGS",
            "UPDATED_REGISTRATION_SETTINGS",
            "Updated registration intake to "
                + (open ? "OPEN" : "CLOSED")
                + (event.getRegistrationDeadline() != null
                    ? " (deadline " + event.getRegistrationDeadline() + ")"
                    : " (no deadline)")
                + "."
        );

        return getSettingsOverview(principal);
    }

    @Transactional(noRollbackFor = AdminSettingsException.class)
    public void changeOwnPassword(
        AdminChangePasswordRequest request,
        AdminPrincipal principal,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        AdminUser admin = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "PASSWORD_MISMATCH",
                "New password and confirmation password do not match."
            );
        }
        if (request.newPassword().equals(request.currentPassword())) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "SAME_PASSWORD",
                "New password must differ from your current password."
            );
        }
        if (!passwordEncoder.matches(request.currentPassword(), admin.getPasswordHash())) {
            log.warn("Rejected admin password change due to invalid current password adminId={}", admin.getId());
            throw new AdminSettingsException(
                HttpStatus.FORBIDDEN,
                "INVALID_CURRENT_PASSWORD",
                "Current password verification failed."
            );
        }

        admin.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        adminUserRepository.saveAndFlush(admin);

        // Rotate session ID and refresh authenticated principal after credential rotation.
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }
        AdminPrincipal refreshedPrincipal = new AdminPrincipal(admin);
        Authentication refreshedAuth = UsernamePasswordAuthenticationToken.authenticated(
            refreshedPrincipal,
            null,
            refreshedPrincipal.getAuthorities()
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(refreshedAuth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        recordAudit(
            event.getId(),
            admin,
            "SECURITY",
            "PASSWORD_CHANGED",
            "Updated administrator account password."
        );
        log.info("Administrator changed password successfully adminId={}", admin.getId());
    }

    @Transactional
    public StaffAccountView createStaffAccount(
        CreateStaffAccountRequest request,
        AdminPrincipal principal
    ) {
        AdminUser actor = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (adminUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AdminSettingsException(
                HttpStatus.CONFLICT,
                "STAFF_EMAIL_EXISTS",
                "An organizer or staff account with this email already exists."
            );
        }

        String canonicalRole = normalizeManagedRole(request.role());

        AdminUser created = new AdminUser();
        created.setEmail(normalizedEmail);
        created.setFullName(request.fullName().trim());
        created.setRole(canonicalRole);
        created.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        created.setActive(request.active() == null || request.active());
        AdminUser saved = adminUserRepository.saveAndFlush(created);

        recordAudit(
            event.getId(),
            actor,
            "STAFF_ACCESS",
            "STAFF_ACCOUNT_CREATED",
            "Created staff account "
                + saved.getEmail()
                + " with role "
                + canonicalRole
                + " (active="
                + saved.isActive()
                + ")."
        );
        log.info(
            "Provisioned staff account staffId={} role={} actorAdminId={}",
            saved.getId(),
            canonicalRole,
            actor.getId()
        );
        return toStaffView(saved);
    }

    @Transactional
    public StaffAccountView updateStaffAccount(
        UUID staffId,
        UpdateStaffAccountRequest request,
        AdminPrincipal principal
    ) {
        AdminUser actor = requireLeadAdmin(principal);
        EventConfig event = requireActiveEvent();

        AdminUser target = adminUserRepository
            .findById(staffId)
            .orElseThrow(
                () ->
                    new AdminSettingsException(
                        HttpStatus.NOT_FOUND,
                        "STAFF_NOT_FOUND",
                        "Staff account was not found."
                    )
            );

        boolean currentlyLeadAdmin = AdminRoleSupport.isLeadAdmin(target.getRole());
        String nextRole =
            request.role() == null || request.role().isBlank()
                ? target.getRole()
                : normalizeManagedRole(request.role());
        boolean nextActive = request.active() == null ? target.isActive() : request.active();
        boolean nextLeadAdmin = AdminRoleSupport.isLeadAdmin(nextRole);

        if (target.getId().equals(actor.getId())) {
            if (!nextActive) {
                throw new AdminSettingsException(
                    HttpStatus.CONFLICT,
                    "SELF_MODIFICATION_BLOCKED",
                    "You cannot deactivate your own active administrator account."
                );
            }
            if (currentlyLeadAdmin && !nextLeadAdmin) {
                throw new AdminSettingsException(
                    HttpStatus.CONFLICT,
                    "SELF_MODIFICATION_BLOCKED",
                    "You cannot demote your own Lead Admin account while signed in."
                );
            }
        }

        if (currentlyLeadAdmin && (!nextLeadAdmin || !nextActive)) {
            long activeLeadAdmins = adminUserRepository
                .findAllByOrderByCreatedAtAscIdAsc()
                .stream()
                .filter(u -> u.isActive() && AdminRoleSupport.isLeadAdmin(u.getRole()))
                .count();
            if (activeLeadAdmins <= 1) {
                throw new AdminSettingsException(
                    HttpStatus.CONFLICT,
                    "LAST_LEAD_ADMIN_REQUIRED",
                    "At least one active Lead Admin account must remain enabled."
                );
            }
        }

        if (request.fullName() != null && !request.fullName().isBlank()) {
            target.setFullName(request.fullName().trim());
        }
        target.setRole(nextRole);
        target.setActive(nextActive);
        AdminUser saved = adminUserRepository.saveAndFlush(target);

        recordAudit(
            event.getId(),
            actor,
            "STAFF_ACCESS",
            "STAFF_ACCOUNT_UPDATED",
            "Updated account "
                + saved.getEmail()
                + " (role="
                + AdminRoleSupport.toAccessLevel(saved.getRole())
                + ", active="
                + saved.isActive()
                + ")."
        );
        return toStaffView(saved);
    }

    private NotificationsSettingsView buildNotificationsView(EventConfig event) {
        String emailFrom = trimToNull(notificationProperties.getSender().getFromAddress());
        String emailReplyTo = trimToNull(notificationProperties.getSender().getReplyTo());

        ChannelJobMetrics emailMetrics = collectChannelMetrics(NotificationChannel.EMAIL);
        ChannelJobMetrics smsMetrics = collectChannelMetrics(NotificationChannel.SMS);

        // Render live sample previews against current EventConfig without persisting donor rows.
        DonorRegistration sampleDonor = new DonorRegistration();
        sampleDonor.setId(UUID.fromString("11111111-1111-4111-8111-111111111111"));
        sampleDonor.setEvent(event);
        sampleDonor.setFullName("Sample Donor");
        sampleDonor.setStatus(RegistrationStatus.CONFIRMED);
        sampleDonor.setAppointmentVersion(1);

        List<TimeSlot> slots =
            timeSlotRepository.findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(event.getId());
        TimeSlot sampleSlot = slots.stream().filter(TimeSlot::isActive).findFirst().orElse(null);
        if (sampleSlot == null) {
            ZoneId zone = resolveValidZone(event.getTimeZone());
            LocalDate baseDate = event.getEventDate() != null ? event.getEventDate() : LocalDate.of(2027, 8, 25);
            LocalTime baseStart = event.getStartTime() != null ? event.getStartTime() : LocalTime.of(9, 0);
            sampleSlot = new TimeSlot();
            sampleSlot.setEvent(event);
            sampleSlot.setSlotLabel("9:00 AM - 9:30 AM");
            sampleSlot.setStartTime(ZonedDateTime.of(baseDate, baseStart, zone).toInstant());
            sampleSlot.setEndTime(
                ZonedDateTime.of(baseDate, baseStart.plusMinutes(30), zone).toInstant()
            );
        }
        sampleDonor.setTimeSlot(sampleSlot);

        NotificationJob syntheticJob = new NotificationJob();
        syntheticJob.setDonorRegistration(sampleDonor);
        syntheticJob.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        syntheticJob.setAppointmentVersion(1);
        NotificationTemplateContent renderedEmail = templateService.render(
            syntheticJob,
            "https://example.invalid/ticket/redeem?code=preview",
            null
        );
        String renderedSms = templateService.renderAppointmentSms(sampleDonor);

        String smsSenderId = null;
        if (smsProvider.isConfigured()) {
            String active = trimToNull(smsProvider.activeSenderId());
            smsSenderId = active != null ? active : trimToNull(notificationProperties.getSms().getSenderId());
        }

        return new NotificationsSettingsView(
            emailProvider.isConfigured(),
            emailProvider.getProviderName(),
            emailFrom,
            notificationProperties.getSender().getFromName(),
            emailReplyTo,
            notificationProperties.getSmtp().getHost(),
            notificationProperties.getSmtp().getPort(),
            smsProvider.isConfigured(),
            smsProvider.providerName(),
            notificationProperties.getSms().isEnabled(),
            smsSenderId,
            notificationProperties.isSchedulerEnabled(),
            notificationProperties.getReminderDaysBeforeEvent(),
            notificationProperties.getMaxRetries(),
            emailMetrics,
            smsMetrics,
            renderedEmail.subject(),
            renderedEmail.plainTextBody(),
            renderedSms
        );
    }

    private ChannelJobMetrics collectChannelMetrics(NotificationChannel channel) {
        return new ChannelJobMetrics(
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.QUEUED),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.PENDING),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.PROCESSING),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.SENT),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.DELIVERED),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.FAILED),
            notificationJobRepository.countByChannelAndStatus(
                channel,
                NotificationStatus.DELIVERY_DISABLED
            ),
            notificationJobRepository.countByChannelAndStatus(channel, NotificationStatus.CANCELLED)
        );
    }

    private DataAndAuditView buildDataAndAuditView(UUID eventId) {
        GoogleSheetsStatusResponse sheetsStatus = googleSheetsExportService.getStatus();
        long totalDonors = donorRegistrationRepository.countByEventIdAndStatusNot(
            eventId,
            RegistrationStatus.DELETED
        );
        long totalCheckIns = donorCheckInRepository.countActiveByEventId(eventId);

        List<AuditFeedEntry> combined = new ArrayList<>();
        for (AdminActivityAudit item :
            activityAuditRepository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, 15))) {
            combined.add(
                new AuditFeedEntry(
                    item.getId(),
                    "SETTINGS",
                    item.getCategory(),
                    item.getAction(),
                    item.getAdminEmail(),
                    item.getSummary(),
                    item.getCreatedAt()
                )
            );
        }
        for (DonorDeletionAudit del :
            deletionAuditRepository.findAllByOrderByActionAtDescCreatedAtDesc(
                PageRequest.of(0, 10)
            )) {
            String refLabel =
                del.getRegistrationReference() != null
                    ? del.getRegistrationReference()
                    : del.getDonorRegistrationId().toString().substring(0, 8);
            combined.add(
                new AuditFeedEntry(
                    del.getId(),
                    "DONOR_DELETE",
                    "DELETION",
                    del.getOutcome(),
                    del.getAdminEmail(),
                    refLabel
                        + (del.getDetailNote() != null ? " — " + del.getDetailNote() : ""),
                    del.getActionAt()
                )
            );
        }
        for (DonorSlotReassignmentAudit slotAudit :
            slotAuditRepository.findByEventIdOrderByCreatedAtDescIdDesc(
                eventId,
                PageRequest.of(0, 10)
            )) {
            combined.add(
                new AuditFeedEntry(
                    slotAudit.getId(),
                    "SLOT_CHANGE",
                    "REASSIGNMENT",
                    "MANUAL_SLOT_REASSIGNMENT",
                    slotAudit.getAdminEmail() != null ? slotAudit.getAdminEmail() : "Admin",
                    slotAudit.getRegistrationReference()
                        + ": "
                        + (slotAudit.getPreviousSlotLabel() != null
                            ? slotAudit.getPreviousSlotLabel()
                            : "Unassigned")
                        + " -> "
                        + (slotAudit.getNewSlotLabel() != null ? slotAudit.getNewSlotLabel() : "Slot")
                        + " (v"
                        + slotAudit.getAppointmentVersion()
                        + ")",
                    slotAudit.getCreatedAt()
                )
            );
        }

        combined.sort(
            Comparator.comparing(
                AuditFeedEntry::occurredAt,
                Comparator.nullsLast(Comparator.reverseOrder())
            )
        );
        List<AuditFeedEntry> capped = combined.size() > 25 ? combined.subList(0, 25) : combined;

        return new DataAndAuditView(sheetsStatus, totalDonors, totalCheckIns, capped);
    }

    private StaffAccountView toStaffView(AdminUser user) {
        return new StaffAccountView(
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getRole(),
            AdminRoleSupport.toAccessLevel(user.getRole()),
            user.isActive(),
            user.getLastLoginAt(),
            user.getCreatedAt()
        );
    }

    private String normalizeManagedRole(String rawRole) {
        if (AdminRoleSupport.isLeadAdmin(rawRole)) {
            return AdminRoleSupport.LEAD_ADMIN;
        }
        if (AdminRoleSupport.isCheckInStaff(rawRole)) {
            return AdminRoleSupport.CHECK_IN_STAFF;
        }
        throw new AdminSettingsException(
            HttpStatus.BAD_REQUEST,
            "INVALID_ROLE",
            "Supported staff roles are LEAD_ADMIN and CHECK_IN_STAFF."
        );
    }

    private AdminUser requireLeadAdmin(AdminPrincipal principal) {
        if (principal == null || principal.getAdminId() == null) {
            throw new AdminAuthenticationFailedException();
        }
        AdminUser admin = adminUserRepository
            .findById(principal.getAdminId())
            .orElseThrow(AdminAuthenticationFailedException::new);
        if (!admin.isActive() || !AdminRoleSupport.isLeadAdmin(admin.getRole())) {
            throw new AdminSettingsException(
                HttpStatus.FORBIDDEN,
                "INSUFFICIENT_ROLE",
                "Lead Admin privileges are required to manage settings."
            );
        }
        return admin;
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

    private ZoneId resolveValidZone(String rawZone) {
        String candidate =
            rawZone == null || rawZone.isBlank() ? DEFAULT_ZONE : rawZone.trim();
        try {
            return ZoneId.of(candidate);
        } catch (Exception ex) {
            throw new AdminSettingsException(
                HttpStatus.BAD_REQUEST,
                "INVALID_TIME_ZONE",
                "Unsupported timezone identifier: " + candidate
            );
        }
    }

    private void recordAudit(
        UUID eventId,
        AdminUser actor,
        String category,
        String action,
        String summary
    ) {
        AdminActivityAudit audit = new AdminActivityAudit();
        audit.setEventId(eventId);
        audit.setAdminUserId(actor.getId());
        audit.setAdminEmail(actor.getEmail());
        audit.setAdminName(actor.getFullName());
        audit.setCategory(category);
        audit.setAction(action);
        audit.setSummary(summary.length() <= 600 ? summary : summary.substring(0, 600));
        activityAuditRepository.saveAndFlush(audit);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String firstNonBlank(String primary, String fallback) {
        String p = trimToNull(primary);
        if (p != null) return p;
        return trimToNull(fallback);
    }
}
