package lk.doh.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for admin session security, login rate limits, and first-admin bootstrap.
 */
@Validated
@ConfigurationProperties(prefix = "app.admin")
public class AdminProperties {

    @Min(1)
    private int loginRateLimitMaxRequests = 10;

    @Min(1)
    private int loginRateLimitWindowSeconds = 60;

    private final Bootstrap bootstrap = new Bootstrap();

    public int getLoginRateLimitMaxRequests() {
        return loginRateLimitMaxRequests;
    }

    public void setLoginRateLimitMaxRequests(int loginRateLimitMaxRequests) {
        this.loginRateLimitMaxRequests = loginRateLimitMaxRequests;
    }

    public int getLoginRateLimitWindowSeconds() {
        return loginRateLimitWindowSeconds;
    }

    public void setLoginRateLimitWindowSeconds(int loginRateLimitWindowSeconds) {
        this.loginRateLimitWindowSeconds = loginRateLimitWindowSeconds;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public static class Bootstrap {

        private String email = "";
        private String password = "";
        private String fullName = "Campaign Administrator";

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }
    }
}

