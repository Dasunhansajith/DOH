package lk.doh.repository;

import java.util.List;
import java.util.UUID;
import lk.doh.entity.DonorSlotReassignmentAudit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DonorSlotReassignmentAuditRepository
    extends JpaRepository<DonorSlotReassignmentAudit, UUID> {

    List<DonorSlotReassignmentAudit> findByDonorRegistrationIdOrderByCreatedAtDesc(
        UUID donorRegistrationId
    );

    List<DonorSlotReassignmentAudit> findByEventIdOrderByCreatedAtDescIdDesc(
        UUID eventId,
        Pageable pageable
    );
}
