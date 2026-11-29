package lk.doh.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.Faculty;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.Semester;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Verifies Flyway SQL migration execution, Hibernate `ddl-auto: validate` across all
 * entities, foreign-key relationships, unique constraints, and slot locking queries.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SchemaAndRepositoryIntegrationTest {

    @Autowired
    private EventConfigRepository eventConfigRepository;

    @Autowired
    private TimeSlotRepository timeSlotRepository;

    @Autowired
    private DonorRegistrationRepository donorRegistrationRepository;

    @Autowired
    private QrTicketRepository qrTicketRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Test
    void persistsFullDomainGraphAndEnforcesSlotCapacityAtomically() throws Exception {
        EventConfig event = new EventConfig();
        event.setEditionYear(2099);
        event.setEventName("Drops of Hope Schema Test");
        event.setRegistrationOpen(false);
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(1);
        event = eventConfigRepository.saveAndFlush(event);

        Instant slotStart = Instant.parse("2027-07-01T03:30:00Z");
        Instant slotEnd = slotStart.plus(1, ChronoUnit.HOURS);

        TimeSlot slot = new TimeSlot();
        slot.setEvent(event);
        slot.setSlotLabel("Morning Window 1");
        slot.setStartTime(slotStart);
        slot.setEndTime(slotEnd);
        slot.setMaxCapacity(1);
        slot.setAllocatedCount(0);
        slot.setActive(true);
        slot = timeSlotRepository.saveAndFlush(slot);

        // First allocation succeeds via pessimistic lock lookup + atomic increment
        List<TimeSlot> candidates = timeSlotRepository.findAvailableSlotsForUpdate(
            event.getId(),
            PageRequest.of(0, 1)
        );
        assertThat(candidates).hasSize(1);
        int claimed = timeSlotRepository.incrementAllocatedCountIfAvailable(
            slot.getId(),
            Instant.now()
        );
        assertThat(claimed).isEqualTo(1);

        // Second allocation must return 0 updated rows once max_capacity (1) is reached
        int secondClaim = timeSlotRepository.incrementAllocatedCountIfAvailable(
            slot.getId(),
            Instant.now()
        );
        assertThat(secondClaim).isZero();

        DonorRegistration donor = new DonorRegistration();
        donor.setEvent(event);
        donor.setTimeSlot(slot);
        donor.setFullName("Kasun Perera");
        donor.setEmail("kasun.perera@sliit.lk");
        donor.setPhone("0771234567");
        donor.setDateOfBirth(LocalDate.of(2003, 5, 14));
        donor.setBloodGroup(BloodGroup.O_POS);
        donor.setSliitStudent(true);
        donor.setItNumber("IT23123456");
        donor.setFaculty(Faculty.FACULTY_OF_COMPUTING);
        donor.setAcademicYear(AcademicYear.YEAR_2);
        donor.setSemester(Semester.SEMESTER_1);
        donor.setConsentAccepted(true);
        donor.setStatus(RegistrationStatus.CONFIRMED);
        donor = donorRegistrationRepository.saveAndFlush(donor);

        byte[] digest = MessageDigest.getInstance("SHA-256")
            .digest("opaque-random-ticket-secret".getBytes(StandardCharsets.UTF_8));
        String tokenHash = HexFormat.of().formatHex(digest);

        QrTicket ticket = new QrTicket();
        ticket.setDonorRegistration(donor);
        ticket.setTokenHash(tokenHash);
        ticket.setStatus(TicketStatus.ISSUED);
        ticket.setIssuedAt(Instant.now());
        ticket = qrTicketRepository.saveAndFlush(ticket);

        assertThat(qrTicketRepository.findByTokenHash(tokenHash))
            .isPresent()
            .get()
            .extracting(QrTicket::getId)
            .isEqualTo(ticket.getId());

        NotificationJob emailJob = new NotificationJob();
        emailJob.setDonorRegistration(donor);
        emailJob.setChannel(NotificationChannel.EMAIL);
        emailJob.setRecipient(donor.getEmail());
        emailJob.setStatus(NotificationStatus.PENDING);
        notificationJobRepository.saveAndFlush(emailJob);

        assertThat(
            notificationJobRepository.findDueJobs(
                NotificationStatus.PENDING,
                Instant.now().plusSeconds(5),
                PageRequest.of(0, 10)
            )
        ).hasSize(1);

        // Duplicate registration for same event & email is blocked by uq_donor_reg_event_email
        DonorRegistration duplicate = new DonorRegistration();
        duplicate.setEvent(event);
        duplicate.setFullName("Duplicate Donor");
        duplicate.setEmail("kasun.perera@sliit.lk");
        duplicate.setPhone("0779999999");
        duplicate.setDateOfBirth(LocalDate.of(2002, 1, 1));
        duplicate.setSliitStudent(false);
        duplicate.setFaculty(Faculty.CAHM);
        duplicate.setConsentAccepted(true);
        duplicate.setStatus(RegistrationStatus.CONFIRMED);

        assertThatThrownBy(() -> donorRegistrationRepository.saveAndFlush(duplicate))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}

