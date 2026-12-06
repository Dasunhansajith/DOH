package lk.doh.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import lk.doh.entity.AdminUser;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.DonorCheckIn;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.AdminUserRepository;
import lk.doh.repository.DonorCheckInRepository;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminQrScannerAndCheckInIntegrationTest {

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
    private AdminCheckInService adminCheckInService;

    @MockitoSpyBean
    private DonorCheckInRepository donorCheckInRepository;

    @Autowired
    private RegistrationService registrationService;

    @BeforeEach
    void setup() {
        reset(donorCheckInRepository);
        cleanup();
    }

    @AfterEach
    void teardown() {
        SecurityContextHolder.clearContext();
        reset(donorCheckInRepository);
        cleanup();
    }

    private void cleanup() {
        donorCheckInRepository.deleteAll();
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
        admin.setEmail("scanner-staff@sliit.lk");
        admin.setFullName("FCSC Check-in Lead");
        admin.setPasswordHash(passwordEncoder.encode("ScannerPass#2027"));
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
                            new AdminLoginRequest("scanner-staff@sliit.lk", "ScannerPass#2027")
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

    private DonorRegistrationResponse registerDonor(int index) {
        return registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Scanner Donor " + index,
                "scanner.donor" + index + "@example.com",
                String.format("077%07d", index),
                LocalDate.of(2001, 4, 15),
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

    private String decodeQrUrl(DonorRegistrationResponse resp) throws Exception {
        byte[] pngBytes = Base64
            .getDecoder()
            .decode(resp.qrCodeDataUrl().substring("data:image/png;base64,".length()));
        var image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        return new MultiFormatReader()
            .decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))),
                Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE)
            )
            .getText();
    }

    @Test
    void enforcesAuthCsrfValidInvalidUnknownAndReadOnlyScanVerification() throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 5);
        DonorRegistrationResponse donor = registerDonor(1);
        String qrUrl = decodeQrUrl(donor);

        // Unauthorized & CSRF protection
        mockMvc.perform(get("/api/admin/check-ins")).andExpect(status().isForbidden());
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new AdminTicketScanVerifyRequest(qrUrl)))
            )
            .andExpect(status().isForbidden());

        AdminSession admin = signInAsAdmin();
        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(admin.session())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                donor.registrationId(),
                                donor.ticketId(),
                                CheckInMethod.QR_SCAN
                            )
                        )
                    )
            )
            .andExpect(status().isForbidden());

        // Invalid QR format -> 400 BAD_REQUEST
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminTicketScanVerifyRequest("not-a-valid-token")
                        )
                    )
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_QR_CODE"));

        // Unknown ticket reference -> 404 NOT_FOUND
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminTicketScanVerifyRequest("DOH-00000000")
                        )
                    )
            )
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("TICKET_NOT_FOUND"));

        // Valid scanned QR URL verifies read-only and returns donor + slot details
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new AdminTicketScanVerifyRequest(qrUrl)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.donorFullName").value("Scanner Donor 1"))
            .andExpect(jsonPath("$.eligibleForCheckIn").value(true))
            .andExpect(jsonPath("$.alreadyCheckedIn").value(false))
            .andExpect(jsonPath("$.assignedSlotLabel").value("9:00 AM - 9:30 AM"));

        // Scanning alone NEVER auto-checks in donor
        assertThat(donorCheckInRepository.count()).isZero();
        assertThat(donorRegistrationRepository.findById(donor.registrationId()).orElseThrow().getStatus())
            .isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void confirmsCheckInRejectsDuplicatesSupportsManualEntryUpdatesHistoryAndDashboardStats()
        throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 1);
        createSlot(event, "10:00 AM - 10:30 AM", 1, 5);

        DonorRegistrationResponse d1 = registerDonor(10);
        DonorRegistrationResponse d2 = registerDonor(11);
        DonorRegistrationResponse d3 = registerDonor(12); // not checked in

        AdminSession admin = signInAsAdmin();

        // 1. Check in d1 via QR_SCAN
        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                d1.registrationId(),
                                d1.ticketId(),
                                CheckInMethod.QR_SCAN
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.registrationStatus").value("CHECKED_IN"))
            .andExpect(jsonPath("$.ticketStatus").value("CHECKED_IN"))
            .andExpect(jsonPath("$.checkedInByEmail").value("scanner-staff@sliit.lk"));

        // 2. Duplicate check-in attempt returns 409 CONFLICT ALREADY_CHECKED_IN with timestamp
        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                d1.registrationId(),
                                d1.ticketId(),
                                CheckInMethod.QR_SCAN
                            )
                        )
                    )
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ALREADY_CHECKED_IN"))
            .andExpect(jsonPath("$.fieldErrors.checkedInAt").isNotEmpty());

        // 3. Re-verifying checked-in donor warns alreadyCheckedIn=true
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminTicketScanVerifyRequest(decodeQrUrl(d1))
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.alreadyCheckedIn").value(true))
            .andExpect(jsonPath("$.eligibleForCheckIn").value(false))
            .andExpect(jsonPath("$.checkedInAt").isNotEmpty());

        // 4. Manual ticket reference lookup (REG-...) & check-in with MANUAL_ENTRY for d2
        String d2RegRef =
            "REG-" + d2.registrationId().toString().replace("-", "").substring(0, 8).toUpperCase();
        mockMvc
            .perform(
                post("/api/admin/check-ins/verify")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(new AdminTicketScanVerifyRequest(d2RegRef))
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.donorFullName").value("Scanner Donor 11"))
            .andExpect(jsonPath("$.eligibleForCheckIn").value(true));

        mockMvc
            .perform(
                post("/api/admin/check-ins/confirm")
                    .session(admin.session())
                    .cookie(admin.xsrfCookie())
                    .header("X-XSRF-TOKEN", admin.xsrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new AdminCheckInConfirmRequest(
                                d2.registrationId(),
                                d2.ticketId(),
                                CheckInMethod.MANUAL_ENTRY
                            )
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checkInMethod").value("MANUAL_ENTRY"));

        // 5. Check-in History search, filter & total count
        mockMvc
            .perform(get("/api/admin/check-ins").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(2))
            .andExpect(jsonPath("$.totalCheckedInCount").value(2));

        mockMvc
            .perform(
                get("/api/admin/check-ins")
                    .session(admin.session())
                    .param("method", "MANUAL_ENTRY")
                    .param("search", "Donor 11")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].donorName").value("Scanner Donor 11"));

        // 6. Dashboard Overview stats updated accurately (3 registered, 2 checked in, 1 awaiting, slot breakdown, recentCheckIns)
        mockMvc
            .perform(get("/api/admin/dashboard/overview").session(admin.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRegisteredDonors").value(3))
            .andExpect(jsonPath("$.checkedInDonors").value(2))
            .andExpect(jsonPath("$.awaitingCheckInDonors").value(1))
            .andExpect(jsonPath("$.slotCheckInBreakdown[0].checkedInCount").value(1))
            .andExpect(jsonPath("$.slotCheckInBreakdown[1].checkedInCount").value(1))
            .andExpect(jsonPath("$.recentCheckIns.length()").value(2));

        assertThat(d3.registrationStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void preventsConcurrentDuplicateCheckInsAndRollsBackCleanlyOnAuditFailure() throws Exception {
        EventConfig event = createConfirmedEvent();
        createSlot(event, "9:00 AM - 9:30 AM", 0, 10);
        DonorRegistrationResponse concurrentDonor = registerDonor(20);
        DonorRegistrationResponse rollbackDonor = registerDonor(21);
        AdminSession admin = signInAsAdmin();

        // Concurrent check-in race: 8 parallel requests -> strictly 1 succeeds, 7 return 409 CONFLICT
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch gate = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(
                pool.submit(() -> {
                    gate.await(5, TimeUnit.SECONDS);
                    MvcResult res = mockMvc
                        .perform(
                            post("/api/admin/check-ins/confirm")
                                .session(admin.session())
                                .cookie(admin.xsrfCookie())
                                .header("X-XSRF-TOKEN", admin.xsrfToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                    objectMapper.writeValueAsString(
                                        new AdminCheckInConfirmRequest(
                                            concurrentDonor.registrationId(),
                                            concurrentDonor.ticketId(),
                                            CheckInMethod.QR_SCAN
                                        )
                                    )
                                )
                        )
                        .andReturn();
                    int code = res.getResponse().getStatus();
                    if (code == 200) succeeded.incrementAndGet();
                    else if (code == 409) conflicts.incrementAndGet();
                    return null;
                })
            );
        }

        gate.countDown();
        for (Future<?> f : futures) {
            f.get(20, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(succeeded.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(threads - 1);
        assertThat(donorCheckInRepository.findByDonorRegistrationId(concurrentDonor.registrationId()))
            .isPresent();

        // Rollback verification: simulate audit table persistence failure -> ticket & registration stay unmutated!
        SecurityContextHolder
            .getContext()
            .setAuthentication(
                new UsernamePasswordAuthenticationToken(
                    "scanner-staff@sliit.lk",
                    "n/a",
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
            );
        doThrow(new DataIntegrityViolationException("Simulated check-in audit write failure"))
            .when(donorCheckInRepository)
            .saveAndFlush(any(DonorCheckIn.class));

        assertThatThrownBy(() ->
            adminCheckInService.confirmCheckIn(
                new AdminCheckInConfirmRequest(
                    rollbackDonor.registrationId(),
                    rollbackDonor.ticketId(),
                    CheckInMethod.QR_SCAN
                )
            )
        ).isInstanceOf(DataIntegrityViolationException.class);

        DonorRegistration persistedReg =
            donorRegistrationRepository.findById(rollbackDonor.registrationId()).orElseThrow();
        QrTicket persistedTicket =
            qrTicketRepository.findByDonorRegistrationId(rollbackDonor.registrationId()).orElseThrow();
        assertThat(persistedReg.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(persistedTicket.getStatus()).isEqualTo(TicketStatus.ISSUED);
        assertThat(persistedTicket.getCheckedInAt()).isNull();
    }
}
