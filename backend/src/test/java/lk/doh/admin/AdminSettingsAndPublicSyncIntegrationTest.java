package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.AdminUser;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.Faculty;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.Semester;
import lk.doh.entity.TimeSlot;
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
import lk.doh.service.RegistrationService;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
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
class AdminSettingsAndPublicSyncIntegrationTest {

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
    private DonorSlotReassignmentAuditRepository slotAuditRepository;

    @Autowired
    private AdminActivityAuditRepository activityAuditRepository;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private TicketVerificationRateLimitFilter rateLimitFilter;

    @BeforeEach
    void setup() {
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() {
        SecurityContextHolder.clearContext();
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    private void cleanup() {
        activityAuditRepository.deleteAll();
        deletionAuditRepository.deleteAll();
        slotAuditRepository.deleteAll();
        donorCheckInRepository.deleteAll();
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        adminUserRepository.deleteAll();
    }

    private record AuthSession(MockHttpSession session, Cookie xsrfCookie, String xsrfToken) {}

    private AdminUser createAccount(String email, String fullName, String role, String rawPassword) {
        AdminUser admin = new AdminUser();
        admin.setEmail(email);
        admin.setFullName(fullName);
        admin.setRole(role);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setActive(true);
        return adminUserRepository.saveAndFlush(admin);
    }

    private AuthSession login(String email, String rawPassword) throws Exception {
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
                        objectMapper.writeValueAsString(new AdminLoginRequest(email, rawPassword))
                    )
            )
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        Cookie updatedXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeCookie = updatedXsrf != null ? updatedXsrf : xsrfCookie;
        String activeToken = activeCookie != null ? activeCookie.getValue() : csrfToken;
        return new AuthSession(session, activeCookie, activeToken);
    }

    private EventConfig createBaseEvent(boolean open, boolean confirmed) {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        if (confirmed) {
            event.setEventDate(LocalDate.of(2027, 8, 25));
            event.setStartTime(LocalTime.of(9, 0));
            event.setEndTime(LocalTime.of(12, 0));
            event.setVenue("SLIIT Auditorium");
            event.setVenueAddress("Malabe");
            event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        } else {
            event.setScheduleStatus(EventScheduleStatus.DRAFT);
        }
        event.setTimeZone("Asia/Colombo");
        event.setRegistrationOpen(open);
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.saveAndFlush(event);
    }

    private TimeSlot createSlot(
        EventConfig event,
        String label,
        LocalDate date,
        int startHour,
        int capacity
    ) {
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel(label);
        slot.setStartTime(
            java.time.ZonedDateTime.of(
                    date,
                    LocalTime.of(startHour, 0),
                    java.time.ZoneId.of("Asia/Colombo")
                )
                .toInstant()
        );
        slot.setEndTime(
            java.time.ZonedDateTime.of(
                    date,
                    LocalTime.of(startHour, 30),
                    java.time.ZoneId.of("Asia/Colombo")
                )
                .toInstant()
        );
        slot.setMaxCapacity(capacity);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        return timeSlotRepository.saveAndFlush(slot);
    }

    private DonorRegistrationRequest donorPayload(String name, String email) {
        return new DonorRegistrationRequest(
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
        );
    }

    private String decodeQrToken(String dataUrl) throws Exception {
        String base64 = dataUrl.substring(dataUrl.indexOf(",") + 1);
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
        String url = new MultiFormatReader()
            .decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))),
                Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE)
            )
            .getText();
        return url.substring(url.indexOf("token=") + 6);
    }

    @Test
    void eventSettingsShareSingleRecordSyncPublicWebsiteAndPreserveAssignmentsAndQrTickets()
        throws Exception {
        EventConfig event = createBaseEvent(true, true);
        TimeSlot slot1 = createSlot(event, "9:00 AM - 9:30 AM", LocalDate.of(2027, 8, 25), 9, 5);
        TimeSlot slot2 = createSlot(event, "10:00 AM - 10:30 AM", LocalDate.of(2027, 8, 25), 10, 5);

        DonorRegistrationResponse reg = registrationService.registerDonor(
            donorPayload("Sanuli Perera", "sanuli@sliit.lk")
        );
        String rawQrToken = decodeQrToken(reg.qrCodeDataUrl());

        createAccount("lead@sliit.lk", "Lead Organizer", "LEAD_ADMIN", "LeadSecret#2027");
        AuthSession admin = login("lead@sliit.lk", "LeadSecret#2027");

        // Load Settings overview & confirm zero secrets leaked
        MvcResult overviewRes = mockMvc
            .perform(get("/api/admin/settings/overview").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventSettings.eventName").value("Drops of Hope 2027"))
            .andExpect(jsonPath("$.eventSettings.assignedDonorsCount").value(1))
            .andExpect(jsonPath("$.eventSettings.operatingHoursLocked").value(true))
            .andExpect(jsonPath("$.notifications.emailConfigured").isBoolean())
            .andExpect(jsonPath("$.notifications.emailPreviewBody").isNotEmpty())
            .andExpect(jsonPath("$.notifications.smsPreviewBody").isNotEmpty())
            .andReturn();
        assertThat(overviewRes.getResponse().getContentAsString())
            .doesNotContain("LeadSecret#2027")
            .doesNotContain("passwordHash");

        // Update Event Date, Venue, Venue Address, and Public Contact Info (hours unchanged)
        mockMvc
            .perform(
                put("/api/admin/settings/event")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateEventSettingsRequest(
                                "Drops of Hope 2027 Official",
                                LocalDate.of(2027, 9, 10),
                                LocalTime.of(9, 0),
                                LocalTime.of(12, 0),
                                "SLIIT Engineering Auditorium",
                                "New Kandy Road, Malabe",
                                "Asia/Colombo",
                                "fcsc-hope@sliit.lk",
                                "+94 11 754 4801",
                                "Bring student ID on donation day."
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventSettings.eventDate").value("2027-09-10"))
            .andExpect(jsonPath("$.eventSettings.venue").value("SLIIT Engineering Auditorium"));

        // Ensure single EventConfig record reused (not duplicated) & Time Slots overview stays synchronized
        assertThat(eventConfigRepository.count()).isEqualTo(1);
        mockMvc
            .perform(get("/api/admin/slots/overview").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventDate").value("2027-09-10"))
            .andExpect(jsonPath("$.venue").value("SLIIT Engineering Auditorium"))
            .andExpect(jsonPath("$.assignedDonors").value(1));

        // Public website live endpoint shows updated values, Colombo countdown target, and NO donor PII
        MvcResult publicRes = mockMvc
            .perform(get("/api/public/event"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventName").value("Drops of Hope 2027 Official"))
            .andExpect(jsonPath("$.eventDate").value("2027-09-10"))
            .andExpect(jsonPath("$.venue").value("SLIIT Engineering Auditorium"))
            .andExpect(jsonPath("$.venueAddress").value("New Kandy Road, Malabe"))
            .andExpect(jsonPath("$.publicContactEmail").value("fcsc-hope@sliit.lk"))
            .andExpect(jsonPath("$.publicContactPhone").value("+94 11 754 4801"))
            .andExpect(jsonPath("$.countdownTargetIso").value("2027-09-10T09:00+05:30"))
            .andReturn();
        assertThat(publicRes.getResponse().getContentAsString())
            .doesNotContain("sanuli@sliit.lk")
            .doesNotContain("Sanuli Perera");

        // Manual slot reassignment preserves QR token while updating slot & verification output
        mockMvc
            .perform(
                patch("/api/admin/donors/{id}/time-slot", reg.registrationId())
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new ReassignDonorSlotRequest(slot2.getId(), "Schedule request")
                        )
                    )
            )
            .andExpect(status().isOk());

        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("token", rawQrToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"))
            .andExpect(jsonPath("$.eventName").value("Drops of Hope 2027 Official"))
            .andExpect(jsonPath("$.eventDate").value("2027-09-10"))
            .andExpect(jsonPath("$.venue").value("SLIIT Engineering Auditorium"))
            .andExpect(jsonPath("$.venueAddress").value("New Kandy Road, Malabe"))
            .andExpect(jsonPath("$.assignedTimeSlot.slotId").value(slot2.getId().toString()));
    }

    @Test
    void registrationToggleAndDeadlineEnforcedAcrossPublicApiAndSubmissionEndpoint()
        throws Exception {
        EventConfig event = createBaseEvent(true, true);
        createSlot(event, "9:00 AM - 9:30 AM", LocalDate.of(2027, 8, 25), 9, 5);
        createAccount("lead@sliit.lk", "Lead Organizer", "ROLE_ADMIN", "LeadSecret#2027");
        AuthSession admin = login("lead@sliit.lk", "LeadSecret#2027");

        // Close registration via Settings
        mockMvc
            .perform(
                put("/api/admin/settings/registration")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateRegistrationSettingsRequest(
                                false,
                                null,
                                "Intake paused during auditorium maintenance."
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationSettings.currentlyOpenEffective").value(false));

        mockMvc
            .perform(get("/api/public/event"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationCurrentlyOpen").value(false))
            .andExpect(
                jsonPath("$.registrationAnnouncement")
                    .value("Intake paused during auditorium maintenance.")
            );

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            donorPayload("Closed Test", "closed@sliit.lk")
                        )
                    )
            )
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("REGISTRATION_CLOSED"));

        // Re-open toggle BUT set deadline in the past -> still blocked
        mockMvc
            .perform(
                put("/api/admin/settings/registration")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateRegistrationSettingsRequest(
                                true,
                                Instant.now().minus(1, ChronoUnit.HOURS),
                                null
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationSettings.currentlyOpenEffective").value(false));

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            donorPayload("Deadline Test", "deadline@sliit.lk")
                        )
                    )
            )
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("REGISTRATION_CLOSED"));

        // Future deadline -> opens registration and assigns FCFS slot automatically
        mockMvc
            .perform(
                put("/api/admin/settings/registration")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateRegistrationSettingsRequest(
                                true,
                                Instant.now().plus(2, ChronoUnit.DAYS),
                                "Slots are limited — register early!"
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationSettings.currentlyOpenEffective").value(true));

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            donorPayload("Open Donor", "open-donor@sliit.lk")
                        )
                    )
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.assignedTimeSlot.slotLabel").value("9:00 AM - 9:30 AM"));
    }

    @Test
    void enforcesLeadAdminVsCheckInStaffPermissionsAndAllowsSecurePasswordChange()
        throws Exception {
        EventConfig event = createBaseEvent(true, true);
        createSlot(event, "9:00 AM - 9:30 AM", LocalDate.of(2027, 8, 25), 9, 5);
        DonorRegistrationResponse reg = registrationService.registerDonor(
            donorPayload("Scanner Check Donor", "scancheck@sliit.lk")
        );

        AdminUser lead = createAccount(
            "chief@sliit.lk",
            "Chief Lead",
            "LEAD_ADMIN",
            "InitialLead#2027"
        );
        AuthSession leadSession = login("chief@sliit.lk", "InitialLead#2027");

        // Lead Admin provisions CHECK_IN_STAFF account
        MvcResult staffRes = mockMvc
            .perform(
                post("/api/admin/settings/staff")
                    .session(leadSession.session())
                    .cookie(leadSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", leadSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new CreateStaffAccountRequest(
                                "scanner-desk@sliit.lk",
                                "Desk Staff",
                                "CHECK_IN_STAFF",
                                "DeskStaffPass#2027",
                                true
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessLevel").value("CHECK_IN_STAFF"))
            .andReturn();
        UUID staffId = UUID.fromString(
            objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asText()
        );

        // Guardrails: cannot deactivate self / last active LEAD_ADMIN
        mockMvc
            .perform(
                patch("/api/admin/settings/staff/{id}", lead.getId())
                    .session(leadSession.session())
                    .cookie(leadSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", leadSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateStaffAccountRequest(null, null, false)
                        )
                    )
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("SELF_MODIFICATION_BLOCKED"));

        // Change Lead Admin's own password safely
        mockMvc
            .perform(
                post("/api/admin/settings/security/change-password")
                    .session(leadSession.session())
                    .cookie(leadSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", leadSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminChangePasswordRequest(
                                "WrongCurrent#2027",
                                "RotatedLead#2027",
                                "RotatedLead#2027"
                            )
                        )
                    )
            )
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));

        mockMvc
            .perform(
                post("/api/admin/settings/security/change-password")
                    .session(leadSession.session())
                    .cookie(leadSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", leadSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminChangePasswordRequest(
                                "InitialLead#2027",
                                "RotatedLead#2027",
                                "RotatedLead#2027"
                            )
                        )
                    )
            )
            .andExpect(status().isOk());

        // Old password fails; new password succeeds
        mockMvc
            .perform(
                post("/api/admin/auth/login")
                    .cookie(leadSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", leadSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminLoginRequest("chief@sliit.lk", "InitialLead#2027")
                        )
                    )
            )
            .andExpect(status().isUnauthorized());
        AuthSession rotatedLead = login("chief@sliit.lk", "RotatedLead#2027");

        // Log in as CHECK_IN_STAFF and verify strict backend permissions
        AuthSession staffSession = login("scanner-desk@sliit.lk", "DeskStaffPass#2027");
        String regRef =
            "REG-"
                + reg.registrationId().toString().replace("-", "").substring(0, 8).toUpperCase();

        // Allowed: QR Scanner verify, Check-in Confirm, and Check-in History
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(staffSession.session())
                    .cookie(staffSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", staffSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("qrValue", regRef)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eligibleForCheckIn").value(true));

        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(staffSession.session())
                    .cookie(staffSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", staffSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                reg.registrationId(),
                                reg.ticketId(),
                                CheckInMethod.MANUAL_ENTRY
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checkedInByEmail").value("scanner-desk@sliit.lk"));

        mockMvc
            .perform(get("/api/admin/check-ins").session(staffSession.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCheckedInCount").value(1));

        // Forbidden: Dashboard, Donors, Delete, Time Slots, Notifications, Settings
        mockMvc
            .perform(get("/api/admin/dashboard/overview").session(staffSession.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/donors").session(staffSession.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/slots/overview").session(staffSession.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/notifications/providers/status").session(staffSession.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(get("/api/admin/settings/overview").session(staffSession.session()))
            .andExpect(status().isForbidden());
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(staffSession.session())
                    .cookie(staffSession.xsrfCookie())
                    .header("X-XSRF-TOKEN", staffSession.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("DeskStaffPass#2027", true)
                        )
                    )
            )
            .andExpect(status().isForbidden());

        // Lead Admin can still delete donor with rotated password, and audit feed records activity
        mockMvc
            .perform(
                delete("/api/admin/donors/{id}", reg.registrationId())
                    .session(rotatedLead.session())
                    .cookie(rotatedLead.xsrfCookie())
                    .header("X-XSRF-TOKEN", rotatedLead.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminDeleteDonorRequest("RotatedLead#2027", true)
                        )
                    )
            )
            .andExpect(status().isOk());

        // Deactivate scanner staff and verify audit trail populated
        mockMvc
            .perform(
                patch("/api/admin/settings/staff/{id}", staffId)
                    .session(rotatedLead.session())
                    .cookie(rotatedLead.xsrfCookie())
                    .header("X-XSRF-TOKEN", rotatedLead.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new UpdateStaffAccountRequest(null, null, false)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));

        MvcResult auditOverview = mockMvc
            .perform(get("/api/admin/settings/overview").session(rotatedLead.session()))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode audits = objectMapper
            .readTree(auditOverview.getResponse().getContentAsString())
            .get("dataAndAudit")
            .get("recentAudits");
        assertThat(audits.size()).isGreaterThanOrEqualTo(3);
    }
}
