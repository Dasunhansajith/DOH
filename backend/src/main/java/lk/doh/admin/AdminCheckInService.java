package lk.doh.admin;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lk.doh.admin.AdminCheckInHistoryResponse.CheckInHistoryItem;
import lk.doh.admin.AdminCheckInHistoryResponse.SlotFilterOption;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.AdminUser;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.DonorCheckIn;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.QrTicket;
import lk.doh.entity.QrTicketRedemptionToken;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.EventNotConfiguredException;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorCheckInRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.ticket.QrTicketTokenService;
import lk.doh.ticket.VerifiedTicketStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Authenticated admin service handling QR ticket verification, concurrent-safe donor arrival
 * check-ins, and paginated check-in audit history. Never logs plaintext ticket tokens.
 */
@Service
public class AdminCheckInService {

    private static final Logger log = LoggerFactory.getLogger(AdminCheckInService.class);
    private static final Pattern TICKET_REF_PATTERN =
        Pattern.compile("^DOH-([A-Fa-f0-9]{6,12})$");
    private static final Pattern REG_REF_PATTERN =
        Pattern.compile("^REG-([A-Fa-f0-9]{6,12})$");

    private final EventConfigRepository eventConfigRepository;
    private final DonorRegistrationRepository donorRegistrationRepository;
    private final QrTicketRepository qrTicketRepository;
    private final QrTicketRedemptionTokenRepository redemptionTokenRepository;
    private final QrTicketTokenService tokenService;
    private final DonorCheckInRepository checkInRepository;
    private final CheckInQueryRepository checkInQueryRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AdminUserRepository adminUserRepository;
    private final RegistrationProperties registrationProperties;

    public AdminCheckInService(
        EventConfigRepository eventConfigRepository,
        DonorRegistrationRepository donorRegistrationRepository,
        QrTicketRepository qrTicketRepository,
        QrTicketRedemptionTokenRepository redemptionTokenRepository,
        QrTicketTokenService tokenService,
        DonorCheckInRepository checkInRepository,
        CheckInQueryRepository checkInQueryRepository,
        TimeSlotRepository timeSlotRepository,
        AdminUserRepository adminUserRepository,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.donorRegistrationRepository = donorRegistrationRepository;
        this.qrTicketRepository = qrTicketRepository;
        this.redemptionTokenRepository = redemptionTokenRepository;
        this.tokenService = tokenService;
        this.checkInRepository = checkInRepository;
        this.checkInQueryRepository = checkInQueryRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.adminUserRepository = adminUserRepository;
        this.registrationProperties = registrationProperties;
    }

    /**
     * Strictly read-only ticket verification for authenticated admin scanners.
     * Supports scanned verification URLs, raw tokens, and DOH-/REG- references.
     */
    @Transactional(readOnly = true)
    public AdminTicketScanVerifyResponse verifyForAdmin(String rawInput) {
        EventConfig event = requireActiveEvent();
        QrTicket ticket = resolveTicketSafely(event, rawInput);
        DonorRegistration reg = ticket.getDonorRegistration();
        TimeSlot slot = reg.getTimeSlot();

        VerifiedTicketStatus ticketStatus = resolveVerifiedStatus(ticket, reg);
        DonorCheckIn existingCheckIn = checkInRepository
            .findByDonorRegistrationId(reg.getId())
            .orElse(null);

        boolean deleted = reg.isDeleted();
        boolean alreadyCheckedIn =
            !deleted
                && (existingCheckIn != null
                    || ticketStatus == VerifiedTicketStatus.CHECKED_IN
                    || reg.getStatus() == RegistrationStatus.CHECKED_IN);

        String ineligibleReason = determineIneligibleReason(reg, ticket, ticketStatus, alreadyCheckedIn);
        boolean eligible = ineligibleReason == null;
        String statusMessage = buildVerificationMessage(
            reg,
            ticketStatus,
            alreadyCheckedIn,
            ineligibleReason
        );

        Instant checkedInAt =
            existingCheckIn != null ? existingCheckIn.getCheckedInAt() : ticket.getCheckedInAt();

        return new AdminTicketScanVerifyResponse(
            reg.getId(),
            ticket.getId(),
            AdminDonorViewMapper.toRegistrationReference(reg.getId()),
            AdminDonorViewMapper.toTicketReference(ticket.getId()),
            reg.getFullName(),
            reg.getStatus(),
            ticketStatus,
            event.getEventName(),
            event.getEventDate(),
            event.getVenue(),
            event.getTimeZone(),
            slot == null ? null : slot.getId(),
            slot == null ? null : slot.getSlotLabel(),
            slot == null ? null : slot.getStartTime(),
            slot == null ? null : slot.getEndTime(),
            eligible,
            alreadyCheckedIn,
            checkedInAt,
            existingCheckIn == null ? null : existingCheckIn.getCheckedInByName(),
            existingCheckIn == null ? null : existingCheckIn.getCheckedInByEmail(),
            existingCheckIn == null || existingCheckIn.getCheckInMethod() == null
                ? null
                : existingCheckIn.getCheckInMethod().name(),
            ineligibleReason,
            statusMessage
        );
    }

    /**
     * Transactionally records donor check-in under pessimistic locking on registration and ticket,
     * rejecting duplicates, invalid statuses, and cancelled/expired passes.
     */
    @Transactional
    public AdminCheckInConfirmResponse confirmCheckIn(AdminCheckInConfirmRequest request) {
        EventConfig event = requireActiveEvent();
        DonorRegistration reg = donorRegistrationRepository
            .findByIdForUpdate(request.registrationId())
            .filter(found -> found.getEvent().getId().equals(event.getId()))
            .orElseThrow(
                () ->
                    new AdminCheckInException(
                        HttpStatus.NOT_FOUND,
                        "DONOR_NOT_FOUND",
                        "Donor registration was not found for this campaign."
                    )
            );

        QrTicket ticket = qrTicketRepository
            .findByDonorRegistrationIdForUpdate(reg.getId())
            .orElseThrow(
                () ->
                    new AdminCheckInException(
                        HttpStatus.NOT_FOUND,
                        "TICKET_NOT_FOUND",
                        "No issued QR ticket exists for this donor."
                    )
            );

        if (request.ticketId() != null && !request.ticketId().equals(ticket.getId())) {
            throw new AdminCheckInException(
                HttpStatus.BAD_REQUEST,
                "TICKET_MISMATCH",
                "Ticket identifier does not match the selected donor registration."
            );
        }

        Optional<DonorCheckIn> existingCheckIn =
            checkInRepository.findByDonorRegistrationId(reg.getId());
        if (reg.isDeleted()) {
            throw new AdminCheckInException(
                HttpStatus.CONFLICT,
                "DONOR_DELETED",
                "This donor registration has been deleted and its QR ticket is permanently invalidated."
            );
        }
        if (
            existingCheckIn.isPresent()
                || ticket.getStatus() == TicketStatus.CHECKED_IN
                || reg.getStatus() == RegistrationStatus.CHECKED_IN
        ) {
            Instant priorAt = existingCheckIn
                .map(DonorCheckIn::getCheckedInAt)
                .orElse(ticket.getCheckedInAt());
            String priorStaff = existingCheckIn
                .map(DonorCheckIn::getCheckedInByEmail)
                .orElse("Admin Staff");
            Map<String, String> details = new LinkedHashMap<>();
            if (priorAt != null) {
                details.put("checkedInAt", priorAt.toString());
            }
            details.put("checkedInByEmail", priorStaff);
            throw new AdminCheckInException(
                HttpStatus.CONFLICT,
                "ALREADY_CHECKED_IN",
                "Donor has already been checked in.",
                details
            );
        }

        Instant now = Instant.now();
        if (
            ticket.getStatus() == TicketStatus.REVOKED
                || reg.getStatus() == RegistrationStatus.CANCELLED
        ) {
            throw new AdminCheckInException(
                HttpStatus.CONFLICT,
                "TICKET_CANCELLED",
                "This ticket or registration has been cancelled/revoked and cannot check in."
            );
        }
        if (
            ticket.getStatus() == TicketStatus.EXPIRED
                || (ticket.getExpiresAt() != null && !ticket.getExpiresAt().isAfter(now))
        ) {
            throw new AdminCheckInException(
                HttpStatus.CONFLICT,
                "TICKET_EXPIRED",
                "This QR ticket has expired and cannot be used for check-in."
            );
        }
        if (reg.getStatus() != RegistrationStatus.CONFIRMED) {
            throw new AdminCheckInException(
                HttpStatus.CONFLICT,
                "DONOR_NOT_ELIGIBLE",
                "Donor must have a CONFIRMED registration with an assigned slot before check-in (current status: "
                    + reg.getStatus().name()
                    + ")."
            );
        }

        AdminUser adminUser = resolveCurrentAdminUser();
        String staffEmail =
            adminUser != null ? adminUser.getEmail() : resolveAuthenticatedPrincipal();
        String staffName = adminUser != null ? adminUser.getFullName() : staffEmail;
        CheckInMethod method =
            request.checkInMethod() == null ? CheckInMethod.QR_SCAN : request.checkInMethod();

        ticket.setStatus(TicketStatus.CHECKED_IN);
        ticket.setCheckedInAt(now);
        qrTicketRepository.saveAndFlush(ticket);

        reg.setStatus(RegistrationStatus.CHECKED_IN);
        donorRegistrationRepository.saveAndFlush(reg);

        TimeSlot slot = reg.getTimeSlot();
        String regRef = AdminDonorViewMapper.toRegistrationReference(reg.getId());
        String ticketRef = AdminDonorViewMapper.toTicketReference(ticket.getId());

        DonorCheckIn audit = new DonorCheckIn();
        audit.setEvent(event);
        audit.setDonorRegistration(reg);
        audit.setQrTicket(ticket);
        audit.setRegistrationReference(regRef);
        audit.setTicketReference(ticketRef);
        audit.setTimeSlotId(slot == null ? null : slot.getId());
        audit.setSlotLabel(slot == null ? null : slot.getSlotLabel());
        audit.setCheckedInByAdminId(adminUser == null ? null : adminUser.getId());
        audit.setCheckedInByEmail(staffEmail);
        audit.setCheckedInByName(staffName);
        audit.setCheckedInAt(now);
        audit.setCheckInMethod(method);
        DonorCheckIn savedAudit = checkInRepository.saveAndFlush(audit);

        log.info(
            "Recorded donor check-in checkInId={} ticketId={} method={}",
            savedAudit.getId(),
            ticket.getId(),
            method
        );

        return new AdminCheckInConfirmResponse(
            savedAudit.getId(),
            reg.getId(),
            ticket.getId(),
            regRef,
            ticketRef,
            reg.getFullName(),
            reg.getStatus(),
            ticket.getStatus(),
            slot == null ? null : slot.getId(),
            slot == null ? null : slot.getSlotLabel(),
            slot == null ? null : slot.getStartTime(),
            slot == null ? null : slot.getEndTime(),
            now,
            staffName,
            staffEmail,
            method,
            "Donor checked in successfully. Arrival is recorded separately from blood donation completion."
        );
    }

    @Transactional(readOnly = true)
    public AdminCheckInHistoryResponse getCheckInHistory(
        String search,
        UUID slotId,
        String staff,
        CheckInMethod method,
        int page,
        int size
    ) {
        EventConfig event = requireActiveEvent();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        Page<DonorCheckIn> resultPage = checkInQueryRepository.findFilteredHistory(
            event.getId(),
            search,
            slotId,
            staff,
            method,
            PageRequest.of(safePage, safeSize)
        );

        List<CheckInHistoryItem> items = resultPage
            .getContent()
            .stream()
            .map(ci -> {
                TimeSlot slot = ci.getDonorRegistration().getTimeSlot();
                return new CheckInHistoryItem(
                    ci.getId(),
                    ci.getDonorRegistration().getId(),
                    ci.getRegistrationReference(),
                    ci.getTicketReference(),
                    ci.getDonorRegistration().getFullName(),
                    ci.getTimeSlotId(),
                    ci.getSlotLabel() != null
                        ? ci.getSlotLabel()
                        : (slot == null ? null : slot.getSlotLabel()),
                    slot == null ? null : slot.getStartTime(),
                    slot == null ? null : slot.getEndTime(),
                    ci.getCheckedInAt(),
                    ci.getCheckedInByEmail(),
                    ci.getCheckedInByName(),
                    ci.getCheckInMethod()
                );
            })
            .toList();

        long totalCheckedInCount = Math.max(
            checkInRepository.countByEventId(event.getId()),
            donorRegistrationRepository.countByEventIdAndStatus(
                event.getId(),
                RegistrationStatus.CHECKED_IN
            )
        );

        List<SlotFilterOption> slotOptions = timeSlotRepository
            .findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(event.getId())
            .stream()
            .map(s -> new SlotFilterOption(s.getId(), s.getSlotLabel()))
            .toList();

        return new AdminCheckInHistoryResponse(
            items,
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages(),
            totalCheckedInCount,
            slotOptions
        );
    }

    private QrTicket resolveTicketSafely(EventConfig event, String rawInput) {
        String candidate = extractCandidateValue(rawInput);
        if (candidate == null) {
            throw new AdminCheckInException(
                HttpStatus.BAD_REQUEST,
                "INVALID_QR_CODE",
                "Scan a valid Drops of Hope QR code or enter a DOH-/REG- ticket reference."
            );
        }

        if (tokenService.isWellFormedToken(candidate)) {
            String tokenHash = tokenService.hashToken(candidate);
            QrTicket ticket = qrTicketRepository
                .findDetailedByTokenHash(tokenHash)
                .or(
                    () ->
                        redemptionTokenRepository
                            .findDetailedByQrTokenHash(tokenHash)
                            .map(QrTicketRedemptionToken::getQrTicket)
                )
                .filter(t -> t.getDonorRegistration().getEvent().getId().equals(event.getId()))
                .orElseThrow(
                    () ->
                        new AdminCheckInException(
                            HttpStatus.NOT_FOUND,
                            "TICKET_NOT_FOUND",
                            "No matching donor ticket was found for this QR code."
                        )
                );
            return ticket;
        }

        String normalizedUpper = candidate.toUpperCase(Locale.ROOT);
        Matcher ticketMatcher = TICKET_REF_PATTERN.matcher(normalizedUpper);
        if (ticketMatcher.matches()) {
            String hexPrefix = ticketMatcher.group(1).toLowerCase(Locale.ROOT) + "%";
            List<QrTicket> matches = qrTicketRepository.findDetailedByEventIdAndTicketHexPrefix(
                event.getId(),
                hexPrefix,
                PageRequest.of(0, 2)
            );
            return requireUniqueMatch(matches);
        }

        Matcher regMatcher = REG_REF_PATTERN.matcher(normalizedUpper);
        if (regMatcher.matches()) {
            String hexPrefix = regMatcher.group(1).toLowerCase(Locale.ROOT) + "%";
            List<QrTicket> matches =
                qrTicketRepository.findDetailedByEventIdAndRegistrationHexPrefix(
                    event.getId(),
                    hexPrefix,
                    PageRequest.of(0, 2)
                );
            return requireUniqueMatch(matches);
        }

        throw new AdminCheckInException(
            HttpStatus.BAD_REQUEST,
            "INVALID_QR_CODE",
            "Invalid ticket code format. Use the donor QR code, DOH-XXXXXXXX, or REG-XXXXXXXX."
        );
    }

    private QrTicket requireUniqueMatch(List<QrTicket> matches) {
        if (matches.isEmpty()) {
            throw new AdminCheckInException(
                HttpStatus.NOT_FOUND,
                "TICKET_NOT_FOUND",
                "No donor ticket matched the entered reference."
            );
        }
        if (matches.size() > 1) {
            throw new AdminCheckInException(
                HttpStatus.BAD_REQUEST,
                "AMBIGUOUS_REFERENCE",
                "Multiple tickets matched that prefix. Enter all 8 characters or scan the QR code."
            );
        }
        return matches.get(0);
    }

    private String extractCandidateValue(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return null;
        }
        String trimmed = rawInput.trim();
        if (trimmed.contains("token=")) {
            try {
                String param = UriComponentsBuilder
                    .fromUriString(trimmed)
                    .build()
                    .getQueryParams()
                    .getFirst("token");
                if (param != null && !param.isBlank()) {
                    return param.trim();
                }
            } catch (IllegalArgumentException ignored) {
                int idx = trimmed.indexOf("token=");
                if (idx >= 0) {
                    String after = trimmed.substring(idx + 6);
                    int amp = after.indexOf('&');
                    return (amp >= 0 ? after.substring(0, amp) : after).trim();
                }
            }
        }
        return trimmed;
    }

    private VerifiedTicketStatus resolveVerifiedStatus(QrTicket ticket, DonorRegistration reg) {
        if (
            reg.isDeleted()
                || ticket.getStatus() == TicketStatus.REVOKED
                || reg.getStatus() == RegistrationStatus.CANCELLED
        ) {
            return VerifiedTicketStatus.CANCELLED;
        }
        if (
            ticket.getStatus() == TicketStatus.EXPIRED
                || (ticket.getExpiresAt() != null && !ticket.getExpiresAt().isAfter(Instant.now()))
        ) {
            return VerifiedTicketStatus.EXPIRED;
        }
        if (
            ticket.getStatus() == TicketStatus.CHECKED_IN
                || reg.getStatus() == RegistrationStatus.CHECKED_IN
        ) {
            return VerifiedTicketStatus.CHECKED_IN;
        }
        return VerifiedTicketStatus.VALID;
    }

    private String determineIneligibleReason(
        DonorRegistration reg,
        QrTicket ticket,
        VerifiedTicketStatus ticketStatus,
        boolean alreadyCheckedIn
    ) {
        if (reg.isDeleted()) {
            return "DONOR_DELETED";
        }
        if (alreadyCheckedIn) {
            return "ALREADY_CHECKED_IN";
        }
        if (ticketStatus == VerifiedTicketStatus.CANCELLED || ticket.getStatus() == TicketStatus.REVOKED) {
            return "TICKET_CANCELLED";
        }
        if (ticketStatus == VerifiedTicketStatus.EXPIRED || ticket.getStatus() == TicketStatus.EXPIRED) {
            return "TICKET_EXPIRED";
        }
        if (reg.getStatus() != RegistrationStatus.CONFIRMED) {
            return "STATUS_" + reg.getStatus().name();
        }
        return null;
    }

    private String buildVerificationMessage(
        DonorRegistration reg,
        VerifiedTicketStatus ticketStatus,
        boolean alreadyCheckedIn,
        String ineligibleReason
    ) {
        if ("DONOR_DELETED".equals(ineligibleReason) || reg.isDeleted()) {
            return "This donor registration has been deleted and its QR ticket is permanently invalidated.";
        }
        if (alreadyCheckedIn) {
            return "Warning: This donor has already checked in.";
        }
        if (ineligibleReason == null) {
            return "Ticket verified. Confirm donor identity and click Confirm Check-in.";
        }
        return switch (ticketStatus) {
            case CANCELLED -> "This pass has been cancelled or revoked and is invalid for check-in.";
            case EXPIRED -> "This pass has expired and cannot be checked in.";
            default ->
                "Registration status is "
                    + reg.getStatus().name()
                    + ". Only CONFIRMED donors with an assigned slot can check in.";
        };
    }

    private AdminUser resolveCurrentAdminUser() {
        String email = resolveAuthenticatedPrincipal();
        if (email == null) return null;
        return adminUserRepository.findByEmailIgnoreCase(email).orElse(null);
    }

    private String resolveAuthenticatedPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return "admin";
        }
        return auth.getName();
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
