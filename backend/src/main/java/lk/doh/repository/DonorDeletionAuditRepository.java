package lk.doh.repository;

import java.util.List;
import java.util.UUID;
import lk.doh.entity.DonorDeletionAudit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DonorDeletionAuditRepository extends JpaRepository<DonorDeletionAudit, UUID> {

    List<DonorDeletionAudit> findByDonorRegistrationIdOrderByActionAtDescCreatedAtDesc(
        UUID donorRegistrationId
    );

    List<DonorDeletionAudit> findAllByOrderByActionAtDescCreatedAtDesc(Pageable pageable);
}
