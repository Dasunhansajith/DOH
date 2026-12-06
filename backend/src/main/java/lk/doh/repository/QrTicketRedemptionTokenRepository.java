package lk.doh.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.QrTicketRedemptionToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QrTicketRedemptionTokenRepository
    extends JpaRepository<QrTicketRedemptionToken, UUID> {

    @Query(
        """
        SELECT rt FROM QrTicketRedemptionToken rt
        JOIN FETCH rt.qrTicket qt
        JOIN FETCH qt.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE rt.redemptionTokenHash = :redemptionTokenHash
        """
    )
    Optional<QrTicketRedemptionToken> findDetailedByRedemptionTokenHash(
        @Param("redemptionTokenHash") String redemptionTokenHash
    );

    @Query(
        """
        SELECT rt FROM QrTicketRedemptionToken rt
        JOIN FETCH rt.qrTicket qt
        JOIN FETCH qt.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE rt.qrTokenHash = :qrTokenHash
        """
    )
    Optional<QrTicketRedemptionToken> findDetailedByQrTokenHash(
        @Param("qrTokenHash") String qrTokenHash
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE QrTicketRedemptionToken rt
        SET rt.revoked = true,
            rt.updatedAt = :now
        WHERE rt.notificationJob.id = :jobId
          AND rt.redeemedAt IS NULL
          AND rt.revoked = false
        """
    )
    int revokeUnredeemedByNotificationJobId(
        @Param("jobId") UUID jobId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE QrTicketRedemptionToken rt
        SET rt.revoked = true,
            rt.updatedAt = :now
        WHERE rt.qrTicket.id = :ticketId
          AND rt.redeemedAt IS NULL
          AND rt.revoked = false
        """
    )
    int revokeAllUnredeemedByTicketId(
        @Param("ticketId") UUID ticketId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE QrTicketRedemptionToken rt
        SET rt.redeemedAt = :now,
            rt.qrTokenHash = :qrTokenHash,
            rt.updatedAt = :now
        WHERE rt.id = :id
          AND rt.redeemedAt IS NULL
          AND rt.revoked = false
          AND rt.expiresAt > :now
        """
    )
    int markRedeemedAtomically(
        @Param("id") UUID id,
        @Param("qrTokenHash") String qrTokenHash,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE QrTicketRedemptionToken rt
        SET rt.failedAttempts = rt.failedAttempts + 1,
            rt.revoked = CASE WHEN (rt.failedAttempts + 1) >= :maxAttempts THEN true ELSE rt.revoked END,
            rt.updatedAt = :now
        WHERE rt.id = :id
          AND rt.redeemedAt IS NULL
          AND rt.revoked = false
        """
    )
    int incrementFailedAttempts(
        @Param("id") UUID id,
        @Param("maxAttempts") int maxAttempts,
        @Param("now") Instant now
    );
}
