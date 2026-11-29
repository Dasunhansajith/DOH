package lk.doh.admin;

import java.util.Locale;
import lk.doh.entity.RegistrationStatus;

/**
 * Filter criteria shared across paginated Donor Management views and full exports.
 */
public record AdminDonorFilter(
    String search,
    RegistrationStatus registrationStatus,
    String slotStatus,
    String checkInStatus
) {

    public static AdminDonorFilter normalize(
        String search,
        RegistrationStatus registrationStatus,
        String slotStatus,
        String checkInStatus
    ) {
        return new AdminDonorFilter(
            normalizeText(search),
            registrationStatus,
            normalizeUpper(slotStatus),
            normalizeUpper(checkInStatus)
        );
    }

    private static String normalizeText(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeUpper(String raw) {
        String trimmed = normalizeText(raw);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}

