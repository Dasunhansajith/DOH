package lk.doh.admin;

import java.util.Locale;
import lk.doh.config.AdminProperties;
import lk.doh.entity.AdminUser;
import lk.doh.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotently creates the first organizer admin account from environment variables when
 * {@code admin_users} is empty. Never logs plaintext passwords or password hashes.
 */
@Component
@Profile("!test")
public class AdminBootstrapInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapInitializer.class);
    private static final int MIN_PASSWORD_LENGTH = 12;

    private final AdminUserRepository adminUserRepository;
    private final AdminProperties adminProperties;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapInitializer(
        AdminUserRepository adminUserRepository,
        AdminProperties adminProperties,
        PasswordEncoder passwordEncoder
    ) {
        this.adminUserRepository = adminUserRepository;
        this.adminProperties = adminProperties;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminUserRepository.count() > 0) {
            return;
        }

        String rawEmail = adminProperties.getBootstrap().getEmail();
        String rawPassword = adminProperties.getBootstrap().getPassword();
        if (
            rawEmail == null
                || rawEmail.isBlank()
                || rawPassword == null
                || rawPassword.isBlank()
        ) {
            log.warn(
                "No admin accounts exist in doh_db. Set ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD (min 12 chars) on startup to create the first admin account."
            );
            return;
        }

        if (rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                "ADMIN_BOOTSTRAP_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters."
            );
        }

        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        String fullName = adminProperties.getBootstrap().getFullName();
        String normalizedName =
            fullName == null || fullName.isBlank() ? "Campaign Administrator" : fullName.trim();

        AdminUser admin = new AdminUser();
        admin.setEmail(normalizedEmail);
        admin.setFullName(normalizedName);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setRole("ROLE_ADMIN");
        admin.setActive(true);

        AdminUser saved = adminUserRepository.saveAndFlush(admin);
        log.info(
            "Bootstrapped initial admin account id={} role={}",
            saved.getId(),
            saved.getRole()
        );
    }
}

