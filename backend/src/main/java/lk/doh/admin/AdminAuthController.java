package lk.doh.admin;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import lk.doh.security.AdminPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cookie-session authentication endpoints for Drops of Hope 2027 campaign administrators.
 */
@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;
    private final String sessionCookieName;
    private final boolean sessionCookieSecure;

    public AdminAuthController(
        AdminAuthService adminAuthService,
        @Value("${server.servlet.session.cookie.name:DOH_ADMIN_SESSION}") String sessionCookieName,
        @Value("${server.servlet.session.cookie.secure:false}") boolean sessionCookieSecure
    ) {
        this.adminAuthService = adminAuthService;
        this.sessionCookieName = sessionCookieName;
        this.sessionCookieSecure = sessionCookieSecure;
    }

    @GetMapping("/csrf")
    public ResponseEntity<AdminCsrfResponse> getCsrfToken(HttpServletRequest request) {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken == null) {
            return noStore(new AdminCsrfResponse("", "X-XSRF-TOKEN", "_csrf"));
        }
        // Accessing getToken() triggers CookieCsrfTokenRepository persistence when deferred.
        String tokenValue = csrfToken.getToken();
        return noStore(
            new AdminCsrfResponse(
                tokenValue,
                csrfToken.getHeaderName(),
                csrfToken.getParameterName()
            )
        );
    }

    @PostMapping("/login")
    public ResponseEntity<AdminProfileResponse> login(
        @Valid @RequestBody AdminLoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        AdminProfileResponse profile = adminAuthService.login(request, httpRequest, httpResponse);
        return noStore(profile);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN', 'CHECK_IN_STAFF')")
    public ResponseEntity<AdminProfileResponse> currentAdmin(
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(adminAuthService.getProfile(principal));
    }

    @PostMapping("/logout")
    @PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN', 'CHECK_IN_STAFF')")
    public ResponseEntity<Map<String, Boolean>> logout(
        HttpServletRequest request,
        HttpServletResponse response,
        Authentication authentication
    ) {
        SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();
        logoutHandler.setInvalidateHttpSession(true);
        logoutHandler.setClearAuthentication(true);
        logoutHandler.logout(request, response, authentication);

        Cookie expiredCookie = new Cookie(sessionCookieName, "");
        expiredCookie.setPath("/");
        expiredCookie.setHttpOnly(true);
        expiredCookie.setSecure(sessionCookieSecure);
        expiredCookie.setMaxAge(0);
        response.addCookie(expiredCookie);

        return noStore(Map.of("loggedOut", true));
    }

    private <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(body);
    }
}
