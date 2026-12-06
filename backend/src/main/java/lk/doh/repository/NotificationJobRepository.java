package lk.doh.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationStatus;
import lk.doh.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationJobRepository extends JpaRepository<NotificationJob, UUID> {

    List<NotificationJob> findByDonorRegistrationId(UUID donorRegistrationId);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByDonorRegistrationIdAndChannelAndNotificationTypeAndAppointmentVersionAndStatusIn(
        UUID donorRegistrationId,
        NotificationChannel channel,
        NotificationType notificationType,
        Integer appointmentVersion,
        Collection<NotificationStatus> statuses
    );

    boolean existsByDonorRegistrationIdAndChannelAndNotificationTypeAndStatusIn(
        UUID donorRegistrationId,
        NotificationChannel channel,
        NotificationType notificationType,
        Collection<NotificationStatus> statuses
    );

    @Query(
        value =
            """
            SELECT nj FROM NotificationJob nj
            JOIN FETCH nj.donorRegistration dr
            WHERE dr.event.id = :eventId
            ORDER BY nj.createdAt DESC, nj.id DESC
            """,
        countQuery =
            """
            SELECT COUNT(nj.id) FROM NotificationJob nj
            JOIN nj.donorRegistration dr
            WHERE dr.event.id = :eventId
            """
    )
    Page<NotificationJob> findByEventIdOrderByCreatedAtDesc(
        @Param("eventId") UUID eventId,
        Pageable pageable
    );

    @Query(
        """
        SELECT nj FROM NotificationJob nj
        JOIN FETCH nj.donorRegistration dr
        JOIN FETCH dr.event e
        LEFT JOIN FETCH dr.timeSlot ts
        WHERE nj.id = :id
        """
    )
    Optional<NotificationJob> findDetailedById(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE NotificationJob nj
        SET nj.status = lk.doh.entity.NotificationStatus.PROCESSING,
            nj.deliveryAttemptStartedAt = :now,
            nj.updatedAt = :now
        WHERE nj.id = :id
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.PENDING,
              lk.doh.entity.NotificationStatus.QUEUED
          )
        """
    )
    int claimPendingJob(@Param("id") UUID id, @Param("now") Instant now);

    @Query(
        """
        SELECT nj FROM NotificationJob nj
        WHERE nj.status IN :statuses
          AND nj.retryCount < nj.maxRetries
          AND (nj.nextAttemptAt IS NULL OR nj.nextAttemptAt <= :now)
          AND nj.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
        ORDER BY nj.createdAt ASC
        """
    )
    List<NotificationJob> findDueJobs(
        @Param("statuses") Collection<NotificationStatus> statuses,
        @Param("now") Instant now,
        Pageable pageable
    );

    default List<NotificationJob> findDueJobs(
        NotificationStatus status,
        Instant now,
        Pageable pageable
    ) {
        return findDueJobs(List.of(status), now, pageable);
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE NotificationJob nj
        SET nj.status = lk.doh.entity.NotificationStatus.PENDING,
            nj.nextAttemptAt = :now,
            nj.updatedAt = :now
        WHERE nj.status = lk.doh.entity.NotificationStatus.PROCESSING
          AND nj.deliveryAttemptStartedAt < :staleBefore
        """
    )
    int recoverStaleProcessingJobs(
        @Param("staleBefore") Instant staleBefore,
        @Param("now") Instant now
    );

    long countByChannelAndStatus(NotificationChannel channel, NotificationStatus status);

    long countByNotificationTypeAndStatus(NotificationType type, NotificationStatus status);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE NotificationJob nj
        SET nj.status = lk.doh.entity.NotificationStatus.CANCELLED,
            nj.nextAttemptAt = null,
            nj.providerStatus = 'SUPERSEDED',
            nj.lastError = :reason,
            nj.updatedAt = :now
        WHERE nj.donorRegistration.id IN (
            SELECT dr.id FROM DonorRegistration dr WHERE dr.event.id = :eventId
        )
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.PENDING,
              lk.doh.entity.NotificationStatus.QUEUED
          )
          AND nj.notificationType IN :types
        """
    )
    int cancelPendingJobsForEvent(
        @Param("eventId") UUID eventId,
        @Param("types") Collection<NotificationType> types,
        @Param("reason") String reason,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE NotificationJob nj
        SET nj.status = lk.doh.entity.NotificationStatus.CANCELLED,
            nj.nextAttemptAt = null,
            nj.providerStatus = 'SUPERSEDED',
            nj.lastError = :reason,
            nj.updatedAt = :now
        WHERE nj.donorRegistration.id = :donorId
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.PENDING,
              lk.doh.entity.NotificationStatus.QUEUED
          )
          AND nj.notificationType IN :types
        """
    )
    int cancelPendingJobsForDonor(
        @Param("donorId") UUID donorId,
        @Param("types") Collection<NotificationType> types,
        @Param("reason") String reason,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE NotificationJob nj
        SET nj.status = lk.doh.entity.NotificationStatus.CANCELLED,
            nj.nextAttemptAt = null,
            nj.providerStatus = 'DONOR_DELETED',
            nj.lastError = :reason,
            nj.updatedAt = :now
        WHERE nj.donorRegistration.id = :donorId
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.PENDING,
              lk.doh.entity.NotificationStatus.QUEUED
          )
        """
    )
    int cancelAllPendingJobsForDeletedDonor(
        @Param("donorId") UUID donorId,
        @Param("reason") String reason,
        @Param("now") Instant now
    );

    @Query(
        """
        SELECT COUNT(DISTINCT nj.donorRegistration.id)
        FROM NotificationJob nj
        WHERE nj.donorRegistration.event.id = :eventId
          AND nj.donorRegistration.status <> lk.doh.entity.RegistrationStatus.DELETED
          AND nj.notificationType IN :types
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.SENT,
              lk.doh.entity.NotificationStatus.DELIVERED
          )
        """
    )
    long countPreviouslyNotifiedDonors(
        @Param("eventId") UUID eventId,
        @Param("types") Collection<NotificationType> types
    );

    @Query(
        """
        SELECT COUNT(DISTINCT nj.donorRegistration.id)
        FROM NotificationJob nj
        WHERE nj.donorRegistration.event.id = :eventId
          AND nj.donorRegistration.id = :donorId
          AND nj.notificationType IN :types
          AND nj.status IN (
              lk.doh.entity.NotificationStatus.SENT,
              lk.doh.entity.NotificationStatus.DELIVERED
          )
        """
    )
    long countSentNotificationsForDonor(
        @Param("eventId") UUID eventId,
        @Param("donorId") UUID donorId,
        @Param("types") Collection<NotificationType> types
    );

    @Query(
        """
        SELECT COUNT(DISTINCT dr.id)
        FROM DonorRegistration dr
        WHERE dr.event.id = :eventId
          AND dr.status = lk.doh.entity.RegistrationStatus.CONFIRMED
          AND dr.timeSlot IS NOT NULL
          AND dr.notificationConsent = true
          AND EXISTS (
              SELECT 1 FROM NotificationJob nj
              WHERE nj.donorRegistration.id = dr.id
                AND nj.notificationType IN :types
                AND nj.status IN (
                    lk.doh.entity.NotificationStatus.SENT,
                    lk.doh.entity.NotificationStatus.DELIVERED
                )
          )
          AND NOT EXISTS (
              SELECT 1 FROM NotificationJob nj2
              WHERE nj2.donorRegistration.id = dr.id
                AND nj2.notificationType = lk.doh.entity.NotificationType.APPOINTMENT_CONFIRMED
                AND nj2.appointmentVersion = dr.appointmentVersion
                AND nj2.status IN (
                    lk.doh.entity.NotificationStatus.QUEUED,
                    lk.doh.entity.NotificationStatus.PENDING,
                    lk.doh.entity.NotificationStatus.PROCESSING,
                    lk.doh.entity.NotificationStatus.SENT,
                    lk.doh.entity.NotificationStatus.DELIVERED
                )
          )
        """
    )
    long countDonorsNeedingUpdatedNotification(
        @Param("eventId") UUID eventId,
        @Param("types") Collection<NotificationType> types
    );
}
