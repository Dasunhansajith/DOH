package lk.doh.repository;

import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.EventConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventConfigRepository extends JpaRepository<EventConfig, UUID> {

    Optional<EventConfig> findByEditionYear(Integer editionYear);
}

