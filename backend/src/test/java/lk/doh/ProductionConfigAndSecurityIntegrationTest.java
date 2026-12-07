package lk.doh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import lk.doh.admin.AdminLoginRequest;
import lk.doh.admin.AdminSlotEventConfigRequest;
import lk.doh.admin.UpdateRegistrationSettingsRequest;
import lk.doh.config.GoogleSheetsProperties;
import lk.doh.config.NotificationProperties;
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.entity.AdminUser;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.repository.AdminActivityAuditRepository;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorCheckInRepository;
import lk.doh.repository.DonorDeletionAuditRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.DonorSlotReassignmentAuditRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import lk.doh.ticket.TicketVerificationRequest;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "test"})
class ProductionConfigAndSecurityIntegrationTest {

    private static final String VERCEL_ORIGIN = "https://dropofhope.vercel.app";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private NotificationProperties notificationProperties;

    @Autowired
    private GoogleSheetsProperties googleSheetsProperties;

    @Autowired
    private RegistrationProperties registrationProperties;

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
    private DonorCheckInRepository checkInRepository;

    @Autowired
    private DonorDeletionAuditRepository deletionAuditRepository;

    @Autowired
    private DonorSlotReassignmentAuditRepository slotReassignmentAuditRepository;

    @Autowired
    private AdminActivityAuditRepository activityAuditRepository;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private TicketVerificationRateLimitFilter rateLimitFilter;

    @BeforeEach
    void setup() {
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() {
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    private void cleanup() {
        activityAuditRepository.deleteAll();
        deletionAuditRepository.deleteAll();
        slotReassignmentAuditRepository.deleteAll();
        checkInRepository.deleteAll();
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        adminUserRepository.deleteAll();
    }

    private AdminUser createLeadAdmin() {
        AdminUser admin = new AdminUser();
        admin.setEmail("prod-admin@sliit.lk");
        admin.setFullName("Production Lead Coordinator");
        admin.setPasswordHash(passwordEncoder.encode("StrongProdAdmin#2027"));
        admin.setRole("LEAD_ADMIN");
        admin.setActive(true);
        return adminUserRepository.saveAndFlush(admin);
    }

    @Test
    void prodProfileDisablesEmailAndGoogleSheetsAndEnforcesCrossOriginCorsCsrfAndCookies()
        throws Exception {
        assertThat(notificationProperties.isEmailEnabled()).isFalse();
        assertThat(googleSheetsProperties.isEnabled()).isFalse();
        assertThat(registrationProperties.isDefaultOpenOnInit()).isFalse();
        assertThat(registrationProperties.isSyncOpenFlagOnStartup()).isFalse();

        // Untrusted origin is rejected on CORS preflight
        mockMvc
            .perform(
                options("/api/admin/auth/me")
                    .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
            )
            .andExpect(status().isForbidden());

        // Production Vercel origin receives exact CORS credentials headers
        mockMvc
            .perform(
                options("/api/admin/auth/me")
                    .header(HttpHeaders.ORIGIN, VERCEL_ORIGIN)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, X-XSRF-TOKEN")
            )
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, VERCEL_ORIGIN))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        createLeadAdmin();

        // 1. CSRF endpoint issues SameSite=None; Secure cookie
        MvcResult csrfResult = mockMvc
            .perform(get("/api/admin/auth/csrf").header(HttpHeaders.ORIGIN, VERCEL_ORIGIN))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, VERCEL_ORIGIN))
            .andReturn();

        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        assertThat(xsrfCookie.getSecure()).isTrue();
        assertThat(xsrfCookie.getAttribute("SameSite")).isEqualTo("None");
        assertThat(xsrfCookie.isHttpOnly()).isFalse();
        String csrfToken = objectMapper.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();

        // 2. Login establishes session; session persists on /me
        MvcResult loginResult = mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .header(HttpHeaders.ORIGIN, VERCEL_ORIGIN)
                    .cookie(xsrfCookie)
                    .header("X-XSRF-TOKEN", csrfToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("prod-admin@sliit.lk", "StrongProdAdmin#2027")
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("prod-admin@sliit.lk"))
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc
            .perform(
                get("/api/admin/auth/me")
                    .header(HttpHeaders.ORIGIN, VERCEL_ORIGIN)
                    .session(session)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessLevel").value("LEAD_ADMIN"));

        // 3. Logout clears session cookie with SameSite=None and Secure
        Cookie latestXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeXsrf = latestXsrf != null ? latestXsrf : xsrfCookie;
        String activeToken = activeXsrf != null ? activeXsrf.getValue() : csrfToken;

        MvcResult logoutRes = mockMvc
            .perform(
                post("/api/admin/auth/logout")
                    .header(HttpHeaders.ORIGIN, VERCEL_ORIGIN)
                    .session(session)
                    .cookie(activeXsrf)
                    .header("X-XSRF-TOKEN", activeToken)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.loggedOut").value(true))
            .andReturn();

        List<String> logoutCookies = logoutRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(logoutCookies)
            .anyMatch(c ->
                c.contains("DOH_ADMIN_SESSION=")
                    && c.contains("Max-Age=0")
                    && c.contains("SameSite=None")
                    && c.contains("Secure")
            );
    }

    @Test
    void supportsProductionSetupFlowFromClosedDraftToOpenFcfsRegistrationQrVerifyAndQueuedSms()
        throws Exception {
        // Seed initial production-equivalent state: DRAFT, closed registration, 0 active slots
        EventConfig initial = new EventConfig();
        initial.setEditionYear(2027);
        initial.setEventName("Drops of Hope 2027");
        initial.setRegistrationOpen(false);
        initial.setAutoSlotAllocationEnabled(true);
        initial.setScheduleStatus(EventScheduleStatus.DRAFT);
        initial.setSlotDurationMinutes(30);
        initial.setDefaultSlotCapacity(1);
        initial.setTimeZone("Asia/Colombo");
        eventConfigRepository.saveAndFlush(initial);

        // Public API reflects closed DRAFT state
        mockMvc
            .perform(get("/api/public/event"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("DRAFT"))
            .andExpect(jsonPath("$.registrationCurrentlyOpen").value(false))
            .andExpect(jsonPath("$.activeSlotCount").value(0));

        // Public registration rejected while closed
        DonorRegistrationRequest donorReq = new DonorRegistrationRequest(
            "Kavinda Jayawardena",
            "kavinda@sliit.lk",
            "0774455667",
            LocalDate.of(2002, 8, 12),
            null,
            true,
            "IT23123456",
            lk.doh.entity.Faculty.FACULTY_OF_COMPUTING,
            lk.doh.entity.AcademicYear.YEAR_3,
            lk.doh.entity.Semester.SEMESTER_1,
            true
        );
        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(donorReq))
            )
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("REGISTRATION_CLOSED"));

        // Admin logs in
        createLeadAdmin();
        MvcResult csrfRes = mockMvc.perform(get("/api/admin/auth/csrf")).andReturn();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        String csrfToken = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("token").asText();
        MvcResult loginRes = mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(xsrfCookie)
                    .header("X-XSRF-TOKEN", csrfToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("prod-admin@sliit.lk", "StrongProdAdmin#2027")
                        )
                    )
            )
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        Cookie activeXsrf = loginRes.getResponse().getCookie("XSRF-TOKEN");
        Cookie cookieToSend = activeXsrf != null ? activeXsrf : xsrfCookie;
        String tokenToSend = cookieToSend != null ? cookieToSend.getValue() : csrfToken;

        // Admin configures date, time, venue, generates 1 slot (capacity 1), confirms, and opens registration
        mockMvc
            .perform(
                put("/api/admin/slots/config/draft")
                    .session(session)
                    .cookie(cookieToSend)
                    .header("X-XSRF-TOKEN", tokenToSend)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminSlotEventConfigRequest(
                                "Drops of Hope 2027",
                                LocalDate.of(2027, 10, 14),
                                "SLIIT Main Auditorium",
                                "New Kandy Road, Malabe",
                                LocalTime.of(9, 0),
                                LocalTime.of(9, 30),
                                "Asia/Colombo",
                                30,
                                1
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        mockMvc
            .perform(
                post("/api/admin/slots/generate")
                    .session(session)
                    .cookie(cookieToSend)
                    .header("X-XSRF-TOKEN", tokenToSend)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slots.length()").value(1));

        mockMvc
            .perform(
                post("/api/admin/slots/confirm")
                    .session(session)
                    .cookie(cookieToSend)
                    .header("X-XSRF-TOKEN", tokenToSend)
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("CONFIRMED"));

        mockMvc
            .perform(
                put("/api/admin/settings/registration")
                    .session(session)
                    .cookie(cookieToSend)
                    .header("X-XSRF-TOKEN", tokenToSend)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateRegistrationSettingsRequest(true, null, null)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationSettings.currentlyOpenEffective").value(true));

        // Public API now shows OPEN, CONFIRMED, 1 slot & 1 seat remaining
        mockMvc
            .perform(get("/api/public/event"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scheduleStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.registrationCurrentlyOpen").value(true))
            .andExpect(jsonPath("$.activeSlotCount").value(1))
            .andExpect(jsonPath("$.remainingSlotCapacity").value(1));

        // First registration confirms FCFS slot + generates valid QR ticket + safely handles disabled Email & SMS
        MvcResult regRes = mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(donorReq))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.assignedTimeSlot.slotLabel").value("9:00 AM - 9:30 AM"))
            .andExpect(jsonPath("$.qrCodeDataUrl").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")))
            .andReturn();

        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString());
        String qrDataUrl = regJson.get("qrCodeDataUrl").asText();
        byte[] pngBytes = Base64.getDecoder().decode(qrDataUrl.substring("data:image/png;base64,".length()));
        String qrUrl = new MultiFormatReader()
            .decode(
                new BinaryBitmap(
                    new HybridBinarizer(
                        new BufferedImageLuminanceSource(ImageIO.read(new ByteArrayInputStream(pngBytes)))
                    )
                ),
                Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE)
            )
            .getText();
        assertThat(qrUrl).startsWith("https://dropofhope.vercel.app/ticket/verify?token=");
        String rawToken = qrUrl.substring("https://dropofhope.vercel.app/ticket/verify?token=".length());

        // QR ticket verification succeeds
        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new TicketVerificationRequest(rawToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"))
            .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"));

        // Second donor when capacity is full gets WAITLISTED (capacity enforcement)
        DonorRegistrationRequest donor2 = new DonorRegistrationRequest(
            "Second Donor",
            "second@sliit.lk",
            "0712233445",
            LocalDate.of(2003, 5, 1),
            null,
            false,
            null,
            null,
            null,
            null,
            true
        );
        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(donor2))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus").value("WAITLISTED"));

        // Verify disabled SMS & Email jobs never sent real messages
        Awaitility.await()
            .atMost(java.util.concurrent.TimeUnit.SECONDS.toMillis(5), java.util.concurrent.TimeUnit.MILLISECONDS)
            .untilAsserted(() -> {
                List<NotificationJob> jobs = notificationJobRepository.findAll();
                assertThat(jobs)
                    .anyMatch(j ->
                        j.getChannel() == NotificationChannel.SMS
                            && j.getStatus() == NotificationStatus.DELIVERY_DISABLED
                    )
                    .anyMatch(j ->
                        j.getChannel() == NotificationChannel.EMAIL
                            && j.getStatus() == NotificationStatus.DELIVERY_DISABLED
                    );
            });
    }
}

