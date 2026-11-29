package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import java.time.ZoneId;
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
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AdminUser;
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
import lk.doh.notification.EmailNotificationDispatchService;
import lk.doh.notification.EmailSendResult;
import lk.doh.notification.SmsSendResult;
import lk.doh.notification.TransactionalEmailProvider;
import lk.doh.notification.TransactionalSmsProvider;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.DonorSlotReassignmentAuditRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import lk.doh.ticket.TicketVerificationRequest;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventDateAndSlotReassignmentIntegrationTest {

    private static final ZoneId COLOMBO_ZONE = ZoneId.of("Asia/Colombo");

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
    private DonorSlotReassignmentAuditRepository auditRepository;

    @Autowired
    private QrTicketRepository qrTicketRepository;

    @Autowired
    private QrTicketRedemptionTokenRepository redemptionTokenRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private RegistrationProperties registrationProperties;

    @Autowired
    private EmailNotificationDispatchService emailDispatchService;

    @Autowired
    private TicketVerificationRateLimitFilter verificationRateLimitFilter;

    @MockitoSpyBean
    private TransactionalEmailProvider emailProvider;

    @MockitoSpyBean
    private TransactionalSmsProvider smsProvider;

    private boolean originalWaitlistSetting;

    @BeforeEach
    void setup() {
        originalWaitlistSetting = registrationProperties.isAllowWaitlistWhenFull();
        registrationProperties.setAllowWaitlistWhenFull(true);
        verificationRateLimitFilter.resetBuckets();
        reset(emailProvider, smsProvider);
        cleanup();
    }

    @AfterEach
    void teardown() {
        registrationProperties.setAllowWaitlistWhenFull(originalWaitlistSetting);
        verificationRateLimitFilter.resetBuckets();
        reset(emailProvider, smsProvider);
        cleanup();
    }

    private void cleanup() {
        auditRepository.deleteAll();
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        adminUserRepository.deleteAll();
    }

    private record AdminSession(MockHttpSession session, Cookie xsrfCookie, String xsrfToken) {}

    private AdminSession signInAsAdmin() throws Exception {
        AdminUser admin = new AdminUser();
        admin.setEmail("date-slot-admin@sliit.lk");
        admin.setFullName("FCSC Coordinator");
        admin.setPasswordHash(passwordEncoder.encode("StrongAdmin#2027"));
        admin.setRole("ROLE_ADMIN");
        admin.setActive(true);
        adminUserRepository.saveAndFlush(admin);

        MvcResult csrfResult = mockMvc.perform(get("/api/admin/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrfToken = objectMapper
            .readTree(csrfResult.getResponse().getContentAsString())
            .get("token")
            .asText();

        MvcResult loginResult = mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(csrfCtx(xsrfCookie))
                    .header("X-XSRF-TOKEN", csrfToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("date-slot-admin@sliit.lk", "StrongAdmin#2027")
                        )
                    )
            )
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        Cookie updatedXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeCookie = updatedXsrf != null ? updatedXsrf : xsrfCookie;
        String activeToken = activeCookie != null ? activeCookie.getValue() : csrfToken;
        return new AdminSession(session, activeCookie, activeToken);
    }

    private Cookie csrfCtx(Cookie c) {
        return c;
    }

    private List<TimeSlot> seedConfirmedCampaign(
        AdminSession admin,
        LocalDate initialDate,
        int defaultCapacity
    ) throws Exception {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.DRAFT);
        event.setSlotDurationMinutes(30);
        event.setDefaultSlotCapacity(defaultCapacity);
        event.setTimeZone("Asia/Colombo");
        eventConfigRepository.saveAndFlush(event);

        mockMvc
            .perform(
                put("/api/admin/slots/config/draft")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminSlotEventConfigRequest(
                                "Drops of Hope 2027",
                                initialDate,
                                "SLIIT Main Auditorium",
                                "New Kandy Road, Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(10, 30),
                                "Asia/Colombo",
                                30,
                                defaultCapacity
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slots.length()").value(3));

        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk());

        return timeSlotRepository.findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(
            eventConfigRepository.findByEditionYear(2027).orElseThrow().getId()
        );
    }

    private DonorRegistrationResponse registerPublicDonor(int index) {
        return registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Donor " + index,
                "donor" + index + "@example.com",
                String.format("077%07d", index),
                LocalDate.of(2000, 6, 15),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
    }

    private String decodeQrToken(DonorRegistrationResponse resp) throws Exception {
        byte[] pngBytes = Base64
            .getDecoder()
            .decode(resp.qrCodeDataUrl().substring("data:image/png;base64,".length()));
        var image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        String decoded = new MultiFormatReader()
            .decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))),
                Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE)
            )
            .getText();
        return decoded.substring("http://localhost:5173/ticket/verify?token=".length());
    }

    @Test
    void confirmsEventDateChangePreservesSlotsDonorsQrTicketsAndInvalidatesObsoleteNotifications()
        throws Exception {
        AdminSession admin = signInAsAdmin();
        LocalDate initialDate = LocalDate.of(2026, 12, 1);
        LocalDate updatedDate = LocalDate.of(2027, 7, 12);
        List<TimeSlot> initialSlots = seedConfirmedCampaign(admin, initialDate, 2);

        DonorRegistrationResponse d1 = registerPublicDonor(1);
        DonorRegistrationResponse d2 = registerPublicDonor(2);
        DonorRegistrationResponse d3 = registerPublicDonor(3);
        assertThat(d1.assignedTimeSlot().slotId()).isEqualTo(initialSlots.get(0).getId());
        assertThat(d2.assignedTimeSlot().slotId()).isEqualTo(initialSlots.get(0).getId());
        assertThat(d3.assignedTimeSlot().slotId()).isEqualTo(initialSlots.get(1).getId());

        // Seed one SENT notification (simulating donor previously notified) and one obsolete QUEUED job
        DonorRegistration d1Entity = donorRegistrationRepository.findById(d1.registrationId()).orElseThrow();
        NotificationJob sentV1 = new NotificationJob();
        sentV1.setDonorRegistration(d1Entity);
        sentV1.setChannel(NotificationChannel.EMAIL);
        sentV1.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        sentV1.setIdempotencyKey("SENT-V1-" + d1Entity.getId());
        sentV1.setRecipient(d1Entity.getEmail());
        sentV1.setAppointmentVersion(1);
        sentV1.setStatus(NotificationStatus.SENT);
        sentV1.setSentAt(Instant.now());
        notificationJobRepository.saveAndFlush(sentV1);

        NotificationJob staleQueued = new NotificationJob();
        staleQueued.setDonorRegistration(d1Entity);
        staleQueued.setChannel(NotificationChannel.SMS);
        staleQueued.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        staleQueued.setIdempotencyKey("STALE-QUEUED-" + d1Entity.getId());
        staleQueued.setRecipient(d1Entity.getPhone());
        staleQueued.setAppointmentVersion(1);
        staleQueued.setStatus(NotificationStatus.QUEUED);
        notificationJobRepository.saveAndFlush(staleQueued);

        // Unauthorized & missing CSRF rejected
        mockMvc
            .perform(get("/api/admin/slots/config/date-change-impact").param("newDate", updatedDate.toString()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(put("/api/admin/slots/config/draft").session(admin.session()))
            .andExpect(status().isForbidden());

        // Changing operating hours with assigned donors still rejected
        mockMvc
            .perform(
                put("/api/admin/slots/config/draft")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminSlotEventConfigRequest(
                                "Drops of Hope 2027",
                                initialDate,
                                "SLIIT Main Auditorium",
                                "New Kandy Road, Malabe",
                                LocalTime.of(8, 0),
                                LocalTime.of(12, 0),
                                "Asia/Colombo",
                                30,
                                2
                            )
                        )
                    )
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("SLOTS_ALREADY_ALLOCATED"));

        // Impact preview reports exact affected & previously notified donors
        mockMvc
            .perform(
                get("/api/admin/slots/config/date-change-impact")
                    .session(admin.session())
                    .param("newDate", updatedDate.toString())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.previousEventDate").value(initialDate.toString()))
            .andExpect(jsonPath("$.newEventDate").value(updatedDate.toString()))
            .andExpect(jsonPath("$.assignedDonorsAffected").value(3))
            .andExpect(jsonPath("$.previouslyNotifiedDonors").value(1));

        // Edit confirmed event date -> SUCCEEDS even with assigned donors!
        mockMvc
            .perform(
                put("/api/admin/slots/config/draft")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminSlotEventConfigRequest(
                                "Drops of Hope 2027",
                                updatedDate,
                                "SLIIT Main Auditorium",
                                "New Kandy Road, Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(10, 30),
                                "Asia/Colombo",
                                30,
                                2
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventDate").value(updatedDate.toString()))
            .andExpect(jsonPath("$.donorsNeedingUpdatedNotification").value(1));

        // Slots preserved with exact same IDs, counts, and local times on new date
        List<TimeSlot> afterSlots = timeSlotRepository.findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(
            eventConfigRepository.findByEditionYear(2027).orElseThrow().getId()
        );
        assertThat(afterSlots).hasSize(3);
        assertThat(afterSlots.get(0).getId()).isEqualTo(initialSlots.get(0).getId());
        assertThat(afterSlots.get(0).getAllocatedCount()).isEqualTo(2);
        assertThat(afterSlots.get(1).getAllocatedCount()).isEqualTo(1);
        assertThat(afterSlots.get(0).getStartTime().atZone(COLOMBO_ZONE).toLocalDate())
            .isEqualTo(updatedDate);
        assertThat(afterSlots.get(0).getStartTime().atZone(COLOMBO_ZONE).toLocalTime())
            .isEqualTo(LocalTime.of(9, 0));

        // Donor registrations & slot assignments preserved, appointmentVersion incremented v1 -> v2
        DonorRegistration reloadedD1 = donorRegistrationRepository.findById(d1.registrationId()).orElseThrow();
        DonorRegistration reloadedD3 = donorRegistrationRepository.findById(d3.registrationId()).orElseThrow();
        assertThat(reloadedD1.getTimeSlot().getId()).isEqualTo(initialSlots.get(0).getId());
        assertThat(reloadedD3.getTimeSlot().getId()).isEqualTo(initialSlots.get(1).getId());
        assertThat(reloadedD1.getAppointmentVersion()).isEqualTo(2);
        assertThat(reloadedD3.getAppointmentVersion()).isEqualTo(2);

        // Obsolete queued SMS job marked CANCELLED and can NEVER dispatch
        NotificationJob reloadedStale = notificationJobRepository.findById(staleQueued.getId()).orElseThrow();
        assertThat(reloadedStale.getStatus()).isEqualTo(NotificationStatus.CANCELLED);

        // Even a stale PENDING job from v1 that somehow escaped bulk cancellation is blocked at dispatch time!
        NotificationJob lateStaleEmail = new NotificationJob();
        lateStaleEmail.setDonorRegistration(reloadedD1);
        lateStaleEmail.setChannel(NotificationChannel.EMAIL);
        lateStaleEmail.setNotificationType(NotificationType.APPOINTMENT_CONFIRMED);
        lateStaleEmail.setIdempotencyKey("LATE-STALE-EMAIL-" + UUID.randomUUID());
        lateStaleEmail.setRecipient(reloadedD1.getEmail());
        lateStaleEmail.setAppointmentVersion(1);
        lateStaleEmail.setStatus(NotificationStatus.PENDING);
        lateStaleEmail = notificationJobRepository.saveAndFlush(lateStaleEmail);

        emailDispatchService.dispatchJob(lateStaleEmail.getId());
        verify(emailProvider, never()).sendEmail(any());
        assertThat(notificationJobRepository.findById(lateStaleEmail.getId()).orElseThrow().getStatus())
            .isEqualTo(NotificationStatus.CANCELLED);

        // QR tickets remain intact & verify cleanly with new event date
        String rawToken = decodeQrToken(d1);
        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new TicketVerificationRequest(rawToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"))
            .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.assignedTimeSlot.slotId").value(initialSlots.get(0).getId().toString()));
    }

    @Test
    void manualSlotReassignmentPreservesCountsAuditQrAndUpdatedNotificationsAndFcfs()
        throws Exception {
        AdminSession admin = signInAsAdmin();
        LocalDate eventDate = LocalDate.of(2027, 8, 18);
        List<TimeSlot> slots = seedConfirmedCampaign(admin, eventDate, 2);
        UUID slot1Id = slots.get(0).getId();
        UUID slot2Id = slots.get(1).getId();
        UUID slot3Id = slots.get(2).getId();

        // Mark slot 3 inactive to test inactive rejection
        TimeSlot slot3 = timeSlotRepository.findById(slot3Id).orElseThrow();
        slot3.setActive(false);
        timeSlotRepository.saveAndFlush(slot3);

        // Fill slot 1 (d1, d2) -> slot 1 now 2/2 FULL; d3 in slot 2 -> slot 2 now 1/2
        DonorRegistrationResponse d1 = registerPublicDonor(11);
        DonorRegistrationResponse d2 = registerPublicDonor(12);
        DonorRegistrationResponse d3 = registerPublicDonor(13);

        // Validation errors on reassignment:
        // 1. Same slot rejected (400)
        mockMvc
            .perform(
                patch("/api/admin/donors/{id}/time-slot", d1.registrationId())
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new ReassignDonorSlotRequest(slot1Id, "Same")))
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("SAME_SLOT_SELECTED"));

        // 2. Inactive destination slot rejected (400)
        mockMvc
            .perform(
                patch("/api/admin/donors/{id}/time-slot", d1.registrationId())
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new ReassignDonorSlotRequest(slot3Id, "Inactive")))
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("DESTINATION_SLOT_INACTIVE"));

        // 3. Full destination slot rejected (409) when trying to move d3 -> slot 1 (2/2)
        mockMvc
            .perform(
                patch("/api/admin/donors/{id}/time-slot", d3.registrationId())
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new ReassignDonorSlotRequest(slot1Id, "Full")))
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DESTINATION_SLOT_FULL"));

        // 4. Valid reassignment: move d1 from Slot 1 (2/2) -> Slot 2 (1/2)
        mockMvc
            .perform(
                patch("/api/admin/donors/{id}/time-slot", d1.registrationId())
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new ReassignDonorSlotRequest(slot2Id, "Donor requested later slot")
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.previousSlotId").value(slot1Id.toString()))
            .andExpect(jsonPath("$.newSlotId").value(slot2Id.toString()))
            .andExpect(jsonPath("$.appointmentVersion").value(2));

        // Verify exact counts: Slot 1 = 1/2, Slot 2 = 2/2
        assertThat(timeSlotRepository.findById(slot1Id).orElseThrow().getAllocatedCount()).isEqualTo(1);
        assertThat(timeSlotRepository.findById(slot2Id).orElseThrow().getAllocatedCount()).isEqualTo(2);

        // Audit record exists & visible in donor detail API
        List<DonorSlotReassignmentAudit> audits =
            auditRepository.findByDonorRegistrationIdOrderByCreatedAtDesc(d1.registrationId());
        assertThat(audits).hasSize(1);
        assertThat(audits.get(0).getAdminEmail()).isEqualTo("date-slot-admin@sliit.lk");
        assertThat(audits.get(0).getReason()).isEqualTo("Donor requested later slot");
        assertThat(audits.get(0).getAppointmentVersion()).isEqualTo(2);

        mockMvc
            .perform(get("/api/admin/donors/{id}", d1.registrationId()).session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.appointmentVersion").value(2))
            .andExpect(jsonPath("$.slotChangeHistory.length()").value(1));

        // FCFS Rule Preserved: next newly registered donor d4 receives freed Slot 1!
        DonorRegistrationResponse d4 = registerPublicDonor(14);
        assertThat(d4.assignedTimeSlot().slotId()).isEqualTo(slot1Id);
        assertThat(timeSlotRepository.findById(slot1Id).orElseThrow().getAllocatedCount()).isEqualTo(2);

        // QR ticket remains valid for reassigned donor
        String d1Token = decodeQrToken(d1);
        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new TicketVerificationRequest(d1Token)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"));

        // Updated Email & SMS notifications use updated templates & subjects when sent for d1 (v2)
        doReturn(true).when(emailProvider).isConfigured();
        doReturn("smtp-mock").when(emailProvider).getProviderName();
        doReturn(new EmailSendResult("smtp-mock", "upd-email-1"))
            .when(emailProvider)
            .sendEmail(any());

        doReturn(true).when(smsProvider).isConfigured();
        doReturn("mock-sms").when(smsProvider).providerName();
        doReturn(new SmsSendResult("mock-sms", "upd-sms-1", "ACCEPTED"))
            .when(smsProvider)
            .sendSms(any());

        mockMvc
            .perform(
                post("/api/admin/notifications/preview")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationPreviewRequest(
                                NotificationChannel.EMAIL,
                                List.of(d1.registrationId()),
                                false
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(
                jsonPath("$.sampleSubject")
                    .value("Drops of Hope 2027 — Updated Donation Appointment Details")
            );

        mockMvc
            .perform(
                post("/api/admin/notifications/send")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationSendRequest(
                                NotificationChannel.SMS,
                                List.of(d1.registrationId()),
                                false
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(1));

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() ->
                verify(smsProvider, times(1))
                    .sendSms(
                        org.mockito.ArgumentMatchers.argThat(
                            m ->
                                m.text().contains("your appointment details have been updated:")
                                    && m.text().contains("existing QR ticket")
                        )
                    )
            );
    }

    @Test
    void concurrentManualReassignmentsAndRegistrationsMaintainExactCapacityWithoutDeadlocks()
        throws Exception {
        AdminSession admin = signInAsAdmin();
        List<TimeSlot> slots = seedConfirmedCampaign(admin, LocalDate.of(2027, 9, 25), 5);
        UUID slot1Id = slots.get(0).getId();
        UUID slot2Id = slots.get(1).getId();

        // Register 5 donors into Slot 1 (5/5 full), leaving Slot 2 with 5 free seats
        List<DonorRegistrationResponse> donorsInSlot1 = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            donorsInSlot1.add(registerPublicDonor(50 + i));
        }
        // Fill 3 seats of Slot 2, leaving ONLY 2 free seats in Slot 2!
        for (int i = 1; i <= 3; i++) {
            registerPublicDonor(60 + i);
        }
        assertThat(timeSlotRepository.findById(slot1Id).orElseThrow().getAllocatedCount()).isEqualTo(5);
        assertThat(timeSlotRepository.findById(slot2Id).orElseThrow().getAllocatedCount()).isEqualTo(3);

        // Simultaneously race 4 reassignment requests from Slot 1 -> Slot 2 AND 3 new public registrations
        int totalTasks = 7;
        ExecutorService pool = Executors.newFixedThreadPool(totalTasks);
        CountDownLatch gate = new CountDownLatch(1);
        AtomicInteger successfulReassignments = new AtomicInteger(0);
        AtomicInteger rejectedReassignments = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            UUID donorId = donorsInSlot1.get(i).registrationId();
            futures.add(
                pool.submit(() -> {
                    gate.await(5, TimeUnit.SECONDS);
                    MvcResult res = mockMvc
                        .perform(
                            patch("/api/admin/donors/{id}/time-slot", donorId)
                                .session(admin.session())
                                .cookie(admin.xsrfCookie())
                                .header("X-XSRF-TOKEN", admin.xsrfToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                    objectMapper.writeValueAsString(
                                        new ReassignDonorSlotRequest(slot2Id, "Concurrent move")
                                    )
                                )
                        )
                        .andReturn();
                    if (res.getResponse().getStatus() == 200) {
                        successfulReassignments.incrementAndGet();
                    } else {
                        rejectedReassignments.incrementAndGet();
                    }
                    return null;
                })
            );
        }

        for (int i = 0; i < 3; i++) {
            final int regIdx = 70 + i;
            futures.add(
                pool.submit(() -> {
                    gate.await(5, TimeUnit.SECONDS);
                    registerPublicDonor(regIdx);
                    return null;
                })
            );
        }

        gate.countDown();
        for (Future<?> f : futures) {
            f.get(20, TimeUnit.SECONDS);
        }
        pool.shutdown();

        TimeSlot finalSlot1 = timeSlotRepository.findById(slot1Id).orElseThrow();
        TimeSlot finalSlot2 = timeSlotRepository.findById(slot2Id).orElseThrow();
        assertThat(finalSlot1.getAllocatedCount()).isBetween(0, finalSlot1.getMaxCapacity());
        assertThat(finalSlot2.getAllocatedCount()).isBetween(0, finalSlot2.getMaxCapacity());
        assertThat(successfulReassignments.get() + rejectedReassignments.get()).isEqualTo(4);
    }
}

