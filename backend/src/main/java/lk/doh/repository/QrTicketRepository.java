package lk.doh.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TicketStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QrTicketRepository extends JpaRepository<QrTicket, UUID> {

    Optional<QrTicket> findByTokenHash(String tokenHash);

    @Query(
        """
        SELECT t
        FROM QrTicket t
        JOIN FETCH t.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE t.tokenHash = :tokenHash
        """
    )
    Optional<QrTicket> findDetailedByTokenHash(@Param("tokenHash") String tokenHash);

    Optional<QrTicket> findByDonorRegistrationId(UUID donorRegistrationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT qt FROM QrTicket qt WHERE qt.donorRegistration.id = :donorRegistrationId")
    Optional<QrTicket> findByDonorRegistrationIdForUpdate(
        @Param("donorRegistrationId") UUID donorRegistrationId
    );

    @Query(
        """
        SELECT t FROM QrTicket t
        JOIN FETCH t.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE e.id = :eventId
          AND REPLACE(LOWER(CAST(t.id AS string)), '-', '') LIKE :hexPrefix
        """
    )
    List<QrTicket> findDetailedByEventIdAndTicketHexPrefix(
        @Param("eventId") UUID eventId,
        @Param("hexPrefix") String hexPrefix,
        Pageable pageable
    );

    @Query(
        """
        SELECT t FROM QrTicket t
        JOIN FETCH t.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE e.id = :eventId
          AND REPLACE(LOWER(CAST(dr.id AS string)), '-', '') LIKE :hexPrefix
        """
    )
    List<QrTicket> findDetailedByEventIdAndRegistrationHexPrefix(
        @Param("eventId") UUID eventId,
        @Param("hexPrefix") String hexPrefix,
        Pageable pageable
    );

    @Query(
        """
        SELECT qt FROM QrTicket qt
        WHERE qt.donorRegistration.id IN :registrationIds
        """
    )
    List<QrTicket> findByDonorRegistrationIdIn(
        @Param("registrationIds") Collection<UUID> registrationIds
    );

    @Query(
        """
        SELECT COUNT(qt) FROM QrTicket qt
        WHERE qt.donorRegistration.event.id = :eventId
          AND qt.status = :status
          AND qt.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
        """
    )
    long countByEventIdAndStatus(
        @Param("eventId") UUID eventId,
        @Param("status") TicketStatus status
    );

    long countByStatus(TicketStatus status);
}
