package lk.doh.config;

import lk.doh.entity.EventConfig;
import lk.doh.repository.EventConfigRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures the configured campaign edition exists in PostgreSQL cleanly without inventing
 * event dates, times, or venues. In the `local` profile, persists `registration_open = true`
 * so local development form testing works against PostgreSQL out of the box, while production
 * (`prod` profile) keeps registration closed by default until enabled by an administrator.
 */
@Component
@Profile("!test")
public class EventConfigInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EventConfigInitializer.class);

    private final EventConfigRepository eventConfigRepository;
    private final RegistrationProperties registrationProperties;

    public EventConfigInitializer(
        EventConfigRepository eventConfigRepository,
        RegistrationProperties registrationProperties
    ) {
        this.eventConfigRepository = eventConfigRepository;
        this.registrationProperties = registrationProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Integer editionYear = registrationProperties.getEditionYear();
        EventConfig event = eventConfigRepository
            .findByEditionYear(editionYear)
            .orElseGet(() -> createDefaultEvent(editionYear));

        if (registrationProperties.isSyncOpenFlagOnStartup() && !event.isRegistrationOpen()) {
            event.setRegistrationOpen(true);
            eventConfigRepository.save(event);
            log.info("Enabled local registration_open flag in database for edition={}", editionYear);
        }
    }

    private EventConfig createDefaultEvent(Integer editionYear) {
        EventConfig event = new EventConfig();
        event.setEditionYear(editionYear);
        event.setEventName("Drops of Hope " + editionYear);
        event.setRegistrationOpen(registrationProperties.isDefaultOpenOnInit());
        event.setAutoSlotAllocationEnabled(true);
        event.setDefaultSlotCapacity(20);
        event.setNotes("Official campaign date, time, and venue pending confirmation by FCSC — SLIIT.");
        EventConfig saved = eventConfigRepository.save(event);
        log.info(
            "Initialized event_config for edition={} registrationOpen={}",
            editionYear,
            saved.isRegistrationOpen()
        );
        return saved;
    }
}

