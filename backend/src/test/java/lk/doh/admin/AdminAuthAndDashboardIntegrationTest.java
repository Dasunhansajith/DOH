package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lk.doh.config.AdminProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AdminUser;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAuthAndDashboardIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminProperties adminProperties;

    @Autowired
    private RegistrationService registrationService;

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
    private TicketVerificationRateLimitFilter rateLimitFilter;

    private int originalLoginRateLimit;

    @BeforeEach
    void setup() {
        originalLoginRateLimit = adminProperties.getLoginRateLimitMaxRequests();
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() {
        adminProperties.setLoginRateLimitMaxRequests(originalLoginRateLimit);
        adminProperties.getBootstrap().setEmail("");
        adminProperties.getBootstrap().setPassword("");
        rateLimitFilter.resetBuckets();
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

    private AdminUser createAdmin(String email, String rawPassword, String role, boolean active) {
        AdminUser admin = new AdminUser();
        admin.setEmail(email);
        admin.setFullName("FCSC Lead Organizer");
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setRole(role);
        admin.setActive(active);
        return adminUserRepository.saveAndFlush(admin);
    }

    private EventConfig createEvent() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.saveAndFlush(event);
    }

    @Test
    void rejectsUnauthenticatedAdminApiRequestsAndEnforcesCsrfOnLogin() throws Exception {
        mockMvc.perform(get("/api/admin/auth/me")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/dashboard/overview")).andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/dashboard/recent-registrations"))
            .andExpect(status().isForbidden());

        // Missing CSRF token on stateful admin login endpoint must fail
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("admin@sliit.lk", "StrongPass!2027")
                        )
                    )
            )
            .andExpect(status().isForbidden());
    }

    private record CsrfContext(String token, Cookie cookie) {}

    private CsrfContext fetchCsrf() throws Exception {
        MvcResult csrfResult =
            mockMvc.perform(get("/api/admin/auth/csrf")).andExpect(status().isOk()).andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfResult.getResponse().getContentAsString());
        return new CsrfContext(
            csrfJson.get("token").asText(),
            csrfResult.getResponse().getCookie("XSRF-TOKEN")
        );
    }

    @Test
    void rejectsInvalidCredentialsInactiveOrNonAdminRoleAndRateLimitsLogins() throws Exception {
        createAdmin("lead@sliit.lk", "CorrectPass!2027", "ROLE_ADMIN", true);
        createAdmin("inactive@sliit.lk", "CorrectPass!2027", "ROLE_ADMIN", false);
        createAdmin("viewer@sliit.lk", "CorrectPass!2027", "ROLE_VIEWER", true);
        CsrfContext csrfCtx = fetchCsrf();

        // Wrong password
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(csrfCtx.cookie())
                    .header("X-XSRF-TOKEN", csrfCtx.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("lead@sliit.lk", "WrongPass!2027")
                        )
                    )
            )
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // Disabled account
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(csrfCtx.cookie())
                    .header("X-XSRF-TOKEN", csrfCtx.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("inactive@sliit.lk", "CorrectPass!2027")
                        )
                    )
            )
            .andExpect(status().isUnauthorized());

        // Role lacking ROLE_ADMIN cannot access admin dashboard even if authenticated
        MvcResult viewerLogin =
            mockMvc
                .perform(
                    post("/api/admin/auth/login")
                        .cookie(csrfCtx.cookie())
                        .header("X-XSRF-TOKEN", csrfCtx.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new AdminLoginRequest("viewer@sliit.lk", "CorrectPass!2027")
                            )
                        )
                )
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession viewerSession = (MockHttpSession) viewerLogin.getRequest().getSession(false);
        assertThat(viewerSession).isNotNull();

        mockMvc
            .perform(get("/api/admin/dashboard/overview").session(viewerSession))
            .andExpect(status().isForbidden());

        // Login rate limiting -> 429 Too Many Requests
        adminProperties.setLoginRateLimitMaxRequests(1);
        rateLimitFilter.resetBuckets();
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(csrfCtx.cookie())
                    .header("X-XSRF-TOKEN", csrfCtx.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("lead@sliit.lk", "WrongPass!2027")
                        )
                    )
            )
            .andExpect(status().isUnauthorized());
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(csrfCtx.cookie())
                    .header("X-XSRF-TOKEN", csrfCtx.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("lead@sliit.lk", "WrongPass!2027")
                        )
                    )
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void authenticatesAdminReturnsRealDashboardMetricsOmitsDonorPiiAndInvalidatesSessionOnLogout()
        throws Exception {
        createAdmin("lead@sliit.lk", "OrganizerPass!2027", "ROLE_ADMIN", true);
        EventConfig event = createEvent();

        // Donor 1: PENDING_SLOT (before slot exists)
        registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Amaya Perera",
                "amaya@example.com",
                "0771230001",
                LocalDate.of(2002, 5, 14),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        // Donor 2: CONFIRMED + CHECKED_IN
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("09:00 AM - 10:00 AM");
        slot.setStartTime(Instant.parse("2027-08-12T03:30:00Z"));
        slot.setEndTime(Instant.parse("2027-08-12T04:30:00Z"));
        slot.setMaxCapacity(5);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        timeSlotRepository.saveAndFlush(slot);

        DonorRegistrationResponse donor2 = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Kasun Silva",
                "kasun@sliit.lk",
                "0771230002",
                LocalDate.of(2003, 2, 10),
                lk.doh.entity.BloodGroup.O_POS,
                true,
                "IT23112233",
                lk.doh.entity.Faculty.FACULTY_OF_COMPUTING,
                lk.doh.entity.AcademicYear.YEAR_2,
                lk.doh.entity.Semester.SEMESTER_1,
                true
            )
        );
        QrTicket donor2Ticket = qrTicketRepository.findById(donor2.ticketId()).orElseThrow();
        donor2Ticket.setStatus(TicketStatus.CHECKED_IN);
        donor2Ticket.setCheckedInAt(Instant.now());
        qrTicketRepository.saveAndFlush(donor2Ticket);

        // Fetch CSRF token as SPA does
        MvcResult csrfResult =
            mockMvc.perform(get("/api/admin/auth/csrf")).andExpect(status().isOk()).andReturn();
        JsonNode csrfJson = objectMapper.readTree(csrfResult.getResponse().getContentAsString());
        String csrfToken = csrfJson.get("token").asText();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        // Login with valid credentials
        MvcResult loginResult =
            mockMvc
                .perform(
                    post("/api/admin/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new AdminLoginRequest("LEAD@sliit.lk", "OrganizerPass!2027")
                            )
                        )
                )
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.email").value("lead@sliit.lk"))
                .andExpect(jsonPath("$.fullName").value("FCSC Lead Organizer"))
                .andExpect(jsonPath("$.role").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        String loginJson = loginResult.getResponse().getContentAsString();
        assertThat(loginJson).doesNotContain("OrganizerPass!2027");
        MockHttpSession adminSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(adminSession).isNotNull();

        // Session check /me
        mockMvc
            .perform(get("/api/admin/auth/me").session(adminSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("lead@sliit.lk"));

        // Dashboard overview reflects real DB state
        mockMvc
            .perform(get("/api/admin/dashboard/overview").session(adminSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventName").value("Drops of Hope 2027"))
            .andExpect(jsonPath("$.eventDate").isEmpty())
            .andExpect(jsonPath("$.venue").isEmpty())
            .andExpect(jsonPath("$.totalRegisteredDonors").value(2))
            .andExpect(jsonPath("$.checkedInDonors").value(1))
            .andExpect(jsonPath("$.awaitingCheckInDonors").value(1))
            .andExpect(jsonPath("$.pendingSlotDonors").value(1))
            .andExpect(jsonPath("$.confirmedDonors").value(1))
            .andExpect(jsonPath("$.checkInDataAvailable").value(true));

        // Recent donor registrations returns safe summary fields & omits sensitive donor PII
        String recentJson =
            mockMvc
                .perform(
                    get("/api/admin/dashboard/recent-registrations")
                        .param("page", "0")
                        .param("size", "10")
                        .session(adminSession)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].donorName").value("Kasun Silva"))
                .andExpect(jsonPath("$.items[0].checkInStatus").value("CHECKED_IN"))
                .andExpect(jsonPath("$.items[0].slotAssignmentStatus").value("ASSIGNED"))
                .andExpect(jsonPath("$.items[1].donorName").value("Amaya Perera"))
                .andExpect(jsonPath("$.items[1].slotAssignmentStatus").value("PENDING"))
                .andExpect(jsonPath("$.items[1].checkInStatus").value("NOT_CHECKED_IN"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(recentJson).doesNotContain("kasun@sliit.lk");
        assertThat(recentJson).doesNotContain("IT23112233");
        assertThat(recentJson).doesNotContain("0771230002");

        // Logout invalidates session & expires DOH_ADMIN_SESSION cookie
        mockMvc
            .perform(
                post("/api/admin/auth/logout")
                    .session(adminSession)
                    .cookie(xsrfCookie)
                    .header("X-XSRF-TOKEN", csrfToken)
            )
            .andExpect(status().isOk())
            .andExpect(cookie().maxAge("DOH_ADMIN_SESSION", 0))
            .andExpect(jsonPath("$.loggedOut").value(true));

        assertThat(adminSession.isInvalid()).isTrue();
    }

    @Test
    void bootstrapsFirstAdminIdempotentlyAndRejectsWeakBootstrapPasswords() {
        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
            adminUserRepository,
            adminProperties,
            passwordEncoder
        );

        adminProperties.getBootstrap().setEmail("first.admin@sliit.lk");
        adminProperties.getBootstrap().setPassword("short");
        assertThatThrownBy(() -> initializer.run(new DefaultApplicationArguments()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("at least 12");

        adminProperties.getBootstrap().setPassword("VeryStrongAdmin!2027");
        adminProperties.getBootstrap().setFullName("FCSC Primary Admin");
        initializer.run(new DefaultApplicationArguments());

        AdminUser created = adminUserRepository
            .findByEmailIgnoreCase("first.admin@sliit.lk")
            .orElseThrow();
        assertThat(created.getRole()).isEqualTo("ROLE_ADMIN");
        assertThat(created.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("VeryStrongAdmin!2027", created.getPasswordHash()))
            .isTrue();

        // Subsequent bootstrap runs do nothing once an admin exists
        adminProperties.getBootstrap().setEmail("second.admin@sliit.lk");
        initializer.run(new DefaultApplicationArguments());
        assertThat(adminUserRepository.count()).isEqualTo(1);
    }
}
