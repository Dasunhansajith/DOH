package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.AdminUser;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.DonorDeletionAudit;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.Faculty;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.QrTicket;
import lk.doh.entity.QrTicketRedemptionToken;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.Semester;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.notification.NotificationJobTransactionHelper;
import lk.doh.notification.NotificationRetryScheduler;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorCheckInRepository;
import lk.doh.repository.DonorDeletionAuditRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.QrTicketRedemptionService;
import lk.doh.ticket.QrTicketTokenService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminDonorDeletionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private EventConfigRepository eventConfigRepository;

    @Autowired
    private TimeSlotRepository timeSlotRepository;

    @Autowired
    private DonorRegistrationRepository donorRegistrationRepository;

    @Autowired
    private QrTicketRepository qrTicketRepository;

    @Autowired
    private QrTicketRedemptionTokenRepository redemptionTokenRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Autowired
    private DonorCheckInRepository donorCheckInRepository;

    @Autowired
    private DonorDeletionAuditRepository deletionAuditRepository;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private AdminDeleteRateLimiter deleteRateLimiter;

    @Autowired
    private NotificationRetryScheduler notificationRetryScheduler;

    @Autowired
    private NotificationJobTransactionHelper notificationJobTxHelper;

    @Autowired
    private QrTicketTokenService tokenService;

    @Autowired
    private QrTicketRedemptionService redemptionService;

    @BeforeEach
    void setup() {
        deleteRateLimiter.reset();
        cleanup();
    }

    @AfterEach
    void teardown() {
        SecurityContextHolder.clearContext();
        deleteRateLimiter.reset();
        cleanup();
    }

    private void cleanup() {
        deletionAuditRepository.deleteAll();
        donorCheckInRepository.deleteAll();
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        adminUserRepository.deleteAll();
    }

    private record AdminSession(
        AdminUser admin,
        MockHttpSession session,
        Cookie xsrfCookie,
        String xsrfToken
    ) {}

    private AdminUser createAdmin(String email, String fullName, String rawPassword) {
        AdminUser admin = new AdminUser();
        admin.setEmail(email);
        admin.setFullName(fullName);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setRole("ROLE_ADMIN");
        admin.setActive(true);
        return adminUserRepository.saveAndFlush(admin);
    }

    private AdminSession signInAsAdmin(String email, String fullName, String rawPassword)
        throws Exception {
        AdminUser admin = createAdmin(email, fullName, rawPassword);

        MvcResult csrfResult = mockMvc.perform(get("/api/admin/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrfToken = objectMapper
            .readTree(csrfResult.getResponse().getContentAsString())
            .get("token")
            .asText();

        MvcResult loginResult = mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(xsrfCookie)
                    .header("X-XSRF-TOKEN", csrfToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new AdminLoginRequest(email, rawPassword)))
            )
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        Cookie updatedXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeCookie = updatedXsrf != null ? updatedXsrf : xsrfCookie;
        String activeToken = activeCookie != null ? activeCookie.getValue() : csrfToken;
        return new AdminSession(admin, session, activeCookie, activeToken);
    }

    private EventConfig createConfirmedEvent() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setEventDate(LocalDate.of(2027, 8, 25));
        event.setStartTime(LocalTime.of(9, 0));
        event.setEndTime(LocalTime.of(12, 0));
        event.setVenue("SLIIT Main Auditorium");
        event.setVenueAddress("Malabe");
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.saveAndFlush(event);
    }

    private TimeSlot createSlot(EventConfig event, String label, int hourOffset, int capacity) {
        Instant base = Instant.parse("2027-08-25T03:30:00Z");
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel(label);
        slot.setStartTime(base.plus(hourOffset, ChronoUnit.HOURS));
        slot.setEndTime(base.plus(hourOffset, ChronoUnit.HOURS).plus(30, ChronoUnit.MINUTES));
        slot.setMaxCapacity(capacity);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        return timeSlotRepository.saveAndFlush(slot);
    }

    private DonorRegistrationResponse registerDonor(String name, String email) {
        return registrationService.registerDonor(
            new DonorRegistrationRequest(
                name,
                email,
                "0771234567",
                LocalDate.of(2002, 5, 14),
                BloodGroup.O_POS,
                true,
                "IT23123456",
                Faculty.FACULTY_OF_COMPUTING,
                AcademicYear.YEAR_3,
                Semester.SEMESTER_1,
                true
            )
        );
    }

    private String decodeQrContent(String dataUrl) throws Exception {
        String base64 = dataUrl.substring(dataUrl.indexOf(",") + 1);
        byte[] pngBytes = Base64.getDecoder().decode(base64);
        var image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        BinaryBitmap bitmap = new BinaryBitmap(
            new HybridBinarizer(new BufferedImageLuminanceSource(image))
        );
        return new MultiFormatReader()
            .decode(bitmap, Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE))
            .getText();
    }

    @Test
    void successfulDeletionReleasesSlotInvalidatesTicketCancelsNotificationsAndWritesAudit()
        throws Exception {
        EventConfig event = createConfirmedEvent();
        TimeSlot slot1 = createSlot(event, "9:00 AM - 9:30 AM", 0, 2);

        DonorRegistrationResponse reg1 = registerDonor("Nethmi Perera", "nethmi@sliit.lk");
        DonorRegistrationResponse reg2 = registerDonor("Kasun Silva", "kasun@sliit.lk");
        String qrVerifyUrl = decodeQrContent(reg1.qrCodeDataUrl());
        String rawQrToken = qrVerifyUrl.substring(qrVerifyUrl.indexOf("token=") + 6);

        // Create an unredeemed one-time email redemption link + queued SMS job to confirm revocation & cancellation
        DonorRegistration entity1 = donorRegistrationRepository.findById(reg1.registrationId()).orElseThrow();
        QrTicket ticket1 = qrTicketRepository.findByDonorRegistrationId(entity1.getId()).orElseThrow();

        NotificationJob smsJob = new NotificationJob();
        smsJob.setDonorRegistration(entity1);
        smsJob.setChannel(NotificationChannel.SMS);
        smsJob.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        smsJob.setIdempotencyKey("SMS-TEST-" + entity1.getId());
        smsJob.setRecipient("+94771234567");
        smsJob.setStatus(NotificationStatus.QUEUED);
        smsJob.setNextAttemptAt(Instant.now());
        smsJob = notificationJobRepository.saveAndFlush(smsJob);

        NotificationJob pendingEmailJob = new NotificationJob();
        pendingEmailJob.setDonorRegistration(entity1);
        pendingEmailJob.setChannel(NotificationChannel.EMAIL);
        pendingEmailJob.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        pendingEmailJob.setIdempotencyKey("EMAIL-TEST-" + entity1.getId());
        pendingEmailJob.setRecipient("nethmi@sliit.lk");
        pendingEmailJob.setStatus(NotificationStatus.PENDING);
        pendingEmailJob.setNextAttemptAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        pendingEmailJob = notificationJobRepository.saveAndFlush(pendingEmailJob);

        String rawRedemptionCode = "redeem_test_" + UUID.randomUUID();
        QrTicketRedemptionToken redemptionRecord = new QrTicketRedemptionToken();
        redemptionRecord.setQrTicket(ticket1);
        redemptionRecord.setNotificationJob(smsJob);
        redemptionRecord.setRedemptionTokenHash(tokenService.hashToken(rawRedemptionCode));
        redemptionRecord.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
        redemptionTokenRepository.saveAndFlush(redemptionRecord);

        AdminSession adminSession = signInAsAdmin(
            "lead-admin@sliit.lk",
            "FCSC Campaign Lead",
            "DeleteSecret#2027"
        );

        MvcResult deleteResult = mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg1.registrationId())
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("DeleteSecret#2027", true)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationId").value(reg1.registrationId().toString()))
            .andExpect(jsonPath("$.currentStatus").value("DELETED"))
            .andExpect(jsonPath("$.ticketInvalidated").value(true))
            .andExpect(jsonPath("$.slotSeatReleased").value(true))
            .andExpect(jsonPath("$.releasedSlotId").value(slot1.getId().toString()))
            .andExpect(jsonPath("$.deletedByEmail").value("lead-admin@sliit.lk"))
            .andReturn();

        // 1. Soft-deleted entity checks
        DonorRegistration deletedDonor = donorRegistrationRepository.findById(reg1.registrationId()).orElseThrow();
        assertThat(deletedDonor.getStatus()).isEqualTo(RegistrationStatus.DELETED);
        assertThat(deletedDonor.getDeletedAt()).isNotNull();
        assertThat(deletedDonor.getDeletedByAdminId()).isEqualTo(adminSession.admin().getId());
        assertThat(deletedDonor.getDeletedByEmail()).isEqualTo("lead-admin@sliit.lk");
        assertThat(deletedDonor.getTimeSlot()).isNull();

        // Unrelated donor untouched
        DonorRegistration remainingDonor = donorRegistrationRepository.findById(reg2.registrationId()).orElseThrow();
        assertThat(remainingDonor.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(remainingDonor.getTimeSlot().getId()).isEqualTo(slot1.getId());

        // 2. Time slot capacity released safely once and available to future registrations
        TimeSlot updatedSlot = timeSlotRepository.findById(slot1.getId()).orElseThrow();
        assertThat(updatedSlot.getAllocatedCount()).isEqualTo(1);

        DonorRegistrationResponse futureReg = registerDonor("Amaya Fernando", "amaya@sliit.lk");
        assertThat(futureReg.registrationStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(futureReg.assignedTimeSlot().slotId()).isEqualTo(slot1.getId());
        assertThat(timeSlotRepository.findById(slot1.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(2);

        // 3. QR ticket + redemption token invalidated and blocked on public & admin endpoints
        QrTicket revokedTicket = qrTicketRepository.findByDonorRegistrationId(entity1.getId()).orElseThrow();
        assertThat(revokedTicket.getStatus()).isEqualTo(TicketStatus.REVOKED);

        QrTicketRedemptionToken revokedRedemption = redemptionTokenRepository
            .findById(redemptionRecord.getId())
            .orElseThrow();
        assertThat(revokedRedemption.isRevoked()).isTrue();

        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("token", rawQrToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("CANCELLED"))
            .andExpect(jsonPath("$.registrationStatus").value("DELETED"));

        mockMvc
            .perform(
                post("/api/tickets/redeem")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("code", rawRedemptionCode, "email", "nethmi@sliit.lk")
                        )
                    )
            )
            .andExpect(status().isGone());

        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("qrValue", qrVerifyUrl)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleForCheckIn").value(false))
            .andExpect(jsonPath("$.ineligibleReason").value("DONOR_DELETED"))
            .andExpect(jsonPath("$.ticketStatus").value("CANCELLED"));

        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                reg1.registrationId(),
                                reg1.ticketId(),
                                CheckInMethod.QR_SCAN
                            )
                        )
                    )
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DONOR_DELETED"));

        // 4. All pending/queued EMAIL & SMS notification jobs cancelled and retry/prepare will not dispatch
        NotificationJob cancelledSms = notificationJobRepository.findById(smsJob.getId()).orElseThrow();
        NotificationJob cancelledEmail = notificationJobRepository.findById(pendingEmailJob.getId()).orElseThrow();
        assertThat(List.of(cancelledSms, cancelledEmail)).allSatisfy(job -> {
            assertThat(job.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
            assertThat(job.getNextAttemptAt()).isNull();
            assertThat(job.getProviderStatus()).isEqualTo("DONOR_DELETED");
        });
        assertThat(notificationRetryScheduler.processDueRetries()).isZero();

        // Even if an unprocessed job existed in PENDING state, claimAndPrepare refuses to send and cancels it
        NotificationJob strayPending = new NotificationJob();
        strayPending.setDonorRegistration(entity1);
        strayPending.setChannel(NotificationChannel.EMAIL);
        strayPending.setNotificationType(NotificationType.DONATION_REMINDER);
        strayPending.setIdempotencyKey("STRAY-" + UUID.randomUUID());
        strayPending.setRecipient("nethmi@sliit.lk");
        strayPending.setStatus(NotificationStatus.PENDING);
        strayPending.setNextAttemptAt(Instant.now());
        strayPending = notificationJobRepository.saveAndFlush(strayPending);
        assertThat(notificationJobTxHelper.claimAndPrepare(strayPending.getId())).isNull();
        assertThat(notificationJobRepository.findById(strayPending.getId()).orElseThrow().getStatus())
            .isEqualTo(NotificationStatus.CANCELLED);

        // 5. Audit log created without ever storing password
        JsonNode deleteJson = objectMapper.readTree(deleteResult.getResponse().getContentAsString());
        UUID auditId = UUID.fromString(deleteJson.get("auditId").asText());
        DonorDeletionAudit audit = deletionAuditRepository.findById(auditId).orElseThrow();
        assertThat(audit.getDonorRegistrationId()).isEqualTo(reg1.registrationId());
        assertThat(audit.getAdminUserId()).isEqualTo(adminSession.admin().getId());
        assertThat(audit.getAdminEmail()).isEqualTo("lead-admin@sliit.lk");
        assertThat(audit.getAction()).isEqualTo("SOFT_DELETE");
        assertThat(audit.getOutcome()).isEqualTo("SUCCEEDED");
        assertThat(audit.getActionAt()).isNotNull();
        assertThat(audit.getReleasedSlotId()).isEqualTo(slot1.getId());
        assertThat(audit.getInvalidatedTicketId()).isEqualTo(ticket1.getId());
        assertThat(audit.getDetailNote()).doesNotContain("DeleteSecret#2027");
    }

    @Test
    void rejectsWrongPasswordDifferentAdminPasswordValidationAndTriggersRateLimitLockout()
        throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 5);
        DonorRegistrationResponse reg = registerDonor("Tharindu Jayawardena", "tharindu@sliit.lk");

        // Second admin account exists with a different password
        createAdmin("other-admin@sliit.lk", "Other Admin", "OtherAdminPass#99");
        AdminSession admin1 = signInAsAdmin(
            "primary-admin@sliit.lk",
            "Primary Admin",
            "PrimaryAdminPass#11"
        );

        // Blank password / unacknowledged rejected by validation (400)
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(admin1.session())
                    .cookie(admin1.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin1.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new AdminDeleteDonorRequest("", true)))
            )
            .andExpect(status().isBadRequest());

        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(admin1.session())
                    .cookie(admin1.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin1.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("PrimaryAdminPass#11", false)
                        )
                    )
            )
            .andExpect(status().isBadRequest());

        // Attempting deletion with a DIFFERENT admin account's password is rejected (attempt 1)
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(admin1.session())
                    .cookie(admin1.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin1.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("OtherAdminPass#99", true)
                        )
                    )
            )
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("PASSWORD_VERIFICATION_FAILED"));

        // 4 more failed attempts with wrong password (total 5 failures -> triggers lockout)
        for (int i = 0; i < 4; i++) {
            mockMvc
                .perform(
                    delete("/api/admin/donors/{id}", reg.registrationId())
                        .session(admin1.session())
                        .cookie(admin1.xsrfCookie())
                        .header("X-XSRF-TOKEN", admin1.xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new AdminDeleteDonorRequest("WrongGuess-" + i, true)
                            )
                        )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_VERIFICATION_FAILED"));
        }

        // 6th attempt is blocked with 429 lockout even when supplying the correct password
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(admin1.session())
                    .cookie(admin1.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin1.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("PrimaryAdminPass#11", true)
                        )
                    )
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("DELETE_RATE_LIMITED"))
            .andExpect(header().exists("Retry-After"));

        // Donor remained untouched & failed audits were recorded without passwords
        DonorRegistration untouched = donorRegistrationRepository.findById(reg.registrationId()).orElseThrow();
        assertThat(untouched.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        List<DonorDeletionAudit> audits =
            deletionAuditRepository.findByDonorRegistrationIdOrderByActionAtDescCreatedAtDesc(
                reg.registrationId()
            );
        assertThat(audits).hasSize(6);
        assertThat(audits.get(0).getOutcome()).isEqualTo("REJECTED_RATE_LIMITED");
        assertThat(audits)
            .noneMatch(a -> a.getDetailNote() != null && a.getDetailNote().contains("Pass"));
    }

    @Test
    void rejectsUnauthenticatedAndMissingCsrfRequests() throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 5);
        DonorRegistrationResponse reg = registerDonor("Dilshan Fernando", "dilshan@sliit.lk");

        // Unauthenticated
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("SomePass#2027", true)
                        )
                    )
            )
            .andExpect(status().isForbidden());

        AdminSession adminSession = signInAsAdmin(
            "csrf-admin@sliit.lk",
            "CSRF Admin",
            "CsrfSecret#2027"
        );

        // Missing CSRF token
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(adminSession.session())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("CsrfSecret#2027", true)
                        )
                    )
            )
            .andExpect(status().isForbidden());

        assertThat(
            donorRegistrationRepository.findById(reg.registrationId()).orElseThrow().getStatus()
        )
            .isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void handlesNonexistentDonorAndRepeatedDeletionSafely() throws Exception {
        EventConfig event = createConfirmedEvent();
        TimeSlot slot = createSlot(event, "9:00 AM - 9:30 AM", 0, 3);
        DonorRegistrationResponse reg = registerDonor("Hiruni Wijesinghe", "hiruni@sliit.lk");

        AdminSession adminSession = signInAsAdmin(
            "repeat-admin@sliit.lk",
            "Repeat Admin",
            "RepeatPass#2027"
        );

        UUID unknownId = UUID.randomUUID();
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", unknownId)
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("RepeatPass#2027", true)
                        )
                    )
            )
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("DONOR_NOT_FOUND"));

        assertThat(
            deletionAuditRepository.findByDonorRegistrationIdOrderByActionAtDescCreatedAtDesc(
                unknownId
            )
        )
            .singleElement()
            .satisfies(a -> assertThat(a.getOutcome()).isEqualTo("REJECTED_NOT_FOUND"));

        // First delete succeeds and releases 1 seat
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("RepeatPass#2027", true)
                        )
                    )
            )
            .andExpect(status().isOk());

        // Second delete rejected with 409 ALREADY_DELETED and slot stays at 0 (no double decrement)
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("RepeatPass#2027", true)
                        )
                    )
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ALREADY_DELETED"));

        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().getAllocatedCount())
            .isZero();

        List<DonorDeletionAudit> donorAudits =
            deletionAuditRepository.findByDonorRegistrationIdOrderByActionAtDescCreatedAtDesc(
                reg.registrationId()
            );
        assertThat(donorAudits).hasSize(2);
        assertThat(donorAudits.get(0).getOutcome()).isEqualTo("REJECTED_ALREADY_DELETED");
        assertThat(donorAudits.get(1).getOutcome()).isEqualTo("SUCCEEDED");
    }

    @Test
    void hidesDeletedDonorFromListsExportsAndDashboardWhilePreservingCheckInAudit()
        throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 5);

        DonorRegistrationResponse checkedInDonor = registerDonor("Deleted CheckedIn", "delcheck@sliit.lk");
        DonorRegistrationResponse activeDonor = registerDonor("Active Donor", "active@sliit.lk");

        AdminSession adminSession = signInAsAdmin(
            "ops-admin@sliit.lk",
            "Operations Admin",
            "OpsSecret#2027"
        );

        // Confirm check-in for donor 1 before deleting
        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                checkedInDonor.registrationId(),
                                checkedInDonor.ticketId(),
                                CheckInMethod.MANUAL_ENTRY
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        // Soft-delete checked-in donor
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", checkedInDonor.registrationId())
                    .session(adminSession.session())
                    .cookie(adminSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("OpsSecret#2027", true)
                        )
                    )
            )
            .andExpect(status().isOk());

        // Donor list hides deleted donor
        mockMvc
            .perform(get("/api/admin/donors").session(adminSession.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].donorName").value("Active Donor"));

        // Donor detail returns 404
        mockMvc
            .perform(
                get("/api/admin/donors/{id}", checkedInDonor.registrationId())
                    .session(adminSession.session())
            )
            .andExpect(status().isNotFound());

        // Excel export excludes deleted donor
        MvcResult excelResult = mockMvc
            .perform(get("/api/admin/donors/export/excel").session(adminSession.session()))
            .andExpect(status().isOk())
            .andReturn();
        try (
            XSSFWorkbook wb = new XSSFWorkbook(
                new ByteArrayInputStream(excelResult.getResponse().getContentAsByteArray())
            )
        ) {
            Sheet sheet = wb.getSheetAt(0);
            List<String> names = new ArrayList<>();
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row != null && row.getCell(1) != null) {
                    names.add(row.getCell(1).getStringCellValue());
                }
            }
            assertThat(names).containsExactly("Active Donor");
        }

        // Dashboard overview excludes deleted donor from totals, checked-in count, and recent check-ins
        mockMvc
            .perform(get("/api/admin/dashboard/overview").session(adminSession.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRegisteredDonors").value(1))
            .andExpect(jsonPath("$.checkedInDonors").value(0))
            .andExpect(jsonPath("$.awaitingCheckInDonors").value(1))
            .andExpect(jsonPath("$.totalSlotAllocated").value(1))
            .andExpect(jsonPath("$.recentCheckIns.length()").value(0));

        // Historical donor_check_ins record is preserved in DB and Check-in History endpoint does not break
        assertThat(donorCheckInRepository.findByDonorRegistrationId(checkedInDonor.registrationId()))
            .isPresent();
        mockMvc
            .perform(get("/api/admin/check-ins").session(adminSession.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void concurrentDeletionRequestsDeleteAndReleaseSeatExactlyOnce() throws Exception {
        EventConfig event = createConfirmedEvent();
        TimeSlot slot = createSlot(event, "9:00 AM - 9:30 AM", 0, 2);
        DonorRegistrationResponse reg = registerDonor("Concurrent Target", "concurrent@sliit.lk");

        AdminSession adminSession = signInAsAdmin(
            "conc-admin@sliit.lk",
            "Concurrency Admin",
            "ConcPass#2027"
        );

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Future<Integer>> futures = new ArrayList<>();

        String payload = objectMapper.writeValueAsString(
            new AdminDeleteDonorRequest("ConcPass#2027", true)
        );

        for (int i = 0; i < threads; i++) {
            futures.add(
                pool.submit(() -> {
                    startGate.await(5, TimeUnit.SECONDS);
                    int statusCode = mockMvc
                        .perform(
                            delete("/api/admin/donors/{id}", reg.registrationId())
                                .session(adminSession.session())
                                .cookie(adminSession.xsrfCookie())
                                .header("X-XSRF-TOKEN", adminSession.xsrfToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload)
                        )
                        .andReturn()
                        .getResponse()
                        .getStatus();
                    if (statusCode == 200) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 409) {
                        conflictCount.incrementAndGet();
                    }
                    return statusCode;
                })
            );
        }

        startGate.countDown();
        for (Future<Integer> future : futures) {
            future.get(15, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(threads - 1);
        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().getAllocatedCount())
            .isZero();
        assertThat(
            donorRegistrationRepository.findById(reg.registrationId()).orElseThrow().getStatus()
        )
            .isEqualTo(RegistrationStatus.DELETED);
    }
}
