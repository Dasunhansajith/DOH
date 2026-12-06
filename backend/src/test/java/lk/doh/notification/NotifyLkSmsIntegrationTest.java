package lk.doh.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import lk.doh.admin.AdminLoginRequest;
import lk.doh.admin.AdminNotificationSendRequest;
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
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.QrCodeRenderer;
import lk.doh.ticket.QrTicketGenerationException;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotifyLkSmsIntegrationTest {

    private static HttpServer mockNotifyServer;
    private static int mockPort;
    private static final AtomicInteger mockHttpStatus = new AtomicInteger(200);
    private static final AtomicReference<String> mockResponseJson =
        new AtomicReference<>("{\"status\":\"success\",\"data\":\"Sent\"}");
    private static final List<Map<String, String>> capturedRequests = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void startMockNotifyServer() throws IOException {
        mockNotifyServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockNotifyServer.createContext("/api/v1/send", exchange -> {
            String rawBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> parsed = new LinkedHashMap<>();
            for (String pair : rawBody.split("&")) {
                if (pair.isBlank()) continue;
                String[] parts = pair.split("=", 2);
                parsed.put(
                    URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                    parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : ""
                );
            }
            capturedRequests.add(parsed);

            byte[] out = mockResponseJson.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(mockHttpStatus.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        mockNotifyServer.start();
        mockPort = mockNotifyServer.getAddress().getPort();
    }

    @AfterAll
    static void stopMockNotifyServer() {
        if (mockNotifyServer != null) {
            mockNotifyServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void configureNotifyLkProperties(DynamicPropertyRegistry registry) {
        registry.add("app.notification.sms.provider", () -> "notify_lk");
        registry.add("app.notification.sms.enabled", () -> "true");
        registry.add("app.notification.sms.notify-lk.api-url", () -> "http://127.0.0.1:" + mockPort + "/api/v1/send");
        registry.add("app.notification.sms.notify-lk.user-id", () -> "99001");
        registry.add("app.notification.sms.notify-lk.api-key", () -> "test-notify-api-key");
        registry.add("app.notification.sms.notify-lk.sender-id", () -> "NotifyDEMO");
    }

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
    private NotificationQueueService notificationQueueService;

    @Autowired
    private CampaignNotificationLifecycleService lifecycleService;

    @Autowired
    private NotificationRetryScheduler retryScheduler;

    @Autowired
    private TransactionalSmsProvider smsProvider;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoSpyBean
    private QrCodeRenderer qrCodeRenderer;

    private boolean originalWaitlistSetting;

    @BeforeEach
    void setup() {
        originalWaitlistSetting = registrationProperties.isAllowWaitlistWhenFull();
        registrationProperties.setAllowWaitlistWhenFull(true);
        mockHttpStatus.set(200);
        mockResponseJson.set("{\"status\":\"success\",\"data\":\"Sent\"}");
        capturedRequests.clear();
        Mockito.reset(qrCodeRenderer);
        cleanup();
    }

    @AfterEach
    void teardown() throws Exception {
        Thread.sleep(50);
        registrationProperties.setAllowWaitlistWhenFull(originalWaitlistSetting);
        Mockito.reset(qrCodeRenderer);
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
        admin.setEmail("notifylk-admin@sliit.lk");
        admin.setFullName("Notify Test Coordinator");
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
                            new AdminLoginRequest("notifylk-admin@sliit.lk", "StrongAdmin#2027")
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

    private EventConfig createEvent(EventScheduleStatus scheduleStatus) {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(scheduleStatus);
        event.setEventDate(LocalDate.of(2027, 9, 20));
        event.setStartTime(LocalTime.of(9, 0));
        event.setEndTime(LocalTime.of(10, 0));
        event.setVenue("SLIIT Main Auditorium");
        event.setVenueAddress("New Kandy Road, Malabe");
        event.setSlotDurationMinutes(30);
        event.setDefaultSlotCapacity(10);
        event.setTimeZone("Asia/Colombo");
        return eventConfigRepository.saveAndFlush(event);
    }

    private TimeSlot createActiveSlot(EventConfig event, int capacity) {
        return createActiveSlot(event, capacity, 0);
    }

    private TimeSlot createActiveSlot(EventConfig event, int capacity, int hourOffset) {
        Instant start = Instant.parse("2027-09-20T03:30:00Z").plusSeconds(hourOffset * 1800L);
        Instant end = start.plusSeconds(1800L);
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel(hourOffset == 0 ? "9:00 AM - 9:30 AM" : "9:30 AM - 10:00 AM");
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setMaxCapacity(capacity);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        return timeSlotRepository.saveAndFlush(slot);
    }

    private DonorRegistrationResponse registerConfirmedDonor(String name, String email, String phone) {
        return registrationService.registerDonor(
            new DonorRegistrationRequest(
                name,
                email,
                phone,
                LocalDate.of(2002, 4, 15),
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
    void autoSendsExactlyOneSmsOnConfirmedRegistrationPreventsDuplicatesAndPreservesManualResend()
        throws Exception {
        assertThat(smsProvider).isInstanceOf(NotifyLkSmsProvider.class);

        EventConfig event = createEvent(EventScheduleStatus.CONFIRMED);
        createActiveSlot(event, 10);

        DonorRegistrationResponse reg = registerConfirmedDonor(
            "Kasun Perera",
            "kasun@example.com",
            "0771234567"
        );
        assertThat(reg.registrationStatus()).isEqualTo(RegistrationStatus.CONFIRMED);

        // Automatic Notify.lk SMS is enqueued & delivered strictly after commit
        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                List<NotificationJob> smsJobs = notificationJobRepository
                    .findByDonorRegistrationId(reg.registrationId())
                    .stream()
                    .filter(j -> j.getChannel() == NotificationChannel.SMS)
                    .toList();
                assertThat(smsJobs).hasSize(1);
                assertThat(smsJobs.get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
                assertThat(smsJobs.get(0).getNotificationType())
                    .isEqualTo(NotificationType.APPOINTMENT_CONFIRMED);
                assertThat(smsJobs.get(0).getProviderName()).isEqualTo("notify_lk");
                assertThat(smsJobs.get(0).getProviderStatus()).isEqualTo("SENT");
            });

        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0))
            .containsEntry("user_id", "99001")
            .containsEntry("api_key", "test-notify-api-key")
            .containsEntry("sender_id", "NotifyDEMO")
            .containsEntry("to", "94771234567");
        assertThat(capturedRequests.get(0).get("message"))
            .startsWith("Drops of Hope 2027: Dear Kasun Perera,")
            .contains("9:00 AM-9:30 AM")
            .endsWith("Please bring your QR ticket. - FCSC SLIIT");

        // Duplicate prevention on retry / donor update / repeated enqueue
        NotificationJob duplicate = transactionTemplate.execute(status -> {
            DonorRegistration reloaded = donorRegistrationRepository
                .findById(reg.registrationId())
                .orElseThrow();
            return notificationQueueService.queueAppointmentSmsIfEligible(reloaded);
        });
        assertThat(duplicate).isNull();
        assertThat(capturedRequests).hasSize(1);

        AdminSession admin = signInAsAdmin();

        mockMvc
            .perform(get("/api/admin/notifications/providers/status").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.smsConfigured").value(true))
            .andExpect(jsonPath("$.smsProviderName").value("notify_lk"))
            .andExpect(jsonPath("$.smsSenderId").value("NotifyDEMO"));

        // Non-forced manual send skips already-notified donor automatically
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
                                List.of(reg.registrationId()),
                                false
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(0))
            .andExpect(jsonPath("$.skippedBreakdown.ALREADY_NOTIFIED_FOR_VERSION").value(1));

        // Explicit manual resend (forceResend=true) remains preserved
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
                                List.of(reg.registrationId()),
                                true
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queuedCount").value(1));

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> assertThat(capturedRequests).hasSize(2));

        // History masks donor phone number and tracks Notify.lk delivery
        mockMvc
            .perform(
                get("/api/admin/notifications/history")
                    .param("channel", "SMS")
                    .session(admin.session())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].providerName").value("notify_lk"))
            .andExpect(jsonPath("$.items[0].status").value("SENT"))
            .andExpect(jsonPath("$.items[0].maskedRecipient").value("+947***567"));
    }

    @Test
    void waitsUntilPendingDonorAndSlotAreConfirmedBeforeSendingExactlyOneSms() throws Exception {
        EventConfig draftEvent = createEvent(EventScheduleStatus.DRAFT);

        // 1. Register while event schedule is still DRAFT -> PENDING_SLOT, 0 SMS queued
        DonorRegistrationResponse pendingReg = registerConfirmedDonor(
            "Nimali Silva",
            "nimali@example.com",
            "0712345678"
        );
        assertThat(pendingReg.registrationStatus()).isEqualTo(RegistrationStatus.PENDING_SLOT);
        Thread.sleep(100);
        assertThat(capturedRequests).isEmpty();
        assertThat(notificationJobRepository.findAll())
            .noneMatch(j -> j.getChannel() == NotificationChannel.SMS);

        // 2. Confirm schedule while donor is STILL PENDING_SLOT -> 0 SMS queued
        createActiveSlot(draftEvent, 5);
        AdminSession admin = signInAsAdmin();
        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("CONFIRMED"));

        Thread.sleep(100);
        assertThat(capturedRequests).isEmpty();

        // 3. Allocate pending donor & confirm slot -> exactly 1 automatic SMS sent after commit
        mockMvc
            .perform(
                post("/api/admin/slots/allocations/pending/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedCount").value(1));

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                List<NotificationJob> smsJobs = notificationJobRepository
                    .findByDonorRegistrationId(pendingReg.registrationId())
                    .stream()
                    .filter(j -> j.getChannel() == NotificationChannel.SMS)
                    .toList();
                assertThat(smsJobs).hasSize(1);
                assertThat(smsJobs.get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
            });

        assertThat(capturedRequests).hasSize(1);
        assertThat(capturedRequests.get(0))
            .containsEntry("to", "94712345678")
            .containsEntry("sender_id", "NotifyDEMO");
        assertThat(capturedRequests.get(0).get("message")).contains("Nimali Silva");
    }

    @Test
    void doesNotSendSmsOnFailedRegistrationNoConsentWaitlistedOrCancelledDonors()
        throws Exception {
        EventConfig event = createEvent(EventScheduleStatus.CONFIRMED);
        createActiveSlot(event, 1);

        // 1. Failed registration (rolled back mid-transaction) -> 0 SMS
        doThrow(new QrTicketGenerationException("Simulated QR failure"))
            .when(qrCodeRenderer)
            .renderPngDataUrl(any());
        assertThatThrownBy(() ->
            registerConfirmedDonor("Failed Donor", "fail@example.com", "0779998888")
        ).isInstanceOf(QrTicketGenerationException.class);
        Mockito.reset(qrCodeRenderer);

        Thread.sleep(100);
        assertThat(capturedRequests).isEmpty();
        assertThat(notificationJobRepository.findAll())
            .noneMatch(j -> j.getChannel() == NotificationChannel.SMS);

        // Fill the single slot with first donor
        DonorRegistrationResponse d1 = registerConfirmedDonor("Slot Holder", "holder@example.com", "0771112222");
        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> assertThat(capturedRequests).hasSize(1));
        capturedRequests.clear();

        // 2. Waitlisted donors (while slot 1 is full) receive 0 SMS until promoted
        DonorRegistrationResponse waitlisted = registerConfirmedDonor(
            "Waitlisted Donor",
            "wait@example.com",
            "0773334444"
        );
        DonorRegistrationResponse d2 = registerConfirmedDonor(
            "Waitlisted For Lifecycle",
            "lifecycle-sms@example.com",
            "0775556666"
        );
        assertThat(waitlisted.registrationStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
        assertThat(d2.registrationStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
        Thread.sleep(100);
        assertThat(capturedRequests).isEmpty();

        // 3. Direct queue checks block cancelled and no-consent donors
        TimeSlot secondSlot = createActiveSlot(event, 5, 1);
        transactionTemplate.executeWithoutResult(status -> {
            DonorRegistration w = donorRegistrationRepository
                .findById(waitlisted.registrationId())
                .orElseThrow();
            w.setStatus(RegistrationStatus.CONFIRMED);
            w.setTimeSlot(secondSlot);
            w.setNotificationConsent(false);
            donorRegistrationRepository.saveAndFlush(w);
            assertThat(notificationQueueService.queueAppointmentSmsIfEligible(w)).isNull();

            w.setNotificationConsent(true);
            w.setStatus(RegistrationStatus.CANCELLED);
            donorRegistrationRepository.saveAndFlush(w);
            assertThat(notificationQueueService.queueAppointmentSmsIfEligible(w)).isNull();
        });
        assertThat(capturedRequests).isEmpty();

        // 4. Promoting an eligible donor via CampaignNotificationLifecycleService sends exactly 1 SMS
        lifecycleService.assignOrChangeDonorTimeSlot(d2.registrationId(), secondSlot.getId(), "PROMOTE-1");
        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> assertThat(capturedRequests).hasSize(1));
        assertThat(capturedRequests.get(0)).containsEntry("to", "94775556666");
        assertThat(d1).isNotNull();
    }

    @Test
    void schedulesRetryOnTransientNotifyLkErrorAndRecoversOnSubsequentSuccess() throws Exception {
        EventConfig event = createEvent(EventScheduleStatus.CONFIRMED);
        createActiveSlot(event, 10);

        mockHttpStatus.set(503);
        mockResponseJson.set("{\"status\":\"error\",\"message\":\"Gateway temporarily unavailable for 94771234567\"}");

        DonorRegistrationResponse reg = registerConfirmedDonor(
            "Retry Donor",
            "retry.sms@example.com",
            "0771234567"
        );

        Awaitility.await()
            .atMost(5, TimeUnit.SECONDS)
            .untilAsserted(() -> {
                NotificationJob job = notificationJobRepository
                    .findByDonorRegistrationId(reg.registrationId())
                    .stream()
                    .filter(j -> j.getChannel() == NotificationChannel.SMS)
                    .findFirst()
                    .orElseThrow();
                assertThat(job.getStatus()).isEqualTo(NotificationStatus.QUEUED);
                assertThat(job.getRetryCount()).isEqualTo(1);
                assertThat(job.getLastError()).doesNotContain("94771234567");
                assertThat(job.getLastError()).doesNotContain("test-notify-api-key");
            });

        NotificationJob queuedJob = notificationJobRepository
            .findByDonorRegistrationId(reg.registrationId())
            .stream()
            .filter(j -> j.getChannel() == NotificationChannel.SMS)
            .findFirst()
            .orElseThrow();
        queuedJob.setNextAttemptAt(Instant.now().minusSeconds(2));
        notificationJobRepository.saveAndFlush(queuedJob);

        mockHttpStatus.set(200);
        mockResponseJson.set("{\"status\":\"success\",\"data\":\"Sent\"}");
        int retried = retryScheduler.processDueRetries();
        assertThat(retried).isEqualTo(1);

        NotificationJob completed = notificationJobRepository.findById(queuedJob.getId()).orElseThrow();
        assertThat(completed.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(completed.getProviderStatus()).isEqualTo("SENT");
        assertThat(completed.getLastError()).isNull();
    }
}
