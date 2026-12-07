package lk.doh.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import lk.doh.config.AdminProperties;
import lk.doh.config.TicketProperties;
import lk.doh.ticket.TicketVerificationRateLimitFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({TicketProperties.class, AdminProperties.class})
public class SecurityConfig {

    @Value("${server.servlet.session.cookie.secure:false}")
    private boolean sessionCookieSecure;

    @Value("${server.servlet.session.cookie.same-site:lax}")
    private String sessionCookieSameSite;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(
        AuthenticationConfiguration authenticationConfiguration
    ) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public TicketVerificationRateLimitFilter ticketVerificationRateLimitFilter(
        TicketProperties ticketProperties,
        AdminProperties adminProperties,
        ObjectMapper objectMapper
    ) {
        return new TicketVerificationRateLimitFilter(
            ticketProperties,
            adminProperties,
            objectMapper
        );
    }

    @Bean
    public FilterRegistrationBean<TicketVerificationRateLimitFilter> ticketVerifyRateLimitRegistration(
        TicketVerificationRateLimitFilter filter
    ) {
        FilterRegistrationBean<TicketVerificationRateLimitFilter> registration =
            new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        TicketVerificationRateLimitFilter ticketVerificationRateLimitFilter
    ) throws Exception {
        String normalizedSameSite = normalizeSameSite(sessionCookieSameSite);
        CookieCsrfTokenRepository csrfTokenRepository =
            CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookieCustomizer(cookie -> {
            cookie.path("/");
            cookie.httpOnly(false);
            cookie.secure(sessionCookieSecure);
            cookie.sameSite(normalizedSameSite);
        });

        CsrfTokenRequestAttributeHandler csrfRequestHandler =
            new CsrfTokenRequestAttributeHandler();

        return http
            .csrf(
                csrf ->
                    csrf.csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfRequestHandler)
                        .ignoringRequestMatchers(
                            "/api/registrations",
                            "/api/tickets/verify",
                            "/api/tickets/redeem"
                        )
            )
            .cors(Customizer.withDefaults())
            .sessionManagement(
                session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId())
            )
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .headers(
                headers ->
                    headers.referrerPolicy(
                        referrer ->
                            referrer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER
                            )
                    )
            )
            .addFilterBefore(
                ticketVerificationRateLimitFilter,
                UsernamePasswordAuthenticationFilter.class
            )
            .authorizeHttpRequests(
                auth ->
                    auth.requestMatchers(
                            HttpMethod.GET,
                            "/api/health",
                            "/actuator/health",
                            "/api/public/event"
                        )
                        .permitAll()
                        .requestMatchers(
                            HttpMethod.POST,
                            "/api/registrations",
                            "/api/tickets/verify",
                            "/api/tickets/redeem"
                        )
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/auth/csrf")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin/auth/login")
                        .permitAll()
                        .requestMatchers(
                            "/api/admin/auth/me",
                            "/api/admin/auth/logout",
                            "/api/admin/check-ins/**"
                        )
                        .hasAnyRole("ADMIN", "LEAD_ADMIN", "CHECK_IN_STAFF")
                        .requestMatchers("/api/admin/**")
                        .hasAnyRole("ADMIN", "LEAD_ADMIN")
                        .anyRequest()
                        .authenticated()
            )
            .build();
    }

    private static String normalizeSameSite(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Lax";
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "none" -> "None";
            case "strict" -> "Strict";
            default -> "Lax";
        };
    }
}
