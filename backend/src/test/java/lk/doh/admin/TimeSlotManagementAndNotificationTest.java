package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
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
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AdminUser;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.notification.CampaignNotificationLifecycleService;
import lk.doh.notification.EmailDeliveryException;
import lk.doh.notification.EmailSendResult;
import lk.doh.notification.NotificationRetryScheduler;
import lk.doh.notification.NotificationTemplateService;
import lk.doh.notification.SmsDeliveryException;
import lk.doh.notification.SmsSendResult;
import lk.doh.notification.TransactionalEmailProvider;
import lk.doh.notification.TransactionalSmsProvider;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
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
class TimeSlotManagementAndNotificationTest {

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
    private RegistrationService registrationService;

    @Autowired
    private RegistrationProperties registrationProperties;

    @Autowired
    private CampaignNotificationLifecycleService lifecycleService;

    @Autowired
    private NotificationTemplateService templateService;

    @Autowired
    private NotificationRetryScheduler retryScheduler;

    @MockitoSpyBean
    private TransactionalEmailProvider emailProvider;

    @MockitoSpyBean
    private TransactionalSmsProvider smsProvider;

    private boolean originalWaitlistSetting;

    @BeforeEach
    void setup() {
        originalWaitlistSetting = registrationProperties.isAllowWaitlistWhenFull();
        registrationProperties.setAllowWaitlistWhenFull(true);
        reset(emailProvider, smsProvider);
        cleanup();
    }

    @AfterEach
    void teardown() {
        registrationProperties.setAllowWaitlistWhenFull(originalWaitlistSetting);
        reset(emailProvider, smsProvider);
        cleanup();
    }

    private void cleanup() {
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
        admin.setEmail("slots-admin@sliit.lk");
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
                    .cookie(xsrfCookie)
                    .header("X-XSRF-TOKEN", csrfToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("slots-admin@sliit.lk", "StrongAdmin#2027")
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

    private EventConfig createDraftEvent() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.DRAFT);
        event.setSlotDurationMinutes(30);
        event.setDefaultSlotCapacity(20);
        event.setTimeZone("Asia/Colombo");
        return eventConfigRepository.saveAndFlush(event);
    }

    private DonorRegistrationResponse registerPublicDonor(int index) {
        return registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Donor " + index,
                "donor" + index + "@example.com",
                String.format("077%07d", index),
                LocalDate.of(2000, 5, 10),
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

    @Test
    void enforcesAdminSecurityAndCsrfOnTimeSlotAndNotificationEndpoints() throws Exception {
        createDraftEvent();

        // Unauthenticated requests blocked
        mockMvc.perform(get("/api/admin/slots/overview")).andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/notifications/providers/status"))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/slots/confirm")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/notifications/send")).andExpect(status().isForbidden());

        // Authenticated without CSRF header blocked on state-changing routes
        AdminSession admin = signInAsAdmin();
        mockMvc
            .perform(post("/api/admin/slots/generate").session(admin.session()))
            .andExpect(status().isForbidden());
    }

    @Test
    void validatesDraftScheduleGenerationConfirmationAndNoAutoNotificationSent() throws Exception {
        createDraftEvent();
        AdminSession admin = signInAsAdmin();

        // Before confirmation: registration receives PENDING_SLOT without assigning a slot
        DonorRegistrationResponse pendingResp = registerPublicDonor(1);
        assertThat(pendingResp.registrationStatus()).isEqualTo(RegistrationStatus.PENDING_SLOT);
        assertThat(pendingResp.assignedTimeSlot()).isNull();
        assertThat(pendingResp.eventDate()).isNull();

        // Invalid time range rejected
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
                                LocalDate.of(2027, 8, 21),
                                "SLIIT Main Auditorium",
                                "New Kandy Rd, Malabe",
                                LocalTime.of(11, 0),
                                LocalTime.of(9, 0),
                                "Asia/Colombo",
                                30,
                                20
                            )
                        )
                    )
            )
            .andExpect(status().isBadRequest());

        // Confirming without slots rejected
        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isBadRequest());

        // Save valid draft 09:00 -> 10:30 (3 x 30-min consecutive slots, 20 seats each)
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
                                LocalDate.of(2027, 8, 21),
                                "SLIIT Main Auditorium",
                                "New Kandy Rd, Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(10, 30),
                                "Asia/Colombo",
                                30,
                                20
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("DRAFT"));

        // Generate slots
        mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slots.length()").value(3))
            .andExpect(jsonPath("$.slots[0].capacity").value(20))
            .andExpect(jsonPath("$.slots[1].capacity").value(20))
            .andExpect(jsonPath("$.slots[2].capacity").value(20));

        // Confirm schedule
        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.scheduleConfirmedAt").isNotEmpty());

        // CRITICAL: Confirming schedule must NEVER automatically create APPOINTMENT_CONFIRMED email or SMS jobs
        List<NotificationJob> jobsAfterConfirm = notificationJobRepository.findAll();
        assertThat(jobsAfterConfirm)
            .noneMatch(j -> j.getNotificationType() == NotificationType.APPOINTMENT_CONFIRMED)
            .noneMatch(j -> j.getChannel() == NotificationChannel.SMS);
    }

    @Test
    void enforcesFcfsRolloverNoRebalanceOnCapacityIncreaseAndCapacityDecreaseValidation()
        throws Exception {
        createDraftEvent();
        AdminSession admin = signInAsAdmin();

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
                                LocalDate.of(2027, 8, 22),
                                "SLIIT Engineering Auditorium",
                                "Malabe Campus",
                                LocalTime.of(9, 0),
                                LocalTime.of(10, 30),
                                "Asia/Colombo",
                                30,
                                20
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        MvcResult genRes = mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andReturn();

        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk());

        JsonNode genJson = objectMapper.readTree(genRes.getResponse().getContentAsString());
        UUID slot1Id = UUID.fromString(genJson.get("slots").get(0).get("slotId").asText());
        UUID slot2Id = UUID.fromString(genJson.get("slots").get(1).get("slotId").asText());
        UUID slot3Id = UUID.fromString(genJson.get("slots").get(2).get("slotId").asText());

        // 1. Register Donors 1..20 -> all assigned Slot 1; Donor 21 -> Slot 2
        for (int i = 1; i <= 20; i++) {
            DonorRegistrationResponse r = registerPublicDonor(i);
            assertThat(r.registrationStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
            assertThat(r.assignedTimeSlot().slotId()).isEqualTo(slot1Id);
            assertThat(r.eventDate()).isEqualTo(LocalDate.of(2027, 8, 22));
            assertThat(r.venue()).isEqualTo("SLIIT Engineering Auditorium");
        }
        DonorRegistrationResponse donor21 = registerPublicDonor(21);
        assertThat(donor21.assignedTimeSlot().slotId()).isEqualTo(slot2Id);

        // Register Donors 22..45 (fills Slot 2 to 20/20 and Slot 3 to 5/20)
        for (int i = 22; i <= 45; i++) {
            DonorRegistrationResponse r = registerPublicDonor(i);
            assertThat(r.registrationStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        }

        // Snapshot existing Slot 2 & Slot 3 donor IDs before capacity edit
        List<UUID> originalSlot2Donors = donorRegistrationRepository
            .findByTimeSlotIdOrderByCreatedAtAscIdAsc(slot2Id)
            .stream()
            .map(DonorRegistration::getId)
            .toList();
        List<UUID> originalSlot3Donors = donorRegistrationRepository
            .findByTimeSlotIdOrderByCreatedAtAscIdAsc(slot3Id)
            .stream()
            .map(DonorRegistration::getId)
            .toList();
        assertThat(originalSlot2Donors).hasSize(20);
        assertThat(originalSlot3Donors).hasSize(5);

        // 2. Decreasing Slot 1 below 20 must fail (400 BAD_REQUEST)
        mockMvc
            .perform(
                patch("/api/admin/slots/{slotId}/capacity", slot1Id)
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new UpdateSlotCapacityRequest(19, null)))
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("CAPACITY_BELOW_ALLOCATED"));

        // 3. Increase Slot 1 from 20 -> 30
        mockMvc
            .perform(
                patch("/api/admin/slots/{slotId}/capacity", slot1Id)
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new UpdateSlotCapacityRequest(30, null)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.capacity").value(30))
            .andExpect(jsonPath("$.availableSeats").value(10))
            .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // CRITICAL NO-REBALANCE CHECK: Slot 2 & Slot 3 donors remained completely untouched
        assertThat(
            donorRegistrationRepository
                .findByTimeSlotIdOrderByCreatedAtAscIdAsc(slot2Id)
                .stream()
                .map(DonorRegistration::getId)
                .toList()
        ).containsExactlyElementsOf(originalSlot2Donors);
        assertThat(
            donorRegistrationRepository
                .findByTimeSlotIdOrderByCreatedAtAscIdAsc(slot3Id)
                .stream()
                .map(DonorRegistration::getId)
                .toList()
        ).containsExactlyElementsOf(originalSlot3Donors);

        // 4. NEXT 10 new donors fill newly available Slot 1 seats (21..30) before Donor 11 resumes Slot 3
        for (int i = 46; i <= 55; i++) {
            DonorRegistrationResponse futureDonor = registerPublicDonor(i);
            assertThat(futureDonor.assignedTimeSlot().slotId()).isEqualTo(slot1Id);
        }
        DonorRegistrationResponse overflowToSlot3 = registerPublicDonor(56);
        assertThat(overflowToSlot3.assignedTimeSlot().slotId()).isEqualTo(slot3Id);
    }

    @Test
    void handlesPendingAllocationWaitlistOverflowExplicitPromotionAndConcurrentSeatSafety()
        throws Exception {
        createDraftEvent();
        AdminSession admin = signInAsAdmin();

        // Register 5 donors while DRAFT (all PENDING_SLOT)
        List<UUID> pendingOrder = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            DonorRegistrationResponse r = registerPublicDonor(i);
            assertThat(r.registrationStatus()).isEqualTo(RegistrationStatus.PENDING_SLOT);
            pendingOrder.add(r.registrationId());
        }

        // Configure 1 slot (capacity 3) and confirm schedule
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
                                LocalDate.of(2027, 9, 1),
                                "SLIIT New Building",
                                "Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(9, 30),
                                "Asia/Colombo",
                                30,
                                3
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        MvcResult genRes = mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andReturn();
        UUID onlySlotId = UUID.fromString(
            objectMapper.readTree(genRes.getResponse().getContentAsString())
                .get("slots").get(0).get("slotId").asText()
        );

        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk());

        // Preview Pending Allocation: 3 will assign, 2 waitlisted
        mockMvc
            .perform(get("/api/admin/slots/allocations/pending/preview").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleQueueCount").value(5))
            .andExpect(jsonPath("$.projectedAssignedCount").value(3))
            .andExpect(jsonPath("$.projectedWaitlistedCount").value(2));

        // Execute Pending Allocation
        mockMvc
            .perform(
                post("/api/admin/slots/allocations/pending/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedCount").value(3))
            .andExpect(jsonPath("$.waitlistedCount").value(2));

        // Re-running is idempotent (0 pending remaining)
        mockMvc
            .perform(
                post("/api/admin/slots/allocations/pending/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processedCount").value(0));

        // New registration when full -> WAITLISTED
        DonorRegistrationResponse donor6 = registerPublicDonor(6);
        assertThat(donor6.registrationStatus()).isEqualTo(RegistrationStatus.WAITLISTED);

        // Increase slot capacity from 3 -> 4 and explicitly promote oldest waitlisted donor
        mockMvc
            .perform(
                patch("/api/admin/slots/{slotId}/capacity", onlySlotId)
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new UpdateSlotCapacityRequest(4, null)))
            )
            .andExpect(status().isOk());

        mockMvc
            .perform(
                post("/api/admin/slots/allocations/waitlist/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedCount").value(1));

        // Increase capacity by 3 more (4 -> 7) and run 6 concurrent registrations -> max 3 can confirm, 3 waitlisted
        mockMvc
            .perform(
                patch("/api/admin/slots/{slotId}/capacity", onlySlotId)
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new UpdateSlotCapacityRequest(7, null)))
            )
            .andExpect(status().isOk());

        int threadCount = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<DonorRegistrationResponse>> futures = new ArrayList<>();
        for (int i = 100; i < 100 + threadCount; i++) {
            final int idx = i;
            futures.add(
                pool.submit(() -> {
                    gate.await(5, TimeUnit.SECONDS);
                    return registerPublicDonor(idx);
                })
            );
        }
        gate.countDown();
        int confirmedConcurrent = 0;
        int waitlistedConcurrent = 0;
        for (Future<DonorRegistrationResponse> f : futures) {
            DonorRegistrationResponse res = f.get(15, TimeUnit.SECONDS);
            if (res.registrationStatus() == RegistrationStatus.CONFIRMED) confirmedConcurrent++;
            if (res.registrationStatus() == RegistrationStatus.WAITLISTED) waitlistedConcurrent++;
        }
        pool.shutdown();

        assertThat(confirmedConcurrent).isEqualTo(3);
        assertThat(waitlistedConcurrent).isEqualTo(3);
        TimeSlot finalSlot = timeSlotRepository.findById(onlySlotId).orElseThrow();
        assertThat(finalSlot.getAllocatedCount()).isEqualTo(7);
    }

    @Test
    void separatesEmailAndSmsActionsEnforcesConsentDuplicateProtectionAndRetryLifecycle()
        throws Exception {
        createDraftEvent();
        AdminSession admin = signInAsAdmin();

        // Configure & confirm event schedule with 1 slot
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
                                LocalDate.of(2027, 9, 15),
                                "SLIIT Auditorium",
                                "New Kandy Road, Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(9, 30),
                                "Asia/Colombo",
                                30,
                                2
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        MvcResult genRes = mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andReturn();
        UUID slot1Id = UUID.fromString(
            objectMapper.readTree(genRes.getResponse().getContentAsString())
                .get("slots").get(0).get("slotId").asText()
        );

        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk());

        // Donor 1: CONFIRMED + consent=true
        DonorRegistrationResponse d1 = registerPublicDonor(201);
        // Donor 2: CONFIRMED + consent=false
        DonorRegistrationResponse d2 = registerPublicDonor(202);
        DonorRegistration reg2 = donorRegistrationRepository.findById(d2.registrationId()).orElseThrow();
        reg2.setNotificationConsent(false);
        donorRegistrationRepository.saveAndFlush(reg2);
        // Donor 3: WAITLISTED (excluded)
        registerPublicDonor(203);

        // Let initial disabled registration-time auto-notifications settle before stubbing spies
        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                List<NotificationJob> initialJobs =
                    notificationJobRepository.findByDonorRegistrationId(d1.registrationId());
                assertThat(initialJobs).hasSize(2);
                assertThat(initialJobs)
                    .allSatisfy(j -> assertThat(j.getStatus()).isEqualTo(NotificationStatus.DELIVERY_DISABLED));
            });

        // Configure provider spies to accept Email & SMS cleanly
        doReturn(true).when(emailProvider).isConfigured();
        doReturn("smtp-mock").when(emailProvider).getProviderName();
        doReturn(new EmailSendResult("smtp-mock", "msg-email-1"))
            .when(emailProvider)
            .sendEmail(any());

        doReturn(true).when(smsProvider).isConfigured();
        doReturn("mock-sms").when(smsProvider).providerName();
        doReturn(new SmsSendResult("mock-sms", "sms-id-1", "ACCEPTED"))
            .when(smsProvider)
            .sendSms(any());

        // 1. Preview Email: evaluates Confirmed donors (d1 eligible, d2 NO_NOTIFICATION_CONSENT)
        mockMvc
            .perform(
                post("/api/admin/notifications/preview")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationPreviewRequest(NotificationChannel.EMAIL, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleCount").value(1))
            .andExpect(jsonPath("$.excludedCount").value(1))
            .andExpect(jsonPath("$.exclusionBreakdown.NO_NOTIFICATION_CONSENT").value(1))
            .andExpect(
                jsonPath("$.sampleSubject")
                    .value("Drops of Hope 2027 — Your Donation Appointment Is Confirmed")
            );

        // 2. Send Email -> ONLY EMAIL queued & dispatched (SMS provider NEVER invoked!)
        MvcResult emailSendRes = mockMvc
            .perform(
                post("/api/admin/notifications/send")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationSendRequest(NotificationChannel.EMAIL, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(1))
            .andReturn();

        UUID emailJobId = UUID.fromString(
            objectMapper.readTree(emailSendRes.getResponse().getContentAsString())
                .get("queuedJobIds").get(0).asText()
        );

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                NotificationJob job = notificationJobRepository.findById(emailJobId).orElseThrow();
                assertThat(job.getStatus()).isEqualTo(NotificationStatus.SENT);
                assertThat(job.getDeliveredAt()).isNull();
            });
        verify(smsProvider, never()).sendSms(any());

        // 3. Sending Email again for same appointmentVersion skips duplicate
        mockMvc
            .perform(
                post("/api/admin/notifications/send")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationSendRequest(NotificationChannel.EMAIL, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(0))
            .andExpect(jsonPath("$.skippedBreakdown.ALREADY_NOTIFIED_FOR_VERSION").value(1));

        // 4. Preview & Send SMS independently
        mockMvc
            .perform(
                post("/api/admin/notifications/preview")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationPreviewRequest(NotificationChannel.SMS, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleCount").value(1))
            .andExpect(jsonPath("$.smsSegmentCount").isNumber())
            .andExpect(
                jsonPath("$.sampleBody").value(
                    org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith("Drops of Hope 2027: Dear Donor 201,"),
                        org.hamcrest.Matchers.endsWith("Please bring your QR ticket. - FCSC SLIIT")
                    )
                )
            );

        MvcResult smsSendRes = mockMvc
            .perform(
                post("/api/admin/notifications/send")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationSendRequest(NotificationChannel.SMS, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(1))
            .andReturn();

        UUID smsJobId = UUID.fromString(
            objectMapper.readTree(smsSendRes.getResponse().getContentAsString())
                .get("queuedJobIds").get(0).asText()
        );

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                NotificationJob job = notificationJobRepository.findById(smsJobId).orElseThrow();
                assertThat(job.getStatus()).isEqualTo(NotificationStatus.SENT);
                assertThat(job.getProviderName()).isEqualTo("mock-sms");
                assertThat(job.getDeliveredAt()).isNull();
            });

        // Explicit delivery confirmation promotes SENT -> DELIVERED
        mockMvc
            .perform(
                post("/api/admin/notifications/{jobId}/confirm-delivery", smsJobId)
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .param("providerStatus", "DELIVERED_BY_CARRIER")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.delivered").value(true));

        NotificationJob deliveredSms = notificationJobRepository.findById(smsJobId).orElseThrow();
        assertThat(deliveredSms.getStatus()).isEqualTo(NotificationStatus.DELIVERED);
        assertThat(deliveredSms.getDeliveredAt()).isNotNull();

        // 5. Slot change bumps appointmentVersion -> donor becomes eligible again for notification
        EventConfig event = eventConfigRepository.findByEditionYear(2027).orElseThrow();
        TimeSlot newSlot = new TimeSlot();
        newSlot.setEvent(event);
        newSlot.setSlotLabel("09:30 AM – 10:00 AM");
        newSlot.setStartTime(d1.assignedTimeSlot().endTime());
        newSlot.setEndTime(d1.assignedTimeSlot().endTime().plusSeconds(1800));
        newSlot.setMaxCapacity(5);
        newSlot.setAllocatedCount(0);
        newSlot.setActive(true);
        newSlot = timeSlotRepository.saveAndFlush(newSlot);

        lifecycleService.assignOrChangeDonorTimeSlot(d1.registrationId(), newSlot.getId(), "MOVE-TEST");

        // Now Email preview shows 1 eligible donor again for appointmentVersion v2!
        mockMvc
            .perform(
                post("/api/admin/notifications/preview")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationPreviewRequest(NotificationChannel.EMAIL, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleCount").value(1))
            .andExpect(jsonPath("$.eligibleRecipients[0].appointmentVersion").value(2));

        // 6. Failed non-retryable SMS records FAILED cleanly, never crashes request
        doThrow(new SmsDeliveryException("Invalid gateway route", false))
            .when(smsProvider)
            .sendSms(any());

        MvcResult failedSmsRes = mockMvc
            .perform(
                post("/api/admin/notifications/send")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminNotificationSendRequest(NotificationChannel.SMS, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(1))
            .andReturn();

        UUID failedJobId = UUID.fromString(
            objectMapper.readTree(failedSmsRes.getResponse().getContentAsString())
                .get("queuedJobIds").get(0).asText()
        );
        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                NotificationJob job = notificationJobRepository.findById(failedJobId).orElseThrow();
                assertThat(job.getStatus()).isEqualTo(NotificationStatus.FAILED);
                assertThat(job.getLastError()).contains("Invalid gateway route");
            });

        // Verify exact Appointment Confirmed email was sent cleanly (separately from lifecycle registration/slot emails)
        verify(emailProvider, times(1))
            .sendEmail(
                org.mockito.ArgumentMatchers.argThat(
                    m ->
                        "Drops of Hope 2027 — Your Donation Appointment Is Confirmed"
                            .equals(m.subject())
                            && m.plainTextBody().contains("Dear Donor 201,")
                            && m.plainTextBody().contains("New Kandy Road, Malabe")
                )
            );
    }
}
