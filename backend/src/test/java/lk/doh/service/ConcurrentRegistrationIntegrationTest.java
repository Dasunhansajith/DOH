package lk.doh.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import lk.doh.config.RegistrationProperties;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.entity.EventConfig;
import lk.doh.entity.EventScheduleStatus;
import lk.doh.entity.TimeSlot;
import lk.doh.exception.DuplicateRegistrationException;
import lk.doh.exception.NoAvailableSlotsException;
import lk.doh.repository.DonorRegistrationRepository;
import lk.doh.repository.EventConfigRepository;
import lk.doh.repository.NotificationJobRepository;
import lk.doh.repository.QrTicketRedemptionTokenRepository;
import lk.doh.repository.QrTicketRepository;
import lk.doh.repository.TimeSlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrentRegistrationIntegrationTest {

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
    private RegistrationProperties registrationProperties;

    @BeforeEach
    @org.junit.jupiter.api.AfterEach
    void reset() {
        redemptionTokenRepository.deleteAll();
        notificationJobRepository.deleteAll();
        qrTicketRepository.deleteAll();
        donorRegistrationRepository.deleteAll();
        timeSlotRepository.deleteAll();
        eventConfigRepository.deleteAll();
        registrationProperties.setMinimumAgeYears(null);
        registrationProperties.setAllowWaitlistWhenFull(false);
    }

    @Test
    void concurrentRegistrationsNeverExceedSlotCapacity() throws Exception {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event = eventConfigRepository.save(event);

        Instant base = Instant.parse("2027-08-01T03:30:00Z");
        TimeSlot slot1 = new TimeSlot();
        slot1.setEvent(event);
        slot1.setSlotLabel("Slot 1");
        slot1.setStartTime(base);
        slot1.setEndTime(base.plus(1, ChronoUnit.HOURS));
        slot1.setMaxCapacity(2);
        slot1.setAllocatedCount(0);
        slot1.setActive(true);
        slot1 = timeSlotRepository.save(slot1);

        TimeSlot slot2 = new TimeSlot();
        slot2.setEvent(event);
        slot2.setSlotLabel("Slot 2");
        slot2.setStartTime(base.plus(1, ChronoUnit.HOURS));
        slot2.setEndTime(base.plus(2, ChronoUnit.HOURS));
        slot2.setMaxCapacity(2);
        slot2.setAllocatedCount(0);
        slot2.setActive(true);
        slot2 = timeSlotRepository.save(slot2);

        int totalRequests = 10;
        ExecutorService executor = Executors.newFixedThreadPool(totalRequests);
        CountDownLatch readyLatch = new CountDownLatch(totalRequests);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger fullCount = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < totalRequests; i++) {
            final int idx = i;
            futures.add(
                executor.submit(() -> {
                    DonorRegistrationRequest req = new DonorRegistrationRequest(
                        "Donor " + idx,
                        "donor" + idx + "@example.com",
                        "077100000" + idx,
                        LocalDate.of(2002, 3, 10),
                        null,
                        false,
                        null,
                        null,
                        null,
                        null,
                        true
                    );
                    readyLatch.countDown();
                    startLatch.await();
                    try {
                        registrationService.registerDonor(req);
                        successCount.incrementAndGet();
                    } catch (NoAvailableSlotsException ex) {
                        fullCount.incrementAndGet();
                    }
                    return null;
                })
            );
        }

        readyLatch.await();
        startLatch.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(4);
        assertThat(fullCount.get()).isEqualTo(6);
        assertThat(donorRegistrationRepository.count()).isEqualTo(4);
        assertThat(qrTicketRepository.count()).isEqualTo(4);
        assertThat(qrTicketRepository.findAll().stream().map(t -> t.getTokenHash()).distinct().count())
            .isEqualTo(4);
        assertThat(timeSlotRepository.findById(slot1.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(2);
        assertThat(timeSlotRepository.findById(slot2.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(2);
    }

    @Test
    void concurrentDuplicateEmailSubmissionsPersistOnlyOneAndRollbackFailedAllocations()
        throws Exception {
        EventConfig event = new EventConfig();
        event.setEditionYear(2027);
        event.setEventName("Drops of Hope 2027");
        event.setRegistrationOpen(true);
        event.setAutoSlotAllocationEnabled(true);
        event.setScheduleStatus(EventScheduleStatus.CONFIRMED);
        event = eventConfigRepository.save(event);

        Instant base = Instant.parse("2027-08-01T03:30:00Z");
        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("Slot 1");
        slot.setStartTime(base);
        slot.setEndTime(base.plus(1, ChronoUnit.HOURS));
        slot.setMaxCapacity(5);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        slot = timeSlotRepository.save(slot);

        int threads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger duplicates = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(
                executor.submit(() -> {
                    DonorRegistrationRequest req = new DonorRegistrationRequest(
                        "Same Donor",
                        "same.donor@sliit.lk",
                        "0771234567",
                        LocalDate.of(2002, 3, 10),
                        null,
                        false,
                        null,
                        null,
                        null,
                        null,
                        true
                    );
                    ready.countDown();
                    start.await();
                    try {
                        registrationService.registerDonor(req);
                        created.incrementAndGet();
                    } catch (DuplicateRegistrationException ex) {
                        duplicates.incrementAndGet();
                    }
                    return null;
                })
            );
        }

        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        executor.shutdown();

        assertThat(created.get()).isEqualTo(1);
        assertThat(duplicates.get()).isEqualTo(4);
        assertThat(donorRegistrationRepository.count()).isEqualTo(1);
        assertThat(timeSlotRepository.findById(slot.getId()).orElseThrow().getAllocatedCount())
            .isEqualTo(1);
    }
}
