package lk.doh.repository;

import java.util.List;
import java.util.UUID;
import lk.doh.entity.AdminActivityAudit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminActivityAuditRepository extends JpaRepository<AdminActivityAudit, UUID> {

    List<AdminActivityAudit> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
