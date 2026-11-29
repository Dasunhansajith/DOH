package lk.doh.ticket;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import javax.imageio.ImageIO;
import lk.doh.config.TicketProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketVerificationApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private QrTicketTokenService tokenService;

    @Autowired
    private TicketProperties ticketProperties;

    @Autowired
    private TicketVerificationRateLimitFilter rateLimitFilter;

    private int originalMaxRequests;

    @BeforeEach
    void setup() {
        originalMaxRequests = ticketProperties.getVerifyRateLimitMaxRequests();
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() {
        ticketProperties.setVerifyRateLimitMaxRequests(originalMaxRequests);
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
    }

    private EventConfig createEvent(LocalDate eventDate, String venue) {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setEventDate(eventDate);
        event.setVenue(venue);
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event.setDefaultSlotCapacity(10);
        return eventConfigRepository.save(event);
    }

    private String decodeRawTokenFromResponse(DonorRegistrationResponse registrationResponse)
        throws Exception {
        String dataUrl = registrationResponse.qrCodeDataUrl();
        byte[] pngBytes = Base64
            .getDecoder()
            .decode(dataUrl.substring("data:image/png;base64,".length()));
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
    void verifiesConfirmedTicketReadOnlyWithoutReturningDonorPii() throws Exception {
        EventConfig event = createEvent(LocalDate.of(2027, 8, 12), "SLIIT Main Auditorium");
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("09:00 AM - 10:00 AM");
        slot.setStartTime(Instant.parse("2027-08-12T03:30:00Z"));
        slot.setEndTime(Instant.parse("2027-08-12T04:30:00Z"));
        slot.setMaxCapacity(10);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        slot = timeSlotRepository.save(slot);

        DonorRegistrationResponse created = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Ruwanika Senanayake",
                "ruwanika@sliit.lk",
                "0774455667",
                LocalDate.of(2002, 11, 20),
                BloodGroup.AB_POS,
                true,
                "IT23998877",
                lk.doh.entity.Faculty.FACULTY_OF_COMPUTING,
                lk.doh.entity.AcademicYear.YEAR_3,
                lk.doh.entity.Semester.SEMESTER_1,
                true
            )
        );
        String rawToken = decodeRawTokenFromResponse(created);

        String body = objectMapper.writeValueAsString(new TicketVerificationRequest(rawToken));
        String responseJson =
            mockMvc
                .perform(
                    post("/api/tickets/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                )
                .andExpect(status().isOk())
                .andExpect(
                    header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store"))
                )
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.ticketStatus").value("VALID"))
                .andExpect(jsonPath("$.registrationStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.eventName").value("Drops of Hope 2027"))
                .andExpect(jsonPath("$.eventDate").value("2027-08-12"))
                .andExpect(jsonPath("$.venue").value("SLIIT Main Auditorium"))
                .andExpect(jsonPath("$.assignedTimeSlot.slotId").value(slot.getId().toString()))
                .andExpect(jsonPath("$.assignedTimeSlot.slotLabel").value("09:00 AM - 10:00 AM"))
                .andExpect(jsonPath("$.ticketReference").value(org.hamcrest.Matchers.startsWith("DOH-")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode root = objectMapper.readTree(responseJson);
        assertThat(root.has("email")).isFalse();
        assertThat(root.has("phone")).isFalse();
        assertThat(root.has("fullName")).isFalse();
        assertThat(root.has("itNumber")).isFalse();
        assertThat(root.has("bloodGroup")).isFalse();
        assertThat(responseJson).doesNotContain(rawToken);
        assertThat(responseJson).doesNotContain("Ruwanika");
        assertThat(responseJson).doesNotContain("ruwanika@sliit.lk");
        assertThat(responseJson).doesNotContain("IT23998877");
        assertThat(responseJson).doesNotContain("774455667");

        // Strictly read-only: verification never checks in or mutates ticket status
        QrTicket persisted = qrTicketRepository.findById(created.ticketId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(TicketStatus.ISSUED);
        assertThat(persisted.getCheckedInAt()).isNull();
    }

    @Test
    void verifiesPendingSlotTicketWithNullScheduleAndExplicitPendingMessage() throws Exception {
        createEvent(null, null);

        DonorRegistrationResponse created = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Pending Slot Donor",
                "pending.donor@example.com",
                "0712223333",
                LocalDate.of(2001, 5, 1),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        String rawToken = decodeRawTokenFromResponse(created);

        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new TicketVerificationRequest(rawToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"))
            .andExpect(jsonPath("$.registrationStatus").value("PENDING_SLOT"))
            .andExpect(jsonPath("$.eventDate").isEmpty())
            .andExpect(jsonPath("$.venue").isEmpty())
            .andExpect(jsonPath("$.assignedTimeSlot").isEmpty())
            .andExpect(
                jsonPath("$.message")
                    .value("Your registration is recorded. Your donation time slot will be assigned later.")
            );
    }

    @Test
    void returnsCheckedInCancelledAndExpiredStatesBasedOnPersistedStatus() throws Exception {
        createEvent(LocalDate.of(2027, 9, 1), "SLIIT Courtyard");
        DonorRegistrationResponse created = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "State Machine Donor",
                "states@example.com",
                "0775556666",
                LocalDate.of(2000, 1, 15),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        String rawToken = decodeRawTokenFromResponse(created);
        String body = objectMapper.writeValueAsString(new TicketVerificationRequest(rawToken));

        QrTicket ticket = qrTicketRepository.findById(created.ticketId()).orElseThrow();
        ticket.setStatus(TicketStatus.CHECKED_IN);
        ticket.setCheckedInAt(Instant.now());
        qrTicketRepository.saveAndFlush(ticket);

        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("CHECKED_IN"));

        ticket.setStatus(TicketStatus.ISSUED);
        ticket.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));
        qrTicketRepository.saveAndFlush(ticket);

        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("EXPIRED"));

        ticket.setExpiresAt(null);
        ticket.setStatus(TicketStatus.REVOKED);
        qrTicketRepository.saveAndFlush(ticket);
        var registration = donorRegistrationRepository.findById(created.registrationId()).orElseThrow();
        registration.setStatus(RegistrationStatus.CANCELLED);
        donorRegistrationRepository.saveAndFlush(registration);

        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("CANCELLED"))
            .andExpect(jsonPath("$.registrationStatus").value("CANCELLED"));
    }

    @Test
    void returnsGenericErrorResponsesForMissingMalformedAndUnknownTokensAndBlocksUnauthenticatedRoutes()
        throws Exception {
        String missingTokenJson =
            mockMvc
                .perform(
                    post("/api/tickets/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                )
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.code").value("INVALID_TICKET"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String malformedToken = "bad!token";
        String malformedJson =
            mockMvc
                .perform(
                    post("/api/tickets/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TicketVerificationRequest(malformedToken)))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TICKET"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(malformedJson).doesNotContain(malformedToken);

        String unknownValidFormatToken = tokenService.generateRawToken();
        String unknownJson =
            mockMvc
                .perform(
                    post("/api/tickets/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new TicketVerificationRequest(unknownValidFormatToken)
                            )
                        )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVALID_TICKET"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(unknownJson).doesNotContain(unknownValidFormatToken);

        String missingMessage = objectMapper.readTree(missingTokenJson).get("message").asText();
        String malformedMessage = objectMapper.readTree(malformedJson).get("message").asText();
        String unknownMessage = objectMapper.readTree(unknownJson).get("message").asText();
        assertThat(malformedMessage).isEqualTo(missingMessage);
        assertThat(unknownMessage).isEqualTo(missingMessage);

        // No public GET verification or check-in endpoints are permitted
        mockMvc.perform(get("/api/tickets/verify")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tickets/check-in")).andExpect(status().isForbidden());
    }

    @Test
    void enforcesRateLimitWithHttp429OnExcessiveVerificationRequests() throws Exception {
        ticketProperties.setVerifyRateLimitMaxRequests(2);
        String unknownToken = tokenService.generateRawToken();
        String payload = objectMapper.writeValueAsString(new TicketVerificationRequest(unknownToken));

        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isNotFound());
        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isNotFound());

        mockMvc
            .perform(post("/api/tickets/verify").contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }
}

