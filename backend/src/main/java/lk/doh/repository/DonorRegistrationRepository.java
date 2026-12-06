package lk.doh.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.RegistrationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DonorRegistrationRepository extends JpaRepository<DonorRegistration, UUID> {

    boolean existsByEventIdAndEmailIgnoreCase(UUID eventId, String email);

    Optional<DonorRegistration> findByEventIdAndEmailIgnoreCase(UUID eventId, String email);

    List<DonorRegistration> findByEventIdOrderByCreatedAtDesc(UUID eventId);

    List<DonorRegistration> findByEventIdAndStatusNotOrderByCreatedAtDesc(
        UUID eventId,
        RegistrationStatus excludedStatus
    );

    List<DonorRegistration> findByEventIdAndStatusOrderByCreatedAtAscIdAsc(
        UUID eventId,
        RegistrationStatus status
    );

    @EntityGraph(attributePaths = {"timeSlot"})
    List<DonorRegistration> findByEventIdAndStatusAndTimeSlotIsNotNullOrderByCreatedAtAscIdAsc(
        UUID eventId,
        RegistrationStatus status
    );

    @EntityGraph(attributePaths = {"timeSlot"})
    List<DonorRegistration> findByTimeSlotIdOrderByCreatedAtAscIdAsc(UUID timeSlotId);

    @EntityGraph(attributePaths = {"timeSlot"})
    List<DonorRegistration> findByTimeSlotIdAndStatusNotOrderByCreatedAtAscIdAsc(
        UUID timeSlotId,
        RegistrationStatus excludedStatus
    );

    @EntityGraph(attributePaths = {"timeSlot"})
    List<DonorRegistration> findByEventIdAndIdIn(UUID eventId, Collection<UUID> ids);

    @EntityGraph(attributePaths = {"timeSlot"})
    List<DonorRegistration> findByEventIdAndIdInAndStatusNot(
        UUID eventId,
        Collection<UUID> ids,
        RegistrationStatus excludedStatus
    );

    @EntityGraph(attributePaths = {"timeSlot"})
    Page<DonorRegistration> findByEventIdAndStatusNotOrderByCreatedAtDesc(
        UUID eventId,
        RegistrationStatus excludedStatus,
        Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT dr FROM DonorRegistration dr WHERE dr.id = :id")
    Optional<DonorRegistration> findByIdForUpdate(@Param("id") UUID id);

    long countByEventId(UUID eventId);

    long countByEventIdAndStatus(UUID eventId, RegistrationStatus status);

    long countByEventIdAndStatusNot(UUID eventId, RegistrationStatus status);

    long countByEventIdAndStatusNotIn(
        UUID eventId,
        Collection<RegistrationStatus> excludedStatuses
    );
}
