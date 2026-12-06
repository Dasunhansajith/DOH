package lk.doh.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Locale;
import lk.doh.entity.AdminUser;
import lk.doh.repository.AdminUserRepository;
import lk.doh.security.AdminPrincipal;
import lk.doh.security.AdminRoleSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticates campaign administrators against BCrypt hashes and establishes HttpOnly cookie sessions.
 */
@Service
public class AdminAuthService {

    private static final Logger log = LoggerFactory.getLogger(AdminAuthService.class);

    private final AuthenticationManager authenticationManager;
    private final AdminUserRepository adminUserRepository;
    private final SecurityContextRepository securityContextRepository =
        new HttpSessionSecurityContextRepository();
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
        SecurityContextHolder.getContextHolderStrategy();

    public AdminAuthService(
        AuthenticationManager authenticationManager,
        AdminUserRepository adminUserRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.adminUserRepository = adminUserRepository;
    }

    @Transactional
    public AdminProfileResponse login(
        AdminLoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                    normalizedEmail,
                    request.password()
                )
            );
        } catch (AuthenticationException ex) {
            log.warn("Rejected invalid admin login attempt");
            throw new AdminAuthenticationFailedException();
        }

        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        AdminPrincipal principal = (AdminPrincipal) authentication.getPrincipal();
        AdminUser admin = adminUserRepository.findById(principal.getAdminId()).orElseThrow();
        Instant now = Instant.now();
        admin.setLastLoginAt(now);
        adminUserRepository.saveAndFlush(admin);

        log.info("Admin session established adminId={} role={}", admin.getId(), admin.getRole());
        return toProfile(admin);
    }

    @Transactional(readOnly = true)
    public AdminProfileResponse getProfile(AdminPrincipal principal) {
        AdminUser admin = adminUserRepository
            .findById(principal.getAdminId())
            .orElseThrow(AdminAuthenticationFailedException::new);
        if (!admin.isActive()) {
            throw new AdminAuthenticationFailedException();
        }
        return toProfile(admin);
    }

    private AdminProfileResponse toProfile(AdminUser admin) {
        return new AdminProfileResponse(
            admin.getId(),
            admin.getEmail(),
            admin.getFullName(),
            admin.getRole(),
            AdminRoleSupport.toAccessLevel(admin.getRole()),
            admin.getLastLoginAt()
        );
    }
}
