package lk.doh.admin;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;
import lk.doh.entity.DonorCheckIn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dynamic JPQL query repository for paginated, searchable, filterable Check-in History.
 */
@Repository
public class CheckInQueryRepository {

    private final EntityManager entityManager;

    public CheckInQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public Page<DonorCheckIn> findFilteredHistory(
        UUID eventId,
        String search,
        UUID slotId,
        String staff,
        CheckInMethod method,
        Pageable pageable
    ) {
        StringBuilder where = new StringBuilder("WHERE ci.event.id = :eventId");
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("eventId", eventId);

        if (search != null && !search.isBlank()) {
            String normalized = search.trim().toLowerCase(Locale.ROOT);
            where.append(
                " AND (LOWER(dr.fullName) LIKE :searchLike "
                    + "OR LOWER(ci.registrationReference) LIKE :searchLike "
                    + "OR LOWER(ci.ticketReference) LIKE :searchLike)"
            );
            params.put("searchLike", "%" + normalized + "%");
        }

        if (slotId != null) {
            where.append(" AND ci.timeSlotId = :slotId");
            params.put("slotId", slotId);
        }

        if (staff != null && !staff.isBlank()) {
            String staffLike = "%" + staff.trim().toLowerCase(Locale.ROOT) + "%";
            where.append(
                " AND (LOWER(ci.checkedInByEmail) LIKE :staffLike "
                    + "OR LOWER(COALESCE(ci.checkedInByName, '')) LIKE :staffLike)"
            );
            params.put("staffLike", staffLike);
        }

        if (method != null) {
            where.append(" AND ci.checkInMethod = :method");
            params.put("method", method);
        }

        TypedQuery<DonorCheckIn> dataQuery = entityManager.createQuery(
            "SELECT ci FROM DonorCheckIn ci "
                + "JOIN FETCH ci.donorRegistration dr "
                + "LEFT JOIN FETCH dr.timeSlot ts "
                + where
                + " ORDER BY ci.checkedInAt DESC, ci.id DESC",
            DonorCheckIn.class
        );
        TypedQuery<Long> countQuery = entityManager.createQuery(
            "SELECT COUNT(ci.id) FROM DonorCheckIn ci "
                + "JOIN ci.donorRegistration dr "
                + where,
            Long.class
        );

        for (Map.Entry<String, Object> entry : params.entrySet()) {
            dataQuery.setParameter(entry.getKey(), entry.getValue());
            countQuery.setParameter(entry.getKey(), entry.getValue());
        }

        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());

        List<DonorCheckIn> rows = dataQuery.getResultList();
        long total = countQuery.getSingleResult();
        return new PageImpl<>(rows, pageable, total);
    }
}
