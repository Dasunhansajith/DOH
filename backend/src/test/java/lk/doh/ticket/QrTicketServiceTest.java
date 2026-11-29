package lk.doh.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import lk.doh.config.TicketProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.entity.EventConfig;
import lk.doh.entity.RegistrationStatus;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class QrTicketServiceTest {

    @Autowired
    private QrTicketTokenService tokenService;

    @Autowired
    private QrTicketIssuanceService qrTicketIssuanceService;

    @Autowired
    private TransactionTemplate transactionTemplate;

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

    @MockitoSpyBean
    private QrCodeRenderer qrCodeRenderer;

    @BeforeEach
    @AfterEach
    void cleanup() {
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
    }

    @Test
    void generatesUniqueHighEntropyTokensAndDeterministicSha256Hashes() {
        Set<String> tokens = new HashSet<>();
        Set<String> hashes = new HashSet<>();

        for (int i = 0; i < 100; i++) {
            String raw = tokenService.generateRawToken();
            String hash = tokenService.hashToken(raw);
            assertThat(raw).matches("^[A-Za-z0-9_-]{43,}$");
            assertThat(hash).matches("^[a-f0-9]{64}$");
            assertThat(hash).isEqualTo(tokenService.hashToken(raw));
            tokens.add(raw);
            hashes.add(hash);
        }

        assertThat(tokens).hasSize(100);
        assertThat(hashes).hasSize(100);
    }

    @Test
    void rendersScannablePngContainingVerificationUrlWithoutPii() throws Exception {
        TicketProperties props = new TicketProperties();
        props.setPublicBaseUrl("https://doh.sliit.lk/");
        QrTicketTokenService localTokenService = new QrTicketTokenService(props);
        QrCodeRenderer localRenderer = new QrCodeRenderer(props);

        String token = localTokenService.generateRawToken();
        String url = localTokenService.buildVerificationUrl(token);
        byte[] pngBytes = localRenderer.renderPngBytes(url);

        var image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        String decoded = new MultiFormatReader()
            .decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))))
            .getText();

        assertThat(decoded).isEqualTo("https://doh.sliit.lk/ticket/verify?token=" + token);
    }

    @Test
    void preventsDuplicateTicketIssuanceAndRejectsCancelledRegistrations() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(10);
        eventConfigRepository.save(event);

        var response = registrationService.registerDonor(
            new DonorRegistrationRequest(
                "Kavindu Silva",
                "kavindu@example.com",
                "0771112222",
                LocalDate.of(2002, 4, 1),
                null,
                false,
                null,
                null,
                null,
                null,
                true
            )
        );

        var savedRegistration = donorRegistrationRepository
            .findById(response.registrationId())
            .orElseThrow();
        assertThat(qrTicketRepository.findByDonorRegistrationId(savedRegistration.getId()))
            .isPresent();

        assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> qrTicketIssuanceService.issueTicketForRegistration(savedRegistration)
                )
        )
            .isInstanceOf(QrTicketGenerationException.class)
            .hasMessageContaining("already been issued");

        var cancelled = donorRegistrationRepository.findById(response.registrationId()).orElseThrow();
        cancelled.setStatus(RegistrationStatus.CANCELLED);
        donorRegistrationRepository.saveAndFlush(cancelled);

        assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    status -> qrTicketIssuanceService.issueTicketForRegistration(cancelled)
                )
        )
            .isInstanceOf(QrTicketGenerationException.class)
            .hasMessageContaining("cancelled");
    }

    @Test
    void rollsBackRegistrationAndSlotAllocationWhenQrGenerationFails() {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(10);
        eventConfigRepository.save(event);

        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("09:00 Window");
        slot.setStartTime(Instant.parse("2027-07-15T03:30:00Z"));
        slot.setEndTime(Instant.parse("2027-07-15T04:30:00Z"));
        slot.setMaxCapacity(5);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        slot = timeSlotRepository.save(slot);

        doThrow(new QrTicketGenerationException("Simulated QR failure"))
            .when(qrCodeRenderer)
            .renderPngDataUrl(anyString());

        DonorRegistrationRequest request = new DonorRegistrationRequest(
            "Rollback Donor",
            "rollback@example.com",
            "0773334444",
            LocalDate.of(2001, 7, 15),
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

        assertThat(donorRegistrationRepository.count()).isZero();
        assertThat(qrTicketRepository.count()).isZero();
        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().getAllocatedCount())
            .isZero();
    }
}
