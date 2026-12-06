package lk.doh.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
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
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import lk.doh.config.NotificationProperties;
import lk.doh.config.TicketProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import lk.doh.entity.QrTicketRedemptionToken;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import lk.doh.service.RegistrationService;
import lk.doh.ticket.QrCodeRenderer;
import lk.doh.ticket.QrTicketGenerationException;
import lk.doh.ticket.TicketRedemptionRequest;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import lk.doh.ticket.TicketVerificationRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailNotificationSystemTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private CampaignNotificationLifecycleService lifecycleService;

    @Autowired
    private NotificationQueueService notificationQueueService;

    @Autowired
    private NotificationRetryScheduler retryScheduler;

    @Autowired
    private EmailNotificationDispatchService dispatchService;

    @Autowired
    private NotificationTemplateService templateService;

    @Autowired
    private NotificationProperties notificationProperties;

    @Autowired(required = false)
    private JavaMailSender springMailSender;

    @Autowired
    private TicketProperties ticketProperties;

    @Autowired
    private TicketVerificationRateLimitFilter rateLimitFilter;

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
    private TransactionTemplate transactionTemplate;

    @MockitoSpyBean
    private SmtpTransactionalEmailProvider smtpEmailProvider;

    @MockitoSpyBean
    private QrCodeRenderer qrCodeRenderer;

    private final List<TransactionalEmailMessage> sentMessages = new CopyOnWriteArrayList<>();

    private int originalMaxRetries;
    private long originalBaseDelay;
    private boolean originalKeepPending;
    private int originalRedeemRateLimit;
    private int originalMaxRedeemFailures;

    @BeforeEach
    void setup() {
        sentMessages.clear();
        reset(smtpEmailProvider, qrCodeRenderer);
        originalMaxRetries = notificationProperties.getMaxRetries();
        originalBaseDelay = notificationProperties.getRetryBaseDelaySeconds();
        originalKeepPending = notificationProperties.isKeepPendingWhenDisabled();
        originalRedeemRateLimit = ticketProperties.getRedeemRateLimitMaxRequests();
        originalMaxRedeemFailures = notificationProperties.getMaxRedemptionFailedAttempts();
        rateLimitFilter.resetBuckets();
        cleanup();
    }

    @AfterEach
    void teardown() throws Exception {
        // Allow any in-flight after-commit async dispatch from the finishing test to settle briefly
        Thread.sleep(50);
        notificationProperties.setMaxRetries(originalMaxRetries);
        notificationProperties.setRetryBaseDelaySeconds(originalBaseDelay);
        notificationProperties.setKeepPendingWhenDisabled(originalKeepPending);
        ticketProperties.setRedeemRateLimitMaxRequests(originalRedeemRateLimit);
        notificationProperties.setMaxRedemptionFailedAttempts(originalMaxRedeemFailures);
        notificationProperties.getSupport().setEmail("");
        notificationProperties.getSupport().setPhone("");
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
        return eventConfigRepository.saveAndFlush(event);
    }

    private TimeSlot createSlot(EventConfig event, String label, int hourOffset) {
        Instant base = Instant.parse("2027-08-20T03:30:00Z");
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel(label);
        slot.setStartTime(base.plus(hourOffset, ChronoUnit.HOURS));
        slot.setEndTime(base.plus(hourOffset + 1L, ChronoUnit.HOURS));
        slot.setMaxCapacity(10);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        return timeSlotRepository.saveAndFlush(slot);
    }

    private void configureFakeConfiguredProvider() {
        doReturn(true).when(smtpEmailProvider).isConfigured();
        doAnswer(inv -> {
            TransactionalEmailMessage msg = inv.getArgument(0);
            sentMessages.add(msg);
            return new EmailSendResult("smtp", "<msg-" + sentMessages.size() + "@doh.local>");
        })
            .when(smtpEmailProvider)
            .sendEmail(any(TransactionalEmailMessage.class));
    }

    private void awaitCondition(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000L;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(25);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    @Test
    void developmentModeWithMissingCredentialsStartsCleanlyAndNeverMarksSent() throws Exception {
        // Default test config has empty SMTP host/credentials -> provider is disabled safely
        assertThat(smtpEmailProvider.isConfigured()).isFalse();
        createEvent(null, null);

        DonorRegistrationResponse response = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Dev Mode Donor",
                "dev.donor@example.com",
                "0771234567",
                LocalDate.of(2002, 5, 10),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        assertThat(response.registrationStatus()).isEqualTo(RegistrationStatus.PENDING_SLOT);

        awaitCondition(() -> {
            List<NotificationJob> jobs =
                notificationJobRepository.findByDonorRegistrationId(response.registrationId());
            return !jobs.isEmpty() && jobs.get(0).getStatus() == NotificationStatus.DELIVERY_DISABLED;
        });

        NotificationJob job =
            notificationJobRepository.findByDonorRegistrationId(response.registrationId()).get(0);
        assertThat(job.getStatus()).isEqualTo(NotificationStatus.DELIVERY_DISABLED);
        assertThat(job.getSentAt()).isNull();
        assertThat(job.getLastError()).contains("disabled");
        verify(smtpEmailProvider, never()).sendEmail(any());
    }

    @Test
    void queuesAndSendsPendingSlotAndConfirmedConfirmationEmailsAfterCommit() throws Exception {
        configureFakeConfiguredProvider();
        notificationProperties.getSupport().setEmail("care@doh-sliit.example");
        EventConfig event = createEvent(null, null);

        // 1. PENDING_SLOT registration
        DonorRegistrationResponse pendingResp = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Pending Donor",
                "pending@example.com",
                "0711112222",
                LocalDate.of(2002, 1, 20),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        awaitCondition(() -> {
            List<NotificationJob> jobs =
                notificationJobRepository.findByDonorRegistrationId(pendingResp.registrationId());
            return !jobs.isEmpty() && jobs.get(0).getStatus() == NotificationStatus.SENT;
        });
        assertThat(sentMessages).hasSize(1);
        TransactionalEmailMessage pendingEmail = sentMessages.get(0);
        assertThat(pendingEmail.toEmail()).isEqualTo("pending@example.com");
        assertThat(pendingEmail.htmlBody()).contains("Drops of Hope 2027");
        assertThat(pendingEmail.htmlBody()).contains("Pending Time Slot");
        assertThat(pendingEmail.htmlBody()).contains("To Be Announced");
        assertThat(pendingEmail.htmlBody()).contains("/ticket/redeem?code=");
        assertThat(pendingEmail.htmlBody()).contains("care@doh-sliit.example");
        assertThat(pendingEmail.plainTextBody()).contains("Pending Assignment");

        NotificationJob pendingJob =
            notificationJobRepository.findByDonorRegistrationId(pendingResp.registrationId()).get(0);
        assertThat(pendingJob.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(pendingJob.getNotificationType())
            .isEqualTo(NotificationType.REGISTRATION_CONFIRMATION);
        assertThat(pendingJob.getProviderMessageId()).isNotBlank();

        // Ensure neither notification_jobs nor redemption table stores plaintext redemption tokens
        String codeParam = extractRedemptionCode(pendingEmail.plainTextBody());
        assertThat(pendingJob.getPayloadMetadata()).isNull();
        List<QrTicketRedemptionToken> storedRedemptions = redemptionTokenRepository.findAll();
        assertThat(storedRedemptions).hasSize(1);
        assertThat(storedRedemptions.get(0).getRedemptionTokenHash()).isNotEqualTo(codeParam);

        // 2. CONFIRMED registration with slot & venue
        event.setEventDate(LocalDate.of(2027, 8, 20));
        event.setVenue("SLIIT New Auditorium");
        eventConfigRepository.saveAndFlush(event);
        createSlot(event, "09:00 AM Window", 0);

        DonorRegistrationResponse confirmedResp = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Confirmed Donor",
                "confirmed@sliit.lk",
                "0772223333",
                LocalDate.of(2003, 7, 14),
                null,
                true,
                "IT23111222",
                lk.doh.entity.Faculty.FACULTY_OF_COMPUTING,
                lk.doh.entity.AcademicYear.YEAR_2,
                lk.doh.entity.Semester.SEMESTER_1,
                true
            )
        );

        awaitCondition(() -> {
            List<NotificationJob> jobs = notificationJobRepository
                .findByDonorRegistrationId(confirmedResp.registrationId())
                .stream()
                .filter(j -> j.getChannel() == NotificationChannel.EMAIL)
                .toList();
            return !jobs.isEmpty() && jobs.get(0).getStatus() == NotificationStatus.SENT;
        });
        assertThat(sentMessages).hasSize(2);
        TransactionalEmailMessage confirmedEmail = sentMessages.get(1);
        assertThat(confirmedEmail.toEmail()).isEqualTo("confirmed@sliit.lk");
        assertThat(confirmedEmail.htmlBody()).contains("09:00 AM Window");
        assertThat(confirmedEmail.htmlBody()).contains("SLIIT New Auditorium");
        assertThat(confirmedEmail.htmlBody()).contains("Confirmed");

        NotificationJob confirmedJob = notificationJobRepository
            .findByDonorRegistrationId(confirmedResp.registrationId())
            .stream()
            .filter(j -> j.getChannel() == NotificationChannel.EMAIL)
            .findFirst()
            .orElseThrow();
        assertThat(confirmedJob.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void rollsBackNotificationJobAndNeverSendsEmailWhenRegistrationFails() throws Exception {
        configureFakeConfiguredProvider();
        createEvent(null, null);

        doThrow(new QrTicketGenerationException("Simulated failure"))
            .when(qrCodeRenderer)
            .renderPngDataUrl(any());

        DonorRegistrationRequest request = new DonorRegistrationRequest(
            "Rollback Email Donor",
            "rollback.email@example.com",
            "0774445555",
            LocalDate.of(2001, 3, 12),
            null,
            false,
            null,
            null,
            null,
            null,
            true
        );

        assertThatThrownBy(() -> registrationService.registerDonor(request))
            .isInstanceOf(QrTicketGenerationException.class);

        Thread.sleep(150);
        assertThat(donorRegistrationRepository.count()).isZero();
        assertThat(notificationJobRepository.count()).isZero();
        assertThat(sentMessages).isEmpty();
        verify(smtpEmailProvider, never()).sendEmail(any());
    }

    @Test
    void preventsDuplicateNotificationsAndRetriesTransientFailuresWithExponentialBackoff()
        throws Exception {
        notificationProperties.setMaxRetries(3);
        notificationProperties.setRetryBaseDelaySeconds(10);
        createEvent(LocalDate.of(2027, 9, 10), "SLIIT Main Campus");

        // Disable auto dispatch for deterministic step-by-step retry verification first
        doReturn(true).when(smtpEmailProvider).isConfigured();
        doThrow(new EmailDeliveryException("Temporary SMTP 421 timeout", true))
            .when(smtpEmailProvider)
            .sendEmail(any());

        DonorRegistrationResponse resp = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Retry Donor",
                "retry@example.com",
                "0776667777",
                LocalDate.of(2002, 8, 8),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        awaitCondition(() -> {
            List<NotificationJob> jobs =
                notificationJobRepository.findByDonorRegistrationId(resp.registrationId());
            return !jobs.isEmpty() && jobs.get(0).getRetryCount() == 1;
        });

        NotificationJob afterFirstFail =
            notificationJobRepository.findByDonorRegistrationId(resp.registrationId()).get(0);
        assertThat(afterFirstFail.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(afterFirstFail.getRetryCount()).isEqualTo(1);
        assertThat(afterFirstFail.getNextAttemptAt()).isAfter(Instant.now().plusSeconds(5));

        // Duplicate idempotency check
        var regEntity = donorRegistrationRepository.findById(resp.registrationId()).orElseThrow();
        NotificationJob duplicateResult = transactionTemplate.execute(
            status -> notificationQueueService.queueRegistrationConfirmation(regEntity)
        );
        assertThat(duplicateResult).isNull();
        assertThat(notificationJobRepository.findByDonorRegistrationId(resp.registrationId()))
            .hasSize(1);

        // Make due and fail attempt #2 -> backoff doubles (>= 20s)
        afterFirstFail.setNextAttemptAt(Instant.now().minusSeconds(1));
        notificationJobRepository.save(afterFirstFail);
        retryScheduler.processDueRetries();

        NotificationJob afterSecondFail =
            notificationJobRepository.findById(afterFirstFail.getId()).orElseThrow();
        assertThat(afterSecondFail.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(afterSecondFail.getRetryCount()).isEqualTo(2);
        assertThat(afterSecondFail.getNextAttemptAt()).isAfter(Instant.now().plusSeconds(15));

        // Attempt #3 fails -> status transitions to terminal FAILED and revokes unredeemed links
        afterSecondFail.setNextAttemptAt(Instant.now().minusSeconds(1));
        notificationJobRepository.save(afterSecondFail);
        retryScheduler.processDueRetries();

        NotificationJob afterMaxRetries =
            notificationJobRepository.findById(afterFirstFail.getId()).orElseThrow();
        assertThat(afterMaxRetries.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(afterMaxRetries.getRetryCount()).isEqualTo(3);
        assertThat(afterMaxRetries.getNextAttemptAt()).isNull();
        assertThat(
            redemptionTokenRepository.findAll().stream().allMatch(QrTicketRedemptionToken::isRevoked)
        )
            .isTrue();
    }

    @Test
    void rendersAllFiveTemplatesSafelyEscapingHtmlAndRejectingHeaderInjection() {
        EventConfig event = createEvent(LocalDate.of(2027, 10, 5), "<script>alert(1)</script> Hall");
        TimeSlot oldSlot = createSlot(event, "<b>08:30 Slot</b>", 0);
        TimeSlot newSlot = createSlot(event, "11:00 Slot", 2);

        DonorRegistrationResponse created = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "<img src=x onerror=alert(1)>",
                "xss.test@example.com",
                "0778889999",
                LocalDate.of(2002, 2, 2),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        transactionTemplate.executeWithoutResult(status -> {
            var reg = donorRegistrationRepository.findById(created.registrationId()).orElseThrow();

            NotificationJob job = new NotificationJob();
            job.setDonorRegistration(reg);
            job.setChannel(NotificationChannel.EMAIL);
            job.setRecipient(reg.getEmail());

            for (NotificationType type : NotificationType.values()) {
                job.setNotificationType(type);
                if (type == NotificationType.TIME_SLOT_CHANGED) {
                    reg.setTimeSlot(newSlot);
                    NotificationTemplateContent content = templateService.render(
                        job,
                        "https://doh.sliit.lk/ticket/redeem?code=abc123",
                        NotificationTemplateService.formatTimeSlot(oldSlot, reg.getStatus())
                    );
                    assertThat(content.htmlBody()).doesNotContain("<script>");
                    assertThat(content.htmlBody()).doesNotContain("<img src=x");
                    assertThat(content.htmlBody())
                        .contains("&lt;script&gt;alert(1)&lt;/script&gt;");
                    assertThat(content.htmlBody()).contains("08:30 Slot");
                    assertThat(content.plainTextBody()).containsIgnoringCase("Drops of Hope 2027");
                } else {
                    NotificationTemplateContent content = templateService.render(
                        job,
                        "https://doh.sliit.lk/ticket/redeem?code=abc123",
                        null
                    );
                    assertThat(content.subject()).isNotBlank();
                    assertThat(content.htmlBody()).doesNotContain("<script>");
                    assertThat(content.htmlBody()).doesNotContain("<img src=x");
                    assertThat(content.plainTextBody()).contains("/ticket/redeem?code=abc123");
                }
            }
        });

        // Email header injection protection
        assertThatThrownBy(
            () ->
                EmailHeaderSanitizer.requireValidEmailAddress(
                    "attacker@example.com\r\nBcc: victim@example.com",
                    "recipient"
                )
        )
            .isInstanceOf(EmailDeliveryException.class)
            .satisfies(ex -> assertThat(((EmailDeliveryException) ex).isRetryable()).isFalse());
    }

    @Test
    void triggersSlotAssignedSlotChangedEventUpdateAndDateAwareReminderEmails()
        throws Exception {
        configureFakeConfiguredProvider();
        EventConfig event = createEvent(null, null);
        TimeSlot slotA = createSlot(event, "09:00 AM Slot", 0);
        TimeSlot slotB = createSlot(event, "10:00 AM Slot", 1);

        // Ensure reminder scheduler does NOTHING when eventDate is null
        assertThat(lifecycleService.scheduleDueDonationReminders(LocalDate.of(2027, 8, 19)))
            .isZero();

        // Register donor while no free slot is allocated initially by turning off auto-allocation
        event.setAutoSlotAllocationEnabled(false);
        eventConfigRepository.saveAndFlush(event);
        DonorRegistrationResponse regResp = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Lifecycle Donor",
                "lifecycle@example.com",
                "0771010101",
                LocalDate.of(2001, 11, 1),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        awaitCondition(() -> sentMessages.size() == 1);

        // Assign slot -> TIME_SLOT_ASSIGNED
        lifecycleService.assignOrChangeDonorTimeSlot(regResp.registrationId(), slotA.getId(), "r1");
        awaitCondition(() -> sentMessages.size() == 2);
        assertThat(sentMessages.get(1).subject()).contains("Time Slot Is Assigned");
        assertThat(sentMessages.get(1).htmlBody()).contains("09:00 AM Slot");

        // Change slot -> TIME_SLOT_CHANGED with previous slot reference
        lifecycleService.assignOrChangeDonorTimeSlot(regResp.registrationId(), slotB.getId(), "r2");
        awaitCondition(() -> sentMessages.size() == 3);
        assertThat(sentMessages.get(2).subject()).contains("Time Slot Changed");
        assertThat(sentMessages.get(2).htmlBody()).contains("09:00 AM Slot");
        assertThat(sentMessages.get(2).htmlBody()).contains("10:00 AM Slot");

        // Update event details -> EVENT_DETAILS_UPDATED
        int updatedQueued = lifecycleService.updateEventDetailsAndNotifyDonors(
            2027,
            LocalDate.of(2027, 8, 20),
            LocalTime.of(8, 30),
            LocalTime.of(16, 0),
            "SLIIT Quadrangle",
            "Bring student ID."
        );
        assertThat(updatedQueued).isEqualTo(1);
        awaitCondition(() -> sentMessages.size() == 4);
        assertThat(sentMessages.get(3).htmlBody()).contains("SLIIT Quadrangle");

        // Re-running exact same event update is idempotent (0 duplicate emails)
        assertThat(
            lifecycleService.updateEventDetailsAndNotifyDonors(
                2027,
                LocalDate.of(2027, 8, 20),
                LocalTime.of(8, 30),
                LocalTime.of(16, 0),
                "SLIIT Quadrangle",
                "Bring student ID."
            )
        )
            .isZero();

        // Reminder scheduler triggers when today == eventDate - 1, and only once
        assertThat(lifecycleService.scheduleDueDonationReminders(LocalDate.of(2027, 8, 19)))
            .isEqualTo(1);
        awaitCondition(() -> sentMessages.size() == 5);
        assertThat(sentMessages.get(4).subject()).contains("Donation Reminder");
        assertThat(lifecycleService.scheduleDueDonationReminders(LocalDate.of(2027, 8, 19)))
            .isZero();
    }

    @Test
    void redeemsOneTimeQrLinkWithRecipientVerificationWorksInVerifyAndBlocksReuseAndBruteForce()
        throws Exception {
        configureFakeConfiguredProvider();
        createEvent(LocalDate.of(2027, 11, 15), "SLIIT Main Hall");

        DonorRegistrationResponse created = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Secure Redeem Donor",
                "secure.redeem@example.com",
                "0775554444",
                LocalDate.of(2002, 6, 15),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );
        awaitCondition(() -> sentMessages.size() == 1);
        String redemptionCode = extractRedemptionCode(sentMessages.get(0).plainTextBody());

        // 1. Wrong email fails without exposing donor data
        String wrongEmailJson =
            mockMvc
                .perform(
                    post("/api/tickets/redeem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new TicketRedemptionRequest(redemptionCode, "wrong@example.com")
                            )
                        )
                )
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.code").value("INVALID_REDEMPTION"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(wrongEmailJson).doesNotContain("secure.redeem@example.com");
        assertThat(wrongEmailJson).doesNotContain(redemptionCode);

        // 2. Correct email redeems one-time link and returns a valid QR pass PNG
        String redeemJson =
            mockMvc
                .perform(
                    post("/api/tickets/redeem")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            objectMapper.writeValueAsString(
                                new TicketRedemptionRequest(
                                    redemptionCode,
                                    "SECURE.REDEEM@EXAMPLE.COM"
                                )
                            )
                        )
                )
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.ticketStatus").value("VALID"))
                .andExpect(jsonPath("$.registrationStatus").value("PENDING_SLOT"))
                .andExpect(
                    jsonPath("$.qrCodeDataUrl")
                        .value(org.hamcrest.Matchers.startsWith("data:image/png;base64,"))
                )
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(redeemJson).doesNotContain("Secure Redeem Donor");
        assertThat(redeemJson).doesNotContain("secure.redeem@example.com");

        // 3. Reusing the same one-time link is rejected with 410 GONE
        mockMvc
            .perform(
                post("/api/tickets/redeem")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new TicketRedemptionRequest(redemptionCode, "secure.redeem@example.com")
                        )
                    )
            )
            .andExpect(status().isGone())
            .andExpect(jsonPath("$.code").value("INVALID_REDEMPTION"));

        // 4. Redeemed QR PNG decodes and verifies in existing Step 06 POST /api/tickets/verify
        String redeemedToken = decodeVerificationToken(redeemJson);
        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(new TicketVerificationRequest(redeemedToken)))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"))
            .andExpect(jsonPath("$.registrationStatus").value("PENDING_SLOT"))
            .andExpect(jsonPath("$.venue").value("SLIIT Main Hall"));

        // 5. Original QR pass returned at registration ALSO still works cleanly
        String originalRegToken =
            decodeVerificationTokenFromDataUrl(created.qrCodeDataUrl());
        mockMvc
            .perform(
                post("/api/tickets/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            new TicketVerificationRequest(originalRegToken)
                        )
                    )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ticketStatus").value("VALID"));

        // 6. Rate limiting protects /api/tickets/redeem with HTTP 429
        ticketProperties.setRedeemRateLimitMaxRequests(1);
        rateLimitFilter.resetBuckets();
        String ratePayload = objectMapper.writeValueAsString(
            new TicketRedemptionRequest(redemptionCode, "secure.redeem@example.com")
        );
        mockMvc
            .perform(
                post("/api/tickets/redeem")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(ratePayload)
            )
            .andExpect(status().isGone());
        mockMvc
            .perform(
                post("/api/tickets/redeem")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(ratePayload)
            )
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void configuresBrevoSmtpDefaultsAndRequiresCredentialsBeforeSending() {
        assertThat(notificationProperties.getSmtp().getHost()).isEqualTo("smtp-relay.brevo.com");
        assertThat(notificationProperties.getSmtp().getPort()).isEqualTo(587);
        assertThat(notificationProperties.getSmtp().isAuth()).isTrue();
        assertThat(notificationProperties.getSmtp().isStarttls()).isTrue();
        assertThat(notificationProperties.getSmtp().isStarttlsRequired()).isTrue();
        assertThat(notificationProperties.getSmtp().isSsl()).isFalse();
        assertThat(notificationProperties.getSender().getFromName()).isEqualTo("Drops of Hope 2027");

        // Spring Boot Mail JavaMailSender bean reflects Brevo SMTP host/port & STARTTLS config
        assertThat(springMailSender).isInstanceOf(JavaMailSenderImpl.class);
        JavaMailSenderImpl impl = (JavaMailSenderImpl) springMailSender;
        assertThat(impl.getHost()).isEqualTo("smtp-relay.brevo.com");
        assertThat(impl.getPort()).isEqualTo(587);
        assertThat(impl.getJavaMailProperties().getProperty("mail.smtp.starttls.enable"))
            .isEqualTo("true");
        assertThat(impl.getJavaMailProperties().getProperty("mail.smtp.starttls.required"))
            .isEqualTo("true");

        // Startup must have queued/sent zero emails and provider stays disabled without env vars
        assertThat(notificationJobRepository.count()).isZero();
        assertThat(smtpEmailProvider.isConfigured()).isFalse();

        // Setting verified sender + Brevo credentials enables the provider cleanly without calling send()
        String prevUser = notificationProperties.getSmtp().getUsername();
        String prevPass = notificationProperties.getSmtp().getPassword();
        String prevFrom = notificationProperties.getSender().getFromAddress();
        try {
            notificationProperties.getSmtp().setUsername("brevo-login@smtp-brevo.com");
            notificationProperties.getSmtp().setPassword("test-brevo-key-not-sent");
            notificationProperties.getSender().setFromAddress("verified@dropsofhope.lk");
            assertThat(smtpEmailProvider.isConfigured()).isTrue();

            JavaMailSender configuredSender = smtpEmailProvider.buildMailSender();
            JavaMailSenderImpl built = (JavaMailSenderImpl) configuredSender;
            assertThat(built.getHost()).isEqualTo("smtp-relay.brevo.com");
            assertThat(built.getPort()).isEqualTo(587);
            assertThat(built.getJavaMailProperties().getProperty("mail.smtp.starttls.required"))
                .isEqualTo("true");
        } finally {
            notificationProperties.getSmtp().setUsername(prevUser);
            notificationProperties.getSmtp().setPassword(prevPass);
            notificationProperties.getSender().setFromAddress(prevFrom);
        }
        verify(smtpEmailProvider, never()).sendEmail(any());
    }

    private String extractRedemptionCode(String plainText) {
        String marker = "/ticket/redeem?code=";
        int start = plainText.indexOf(marker);
        assertThat(start).isGreaterThanOrEqualTo(0);
        int codeStart = start + marker.length();
        int end = codeStart;
        while (end < plainText.length() && !Character.isWhitespace(plainText.charAt(end))) {
            end++;
        }
        return plainText.substring(codeStart, end);
    }

    private String decodeVerificationToken(String json) throws Exception {
        JsonNode node = objectMapper.readTree(json);
        return decodeVerificationTokenFromDataUrl(node.get("qrCodeDataUrl").asText());
    }

    private String decodeVerificationTokenFromDataUrl(String dataUrl) throws Exception {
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
}
