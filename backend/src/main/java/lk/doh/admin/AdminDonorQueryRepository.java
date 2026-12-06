package lk.doh.admin;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dynamic JPQL repository joining donor registrations, assigned slots, and QR tickets
 * identically across paginated admin views and full Excel/Google Sheets exports.
 */
@Repository
public class AdminDonorQueryRepository {

    private static final Set<String> VALID_SLOT_FILTERS = Set.of(
        "ASSIGNED",
        "PENDING",
        "WAITLISTED",
        "CANCELLED"
    );
    private static final Set<String> VALID_CHECKIN_FILTERS = Set.of(
        "CHECKED_IN",
        "NOT_CHECKED_IN",
        "REVOKED",
        "EXPIRED",
        "NO_TICKET",
        "CANCELLED"
    );

    private final EntityManager entityManager;

    public AdminDonorQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public Page<AdminDonorRowResult> findFilteredPage(
        UUID eventId,
        AdminDonorFilter filter,
        Pageable pageable
    ) {
        QueryPlan plan = buildQueryPlan(eventId, filter);

        TypedQuery<Object[]> dataQuery = entityManager.createQuery(
            "SELECT dr, qt FROM DonorRegistration dr "
                + "LEFT JOIN FETCH dr.timeSlot ts "
                + "LEFT JOIN QrTicket qt ON qt.donorRegistration = dr "
                + plan.whereClause()
                + " ORDER BY dr.createdAt DESC, dr.id DESC",
            Object[].class
        );
        TypedQuery<Long> countQuery = entityManager.createQuery(
            "SELECT COUNT(dr.id) FROM DonorRegistration dr "
                + "LEFT JOIN QrTicket qt ON qt.donorRegistration = dr "
                + plan.whereClause(),
            Long.class
        );

        bindParameters(dataQuery, plan.parameters());
        bindParameters(countQuery, plan.parameters());

        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());

        List<AdminDonorRowResult> content = dataQuery
            .getResultList()
            .stream()
            .map(row -> new AdminDonorRowResult((DonorRegistration) row[0], (QrTicket) row[1]))
            .toList();
        long total = countQuery.getSingleResult();
        return new PageImpl<>(content, pageable, total);
    }

    @Transactional(readOnly = true)
    public List<AdminDonorRowResult> findAllFiltered(UUID eventId, AdminDonorFilter filter) {
        QueryPlan plan = buildQueryPlan(eventId, filter);
        TypedQuery<Object[]> dataQuery = entityManager.createQuery(
            "SELECT dr, qt FROM DonorRegistration dr "
                + "LEFT JOIN FETCH dr.timeSlot ts "
                + "LEFT JOIN QrTicket qt ON qt.donorRegistration = dr "
                + plan.whereClause()
                + " ORDER BY dr.createdAt DESC, dr.id DESC",
            Object[].class
        );
        bindParameters(dataQuery, plan.parameters());
        return dataQuery
            .getResultList()
            .stream()
            .map(row -> new AdminDonorRowResult((DonorRegistration) row[0], (QrTicket) row[1]))
            .toList();
    }

    private QueryPlan buildQueryPlan(UUID eventId, AdminDonorFilter filter) {
        StringBuilder where = new StringBuilder(
            "WHERE dr.event.id = :eventId AND dr.status <> :deletedStatus"
        );
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("eventId", eventId);
        params.put("deletedStatus", RegistrationStatus.DELETED);

        if (filter.search() != null) {
            String normalizedSearch = filter.search().toLowerCase(Locale.ROOT);
            String refCandidate = normalizedSearch.startsWith("reg-")
                ? normalizedSearch.substring(4)
                : normalizedSearch;
            refCandidate = refCandidate.replace("-", "");

            where.append(
                " AND (LOWER(dr.fullName) LIKE :nameSearch "
                    + "OR (dr.itNumber IS NOT NULL AND LOWER(dr.itNumber) LIKE :itSearch) "
                    + "OR REPLACE(LOWER(CAST(dr.id AS string)), '-', '') LIKE :refSearch)"
            );
            params.put("nameSearch", "%" + normalizedSearch + "%");
            params.put("itSearch", "%" + normalizedSearch + "%");
            params.put("refSearch", refCandidate.isEmpty() ? "%" + normalizedSearch + "%" : refCandidate + "%");
        }

        if (filter.registrationStatus() != null) {
            where.append(" AND dr.status = :registrationStatus");
            params.put("registrationStatus", filter.registrationStatus());
        }

        if (filter.slotStatus() != null) {
            if (!VALID_SLOT_FILTERS.contains(filter.slotStatus())) {
                throw new IllegalArgumentException(
                    "Unsupported slotStatus filter value: " + filter.slotStatus()
                );
            }
            switch (filter.slotStatus()) {
                case "ASSIGNED" ->
                    where.append(" AND dr.timeSlot IS NOT NULL AND dr.status <> :cancelledStatus");
                case "PENDING" ->
                    where.append(
                        " AND dr.timeSlot IS NULL AND dr.status IN (:pendingStatus, :confirmedStatus)"
                    );
                case "WAITLISTED" ->
                    where.append(" AND dr.timeSlot IS NULL AND dr.status = :waitlistedStatus");
                case "CANCELLED" -> where.append(" AND dr.status = :cancelledStatus");
            }
            if (
                "ASSIGNED".equals(filter.slotStatus()) || "CANCELLED".equals(filter.slotStatus())
            ) {
                params.put("cancelledStatus", RegistrationStatus.CANCELLED);
            } else if ("PENDING".equals(filter.slotStatus())) {
                params.put("pendingStatus", RegistrationStatus.PENDING_SLOT);
                params.put("confirmedStatus", RegistrationStatus.CONFIRMED);
            } else if ("WAITLISTED".equals(filter.slotStatus())) {
                params.put("waitlistedStatus", RegistrationStatus.WAITLISTED);
            }
        }

        if (filter.checkInStatus() != null) {
            if (!VALID_CHECKIN_FILTERS.contains(filter.checkInStatus())) {
                throw new IllegalArgumentException(
                    "Unsupported checkInStatus filter value: " + filter.checkInStatus()
                );
            }
            switch (filter.checkInStatus()) {
                case "CHECKED_IN" -> {
                    where.append(
                        " AND dr.status <> :ciCancelled AND (dr.status = :regCheckedIn OR qt.status = :ticketCheckedIn)"
                    );
                    params.put("ciCancelled", RegistrationStatus.CANCELLED);
                    params.put("regCheckedIn", RegistrationStatus.CHECKED_IN);
                    params.put("ticketCheckedIn", TicketStatus.CHECKED_IN);
                }
                case "NOT_CHECKED_IN" -> {
                    where.append(
                        " AND dr.status <> :nciCancelled AND dr.status <> :nciRegCheckedIn AND qt.status = :ticketIssued"
                    );
                    params.put("nciCancelled", RegistrationStatus.CANCELLED);
                    params.put("nciRegCheckedIn", RegistrationStatus.CHECKED_IN);
                    params.put("ticketIssued", TicketStatus.ISSUED);
                }
                case "REVOKED" -> {
                    where.append(" AND dr.status <> :revCancelled AND qt.status = :ticketRevoked");
                    params.put("revCancelled", RegistrationStatus.CANCELLED);
                    params.put("ticketRevoked", TicketStatus.REVOKED);
                }
                case "EXPIRED" -> {
                    where.append(" AND dr.status <> :expCancelled AND qt.status = :ticketExpired");
                    params.put("expCancelled", RegistrationStatus.CANCELLED);
                    params.put("ticketExpired", TicketStatus.EXPIRED);
                }
                case "NO_TICKET" -> {
                    where.append(" AND dr.status <> :ntCancelled AND qt.id IS NULL");
                    params.put("ntCancelled", RegistrationStatus.CANCELLED);
                }
                case "CANCELLED" -> {
                    where.append(" AND dr.status = :canStatus");
                    params.put("canStatus", RegistrationStatus.CANCELLED);
                }
            }
        }

        return new QueryPlan(where.toString(), params);
    }

    private void bindParameters(TypedQuery<?> query, Map<String, Object> params) {
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            query.setParameter(entry.getKey(), entry.getValue());
        }
    }

    private record QueryPlan(String whereClause, Map<String, Object> parameters) {}
}
