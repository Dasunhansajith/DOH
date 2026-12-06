package lk.doh.admin;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lk.doh.config.AdminProperties;
import org.springframework.stereotype.Component;

/**
 * Per-admin sliding-window rate limiter and temporary lockout guard for failed password checks
 * during sensitive donor deletion confirmations.
 */
@Component
public class AdminDeleteRateLimiter {

    private final AdminProperties adminProperties;
    private final ConcurrentHashMap<UUID, AttemptState> attemptsByAdmin = new ConcurrentHashMap<>();

    public AdminDeleteRateLimiter(AdminProperties adminProperties) {
        this.adminProperties = adminProperties;
    }

    public long checkLockoutRemainingSeconds(UUID adminId) {
        if (adminId == null) {
            return 0L;
        }
        AttemptState state = attemptsByAdmin.get(adminId);
        if (state == null) {
            return 0L;
        }
        Instant now = Instant.now();
        synchronized (state) {
            if (state.lockedUntil == null) {
                return 0L;
            }
            if (!state.lockedUntil.isAfter(now)) {
                state.lockedUntil = null;
                state.failures.clear();
                return 0L;
            }
            long millisRemaining = state.lockedUntil.toEpochMilli() - now.toEpochMilli();
            return Math.max(1L, (millisRemaining + 999L) / 1000L);
        }
    }

    public void recordFailedPasswordAttempt(UUID adminId) {
        if (adminId == null) {
            return;
        }
        int maxAttempts = Math.max(1, adminProperties.getDeleteMaxFailedAttempts());
        int windowSeconds = Math.max(1, adminProperties.getDeleteFailureWindowSeconds());
        int lockoutSeconds = Math.max(1, adminProperties.getDeleteLockoutSeconds());
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(windowSeconds);

        AttemptState state = attemptsByAdmin.computeIfAbsent(adminId, id -> new AttemptState());
        synchronized (state) {
            while (!state.failures.isEmpty() && !state.failures.peekFirst().isAfter(cutoff)) {
                state.failures.pollFirst();
            }
            state.failures.addLast(now);
            if (state.failures.size() >= maxAttempts) {
                state.lockedUntil = now.plusSeconds(lockoutSeconds);
            }
        }
    }

    public void clearFailures(UUID adminId) {
        if (adminId != null) {
            attemptsByAdmin.remove(adminId);
        }
    }

    public void reset() {
        attemptsByAdmin.clear();
    }

    private static final class AttemptState {

        private final Deque<Instant> failures = new ArrayDeque<>();
        private Instant lockedUntil;
    }
}
