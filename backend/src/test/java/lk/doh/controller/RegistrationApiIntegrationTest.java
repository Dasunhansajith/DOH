package lk.doh.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import javax.imageio.ImageIO;
import lk.doh.config.RegistrationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.ticket.QrTicketTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegistrationApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    private QrTicketTokenService qrTicketTokenService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RegistrationProperties registrationProperties;

    @BeforeEach
    @org.junit.jupiter.api.AfterEach
    void cleanDatabaseAndResetDefaults() {
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        registrationProperties.setMinimumAgeYears(null);
        registrationProperties.setAllowWaitlistWhenFull(false);
    }

    private EventConfig createEvent(boolean open, boolean autoAllocate) {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(open);
        event.setAutoSlotAllocationEnabled(autoAllocate);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.save(event);
    }

    private TimeSlot createSlot(EventConfig event, String label, int hourOffset, int capacity) {
        Instant base = Instant.parse("2027-07-15T03:30:00Z");
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel(label);
        slot.setStartTime(base.plus(hourOffset, ChronoUnit.HOURS));
        slot.setEndTime(base.plus(hourOffset + 1L, ChronoUnit.HOURS));
        slot.setMaxCapacity(capacity);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        return timeSlotRepository.save(slot);
    }

    @Test
    void validStudentRegistrationNormalizesDataAndAssignsEarliestSlot() throws Exception {
        EventConfig event = createEvent(true, true);
        // Save later slot first to prove deterministic earliest-time ordering
        TimeSlot laterSlot = createSlot(event, "10:00 Window", 1, 2);
        TimeSlot earliestSlot = createSlot(event, "09:00 Window", 0, 1);

        String payload =
            """
            {
              "fullName": "  Kasun   Perera ",
              "email": "Kasun.Perera@SLIIT.lk ",
              "phone": "077 123 4567",
              "dateOfBirth": "2003-05-14",
              "bloodGroup": "O_POS",
              "isSliitStudent": true,
              "itNumber": "it23123456",
              "faculty": "FACULTY_OF_COMPUTING",
              "academicYear": "YEAR_2",
              "semester": "SEMESTER_1",
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationId").isNotEmpty())
            .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
            .andExpect(jsonPath("$.assignedTimeSlot.slotId").value(earliestSlot.getId().toString()))
            .andExpect(jsonPath("$.assignedTimeSlot.slotLabel").value("09:00 Window"))
            .andExpect(jsonPath("$.confirmationMessage").isNotEmpty())
            // Privacy check: PII must not echo unnecessarily in registration response
            .andExpect(jsonPath("$.email").doesNotExist())
            .andExpect(jsonPath("$.phone").doesNotExist())
            .andExpect(jsonPath("$.fullName").doesNotExist());

        DonorRegistration saved = donorRegistrationRepository
            .findByEventIdAndEmailIgnoreCase(event.getId(), "kasun.perera@sliit.lk")
            .orElseThrow();
        assertThat(saved.getFullName()).isEqualTo("Kasun Perera");
        assertThat(saved.getEmail()).isEqualTo("kasun.perera@sliit.lk");
        assertThat(saved.getPhone()).isEqualTo("+94771234567");
        assertThat(saved.getItNumber()).isEqualTo("IT23123456");

        assertThat(timeSlotRepository.findById(earliestSlot.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(1);
        assertThat(timeSlotRepository.findById(laterSlot.getId()).orElseThrow().getAllocatedCount())
            .isZero();

        // Second donor overflows automatically to the next earliest available slot
        String secondPayload =
            """
            {
              "fullName": "Nimali Silva",
              "email": "nimali@example.com",
              "phone": "+94 71 987 6543",
              "dateOfBirth": "2000-08-20",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(secondPayload)
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.assignedTimeSlot.slotId").value(laterSlot.getId().toString()));
    }

    @Test
    void rejectsInvalidEmailPhoneAndMissingRequiredFields() throws Exception {
        String invalidPayload =
            """
            {
              "fullName": "",
              "email": "not-an-email",
              "phone": "12345",
              "dateOfBirth": null,
              "isSliitStudent": true,
              "consentAccepted": false
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(invalidPayload)
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.fieldErrors.fullName").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.email").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.dateOfBirth").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.consentAccepted").isNotEmpty());
    }

    @Test
    void rejectsInvalidSriLankanPhoneAndMissingStudentFields() throws Exception {
        String payload =
            """
            {
              "fullName": "Amal Fernando",
              "email": "amal@sliit.lk",
              "phone": "000111222",
              "dateOfBirth": "2002-02-10",
              "isSliitStudent": true,
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.fieldErrors.phone").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.itNumber").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.faculty").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.academicYear").isNotEmpty())
            .andExpect(jsonPath("$.fieldErrors.semester").isNotEmpty());
    }

    @Test
    void preventsCaseInsensitiveDuplicateEmailAndPreservesSlotCapacity() throws Exception {
        EventConfig event = createEvent(true, true);
        TimeSlot slot = createSlot(event, "09:00 Window", 0, 5);

        String first =
            """
            {
              "fullName": "Sahan Jayawardena",
              "email": "Sahan@SLIIT.lk",
              "phone": "0775551111",
              "dateOfBirth": "2003-01-15",
              "isSliitStudent": true,
              "itNumber": "IT23000111",
              "faculty": "CAHM",
              "academicYear": "YEAR_1",
              "semester": "SEMESTER_2",
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(first)
            )
            .andExpect(status().isCreated());

        String duplicateUpper = first.replace("Sahan@SLIIT.lk", "sahan@sliit.lk");
        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(duplicateUpper)
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_REGISTRATION"));

        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(1);
    }

    @Test
    void returnsNotFoundWhenEventIsNotConfigured() throws Exception {
        String payload =
            """
            {
              "fullName": "Kavindu Senanayake",
              "email": "kavindu@example.com",
              "phone": "0773334444",
              "dateOfBirth": "2001-11-01",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("EVENT_NOT_CONFIGURED"));
    }

    @Test
    void returnsUnprocessableEntityWhenRegistrationIsClosed() throws Exception {
        createEvent(false, true);

        String payload =
            """
            {
              "fullName": "Kavindu Senanayake",
              "email": "kavindu@example.com",
              "phone": "0773334444",
              "dateOfBirth": "2001-11-01",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("REGISTRATION_CLOSED"));
    }

    @Test
    void enforcesConfigurableMinimumAgeWhenConfigured() throws Exception {
        createEvent(true, true);
        registrationProperties.setMinimumAgeYears(18);

        String tooYoungDob = LocalDate.now().minusYears(16).toString();
        String payload =
            """
            {
              "fullName": "Young Visitor",
              "email": "visitor@example.com",
              "phone": "0773334444",
              "dateOfBirth": "%s",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """.formatted(tooYoungDob);

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.code").value("ELIGIBILITY_RESTRICTION"));
    }

    @Test
    void savesRegistrationWithPendingSlotWhenNoTimeSlotsAreConfigured() throws Exception {
        EventConfig event = createEvent(true, true);

        String payload =
            """
            {
              "fullName": "Dinithi Jayasinghe",
              "email": "dinithi@sliit.lk",
              "phone": "0774445555",
              "dateOfBirth": "2003-09-12",
              "bloodGroup": "A_POS",
              "isSliitStudent": true,
              "itNumber": "IT23889900",
              "faculty": "FACULTY_OF_COMPUTING",
              "academicYear": "YEAR_2",
              "semester": "SEMESTER_1",
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationId").isNotEmpty())
            .andExpect(jsonPath("$.registrationStatus").value("PENDING_SLOT"))
            .andExpect(jsonPath("$.assignedTimeSlot").isEmpty())
            .andExpect(
                jsonPath("$.confirmationMessage")
                    .value(
                        "Registration successful! Your donation time slot will be assigned and shared with you later."
                    )
            );

        DonorRegistration saved = donorRegistrationRepository
            .findByEventIdAndEmailIgnoreCase(event.getId(), "dinithi@sliit.lk")
            .orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(lk.doh.entity.RegistrationStatus.PENDING_SLOT);
        assertThat(saved.getTimeSlot()).isNull();

        // Duplicate email still returns 409 Conflict even while slots are pending
        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_REGISTRATION"));
    }

    @Test
    void returnsConflictWhenAllTimeSlotsAreFullAndSupportsWaitlistWhenEnabled() throws Exception {
        EventConfig event = createEvent(true, true);
        TimeSlot fullSlot = createSlot(event, "09:00 Window", 0, 1);
        fullSlot.setAllocatedCount(1);
        timeSlotRepository.save(fullSlot);

        String payload =
            """
            {
              "fullName": "Ishara Madushan",
              "email": "ishara@example.com",
              "phone": "0768889999",
              "dateOfBirth": "2001-04-12",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """;

        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("NO_AVAILABLE_SLOTS"));

        assertThat(donorRegistrationRepository.count()).isZero();

        // When waitlist policy is enabled explicitly, records WAITLISTED cleanly without overbooking
        registrationProperties.setAllowWaitlistWhenFull(true);
        mockMvc
            .perform(
                post("/api/registrations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.registrationStatus").value("WAITLISTED"))
            .andExpect(jsonPath("$.assignedTimeSlot").isEmpty());
    }

    @Test
    void preservesHealthEndpointAndKeepsDonorListingProtected() throws Exception {
        mockMvc
            .perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/registrations")).andExpect(status().isForbidden());
    }

    @Test
    void issuesScannableHashedQrTicketForConfirmedAndPendingSlotRegistrations() throws Exception {
        EventConfig event = createEvent(true, true);

        // Case 1: PENDING_SLOT (no slots configured)
        String pendingPayload =
            """
            {
              "fullName": "Tharindu Wickramasinghe",
              "email": "tharindu.w@example.com",
              "phone": "0714445555",
              "dateOfBirth": "2002-09-10",
              "bloodGroup": "A_POS",
              "isSliitStudent": false,
              "consentAccepted": true
            }
            """;

        String pendingJson =
            mockMvc
                .perform(
                    post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pendingPayload)
                )
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.registrationStatus").value("PENDING_SLOT"))
                .andExpect(jsonPath("$.ticketId").isNotEmpty())
                .andExpect(jsonPath("$.ticketStatus").value("ISSUED"))
                .andExpect(
                    jsonPath("$.qrCodeDataUrl")
                        .value(org.hamcrest.Matchers.startsWith("data:image/png;base64,"))
                )
                .andReturn()
                .getResponse()
                .getContentAsString();

        verifyDecodedQrMatchesHashedTicket(
            pendingJson,
            "Tharindu Wickramasinghe",
            "tharindu.w@example.com",
            "94714445555"
        );

        // Case 2: CONFIRMED (time slot available)
        createSlot(event, "08:30 Window", 0, 5);
        String confirmedPayload =
            """
            {
              "fullName": "Dilshan Bandara",
              "email": "dilshan@sliit.lk",
              "phone": "0779998888",
              "dateOfBirth": "2003-03-19",
              "bloodGroup": "O_NEG",
              "isSliitStudent": true,
              "itNumber": "IT23112233",
              "faculty": "FACULTY_OF_COMPUTING",
              "academicYear": "YEAR_3",
              "semester": "SEMESTER_2",
              "consentAccepted": true
            }
            """;

        String confirmedJson =
            mockMvc
                .perform(
                    post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmedPayload)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.assignedTimeSlot").isNotEmpty())
                .andExpect(jsonPath("$.ticketId").isNotEmpty())
                .andExpect(jsonPath("$.ticketStatus").value("ISSUED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        verifyDecodedQrMatchesHashedTicket(
            confirmedJson,
            "Dilshan Bandara",
            "dilshan@sliit.lk",
            "IT23112233"
        );
    }

    private void verifyDecodedQrMatchesHashedTicket(
        String responseJson,
        String... forbiddenPiiFragments
    ) throws Exception {
        JsonNode root = objectMapper.readTree(responseJson);
        String registrationId = root.get("registrationId").asText();
        String ticketId = root.get("ticketId").asText();
        String qrDataUrl = root.get("qrCodeDataUrl").asText();

        String base64Png = qrDataUrl.substring("data:image/png;base64,".length());
        byte[] pngBytes = Base64.getDecoder().decode(base64Png);
        var bufferedImage = ImageIO.read(new ByteArrayInputStream(pngBytes));
        assertThat(bufferedImage).isNotNull();

        String decodedPayload = new MultiFormatReader()
            .decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(bufferedImage))))
            .getText();

        assertThat(decodedPayload).startsWith("http://localhost:5173/ticket/verify?token=");
        String rawToken = decodedPayload.substring("http://localhost:5173/ticket/verify?token=".length());
        assertThat(rawToken).matches("^[A-Za-z0-9_-]{43,}$");

        for (String pii : forbiddenPiiFragments) {
            assertThat(decodedPayload).doesNotContainIgnoringCase(pii);
        }

        QrTicket persistedTicket = qrTicketRepository
            .findByDonorRegistrationId(java.util.UUID.fromString(registrationId))
            .orElseThrow();
        assertThat(persistedTicket.getId().toString()).isEqualTo(ticketId);
        assertThat(persistedTicket.getStatus()).isEqualTo(TicketStatus.ISSUED);
        assertThat(persistedTicket.getIssuedAt()).isNotNull();
        assertThat(persistedTicket.getTokenHash()).hasSize(64);
        assertThat(persistedTicket.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(persistedTicket.getTokenHash()).isEqualTo(qrTicketTokenService.hashToken(rawToken));
    }
}
