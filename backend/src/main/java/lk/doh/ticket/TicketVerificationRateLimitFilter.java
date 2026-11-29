package lk.doh.ticket;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lk.doh.config.AdminProperties;
import lk.doh.config.TicketProperties;
import lk.doh.dto.ApiErrorResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-IP sliding-window rate limiter protecting {@code POST /api/tickets/verify},
 * {@code POST /api/tickets/redeem}, and {@code POST /api/admin/auth/login}.
 */
public class TicketVerificationRateLimitFilter extends OncePerRequestFilter {

    private static final String VERIFY_PATH = "/api/tickets/verify";
    private static final String REDEEM_PATH = "/api/tickets/redeem";
    private static final String ADMIN_LOGIN_PATH = "/api/admin/auth/login";
    private static final int CLEANUP_INTERVAL_REQUESTS = 100;

    private final TicketProperties ticketProperties;
    private final AdminProperties adminProperties;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Deque<Instant>> requestWindows =
        new ConcurrentHashMap<>();
    private final AtomicInteger requestCounter = new AtomicInteger(0);

    public TicketVerificationRateLimitFilter(
        TicketProperties ticketProperties,
        AdminProperties adminProperties,
        ObjectMapper objectMapper
    ) {
        this.ticketProperties = ticketProperties;
        this.adminProperties = adminProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        return !(VERIFY_PATH.equals(uri) || REDEEM_PATH.equals(uri) || ADMIN_LOGIN_PATH.equals(uri));
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        Instant now = Instant.now();
        String path = request.getRequestURI();

        int maxRequests;
        int windowSeconds;
        if (ADMIN_LOGIN_PATH.equals(path)) {
            maxRequests = Math.max(1, adminProperties.getLoginRateLimitMaxRequests());
            windowSeconds = Math.max(1, adminProperties.getLoginRateLimitWindowSeconds());
        } else if (REDEEM_PATH.equals(path)) {
            maxRequests = Math.max(1, ticketProperties.getRedeemRateLimitMaxRequests());
            windowSeconds = Math.max(1, ticketProperties.getRedeemRateLimitWindowSeconds());
        } else {
            maxRequests = Math.max(1, ticketProperties.getVerifyRateLimitMaxRequests());
            windowSeconds = Math.max(1, ticketProperties.getVerifyRateLimitWindowSeconds());
        }
        Instant cutoff = now.minusSeconds(windowSeconds);

        if (requestCounter.incrementAndGet() % CLEANUP_INTERVAL_REQUESTS == 0) {
            pruneExpiredBuckets(cutoff);
        }

        String bucketKey = path + ":" + resolveClientKey(request);
        Deque<Instant> timestamps = requestWindows.computeIfAbsent(bucketKey, key -> new ArrayDeque<>());

        long retryAfterSeconds = 0;
        boolean allowed;
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                allowed = false;
                Instant oldest = timestamps.peekFirst();
                long secondsLeft =
                    oldest == null
                        ? windowSeconds
                        : Math.max(1L, windowSeconds - (now.getEpochSecond() - oldest.getEpochSecond()));
                retryAfterSeconds = secondsLeft;
            } else {
                timestamps.addLast(now);
                allowed = true;
            }
        }

        if (!allowed) {
            writeRateLimitResponse(response, retryAfterSeconds);
            return;
        }

        filterChain.doFilter(request, response);
    }

    public void resetBuckets() {
        requestWindows.clear();
    }

    private String resolveClientKey(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null || remoteAddr.isBlank() ? "unknown" : remoteAddr;
    }

    private void pruneExpiredBuckets(Instant cutoff) {
        requestWindows.entrySet().removeIf(entry -> {
            Deque<Instant> deque = entry.getValue();
            synchronized (deque) {
                while (!deque.isEmpty() && !deque.peekFirst().isAfter(cutoff)) {
                    deque.pollFirst();
                }
                return deque.isEmpty();
            }
        });
    }

    private void writeRateLimitResponse(HttpServletResponse response, long retryAfterSeconds)
        throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, must-revalidate");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");

        ApiErrorResponse error = new ApiErrorResponse(
            Instant.now(),
            HttpStatus.TOO_MANY_REQUESTS.value(),
            HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
            "RATE_LIMIT_EXCEEDED",
            "Too many requests. Please wait a moment and try again.",
            null
        );
        objectMapper.writeValue(response.getWriter(), error);
    }
}
