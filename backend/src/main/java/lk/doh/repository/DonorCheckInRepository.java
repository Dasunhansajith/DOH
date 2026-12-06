package lk.doh.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.DonorCheckIn;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DonorCheckInRepository extends JpaRepository<DonorCheckIn, UUID> {

    boolean existsByDonorRegistrationId(UUID donorRegistrationId);

    Optional<DonorCheckIn> findByDonorRegistrationId(UUID donorRegistrationId);

    long countByEventId(UUID eventId);

    @Query(
        """
        SELECT COUNT(ci.id)
        FROM DonorCheckIn ci
        WHERE ci.event.id = :eventId
          AND ci.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
        """
    )
    long countActiveByEventId(@Param("eventId") UUID eventId);

    @EntityGraph(attributePaths = {"donorRegistration", "qrTicket"})
    @Query(
        """
        SELECT ci
        FROM DonorCheckIn ci
        WHERE ci.event.id = :eventId
          AND ci.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
        ORDER BY ci.checkedInAt DESC, ci.id DESC
        """
    )
    List<DonorCheckIn> findRecentActiveByEventId(
        @Param("eventId") UUID eventId,
        Pageable pageable
    );

    @Query(
        """
        SELECT ci.timeSlotId, COUNT(ci.id)
        FROM DonorCheckIn ci
        WHERE ci.event.id = :eventId
          AND ci.timeSlotId IS NOT NULL
          AND ci.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
        GROUP BY ci.timeSlotId
        """
    )
    List<Object[]> countCheckInsGroupedBySlot(@Param("eventId") UUID eventId);
}
