package lk.doh.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.TimeSlot;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, UUID> {

    List<TimeSlot> findByEventIdOrderByStartTimeAsc(UUID eventId);

    List<TimeSlot> findByEventIdOrderByStartTimeAscEndTimeAscIdAsc(UUID eventId);

    long countByEventIdAndActiveTrue(UUID eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ts FROM TimeSlot ts
        WHERE ts.event.id = :eventId
          AND ts.active = true
        ORDER BY ts.startTime ASC, ts.endTime ASC, ts.id ASC
        """
    )
    List<TimeSlot> findAllActiveForUpdate(@Param("eventId") UUID eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ts FROM TimeSlot ts WHERE ts.id = :slotId")
    Optional<TimeSlot> findByIdForUpdate(@Param("slotId") UUID slotId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ts FROM TimeSlot ts
        WHERE ts.id IN :slotIds
        ORDER BY ts.startTime ASC, ts.endTime ASC, ts.id ASC
        """
    )
    List<TimeSlot> findByIdInOrderByChronologyForUpdate(@Param("slotIds") List<UUID> slotIds);

    @Query("SELECT COALESCE(SUM(ts.maxCapacity), 0) FROM TimeSlot ts WHERE ts.event.id = :eventId AND ts.active = true")
    long sumActiveCapacityByEventId(@Param("eventId") UUID eventId);

    @Query("SELECT COALESCE(SUM(ts.allocatedCount), 0) FROM TimeSlot ts WHERE ts.event.id = :eventId AND ts.active = true")
    long sumActiveAllocatedByEventId(@Param("eventId") UUID eventId);

    /**
     * Acquires a pessimistic write lock (`SELECT ... FOR UPDATE`) on the earliest
     * active slots with remaining capacity inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT ts FROM TimeSlot ts
        WHERE ts.event.id = :eventId
          AND ts.active = true
          AND ts.allocatedCount < ts.maxCapacity
        ORDER BY ts.startTime ASC, ts.endTime ASC, ts.id ASC
        """
    )
    List<TimeSlot> findAvailableSlotsForUpdate(
        @Param("eventId") UUID eventId,
        Pageable pageable
    );

    /**
     * Atomically increments allocated_count only when active and capacity remains.
     * Prevents overbooking even under concurrent requests.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE TimeSlot ts
        SET ts.allocatedCount = ts.allocatedCount + 1,
            ts.updatedAt = :updatedAt
        WHERE ts.id = :slotId
          AND ts.active = true
          AND ts.allocatedCount < ts.maxCapacity
        """
    )
    int incrementAllocatedCountIfAvailable(
        @Param("slotId") UUID slotId,
        @Param("updatedAt") Instant updatedAt
    );

    /**
     * Atomically decrements allocated_count when releasing an allocated donor slot.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        """
        UPDATE TimeSlot ts
        SET ts.allocatedCount = ts.allocatedCount - 1,
            ts.updatedAt = :updatedAt
        WHERE ts.id = :slotId
          AND ts.allocatedCount > 0
        """
    )
    int decrementAllocatedCountIfAllocated(
        @Param("slotId") UUID slotId,
        @Param("updatedAt") Instant updatedAt
    );
}
