package lk.doh.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lk.doh.entity.AdminUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminUserRepository extends JpaRepository<AdminUser, UUID> {

    Optional<AdminUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<AdminUser> findAllByOrderByCreatedAtAscIdAsc();
}
