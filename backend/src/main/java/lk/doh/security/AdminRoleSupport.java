package lk.doh.security;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Normalizes organizer and scanner staff roles cleanly while maintaining full backward
 * compatibility with existing {@code ROLE_ADMIN} bootstrap and test accounts.
 */
public final class AdminRoleSupport {

    public static final String LEAD_ADMIN = "LEAD_ADMIN";
    public static final String CHECK_IN_STAFF = "CHECK_IN_STAFF";

    private AdminRoleSupport() {}

    public static boolean isLeadAdmin(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return false;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        return "ROLE_ADMIN".equals(normalized)
            || "LEAD_ADMIN".equals(normalized)
            || "ROLE_LEAD_ADMIN".equals(normalized);
    }

    public static boolean isCheckInStaff(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return false;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        return "CHECK_IN_STAFF".equals(normalized)
            || "ROLE_CHECK_IN_STAFF".equals(normalized);
    }

    public static String toAccessLevel(String rawRole) {
        if (isLeadAdmin(rawRole)) {
            return LEAD_ADMIN;
        }
        if (isCheckInStaff(rawRole)) {
            return CHECK_IN_STAFF;
        }
        return rawRole == null ? "LIMITED" : rawRole.trim().toUpperCase(Locale.ROOT);
    }

    public static Collection<? extends GrantedAuthority> resolveAuthorities(String rawRole) {
        if (isLeadAdmin(rawRole)) {
            return List.of(
                new SimpleGrantedAuthority("ROLE_LEAD_ADMIN"),
                new SimpleGrantedAuthority("ROLE_ADMIN")
            );
        }
        if (isCheckInStaff(rawRole)) {
            return List.of(new SimpleGrantedAuthority("ROLE_CHECK_IN_STAFF"));
        }
        String normalized = rawRole == null ? "USER" : rawRole.trim().toUpperCase(Locale.ROOT);
        String prefixed = normalized.startsWith("ROLE_") ? normalized : "ROLE_" + normalized;
        return List.of(new SimpleGrantedAuthority(prefixed));
    }
}
