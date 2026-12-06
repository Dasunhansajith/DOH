package lk.doh.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for transactional email dispatch, retry backoff, and redemption TTL.
 */
@Validated
@ConfigurationProperties(prefix = "app.notification")
public class NotificationProperties {

    @NotBlank
    private String provider = "smtp";

    private boolean emailEnabled = true;

    private boolean keepPendingWhenDisabled = false;

    private boolean schedulerEnabled = true;

    @Min(1)
    private int maxRetries = 3;

    @Min(1)
    private long retryBaseDelaySeconds = 60;

    @Min(60)
    private long retryMaxDelaySeconds = 3600;

    @Min(1)
    private long retryPollIntervalMs = 30000;

    @Min(1)
    private int retryBatchSize = 25;

    @Min(60)
    private long redemptionLinkTtlSeconds = 604800;

    @Min(1)
    private int maxRedemptionFailedAttempts = 5;

    @Min(0)
    private int reminderDaysBeforeEvent = 1;

    private final Sender sender = new Sender();
    private final Smtp smtp = new Smtp();
    private final Support support = new Support();
    private final Sms sms = new Sms();

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }

    public void setEmailEnabled(boolean emailEnabled) {
        this.emailEnabled = emailEnabled;
    }

    public boolean isKeepPendingWhenDisabled() {
        return keepPendingWhenDisabled;
    }

    public void setKeepPendingWhenDisabled(boolean keepPendingWhenDisabled) {
        this.keepPendingWhenDisabled = keepPendingWhenDisabled;
    }

    public boolean isSchedulerEnabled() {
        return schedulerEnabled;
    }

    public void setSchedulerEnabled(boolean schedulerEnabled) {
        this.schedulerEnabled = schedulerEnabled;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public long getRetryBaseDelaySeconds() {
        return retryBaseDelaySeconds;
    }

    public void setRetryBaseDelaySeconds(long retryBaseDelaySeconds) {
        this.retryBaseDelaySeconds = retryBaseDelaySeconds;
    }

    public long getRetryMaxDelaySeconds() {
        return retryMaxDelaySeconds;
    }

    public void setRetryMaxDelaySeconds(long retryMaxDelaySeconds) {
        this.retryMaxDelaySeconds = retryMaxDelaySeconds;
    }

    public long getRetryPollIntervalMs() {
        return retryPollIntervalMs;
    }

    public void setRetryPollIntervalMs(long retryPollIntervalMs) {
        this.retryPollIntervalMs = retryPollIntervalMs;
    }

    public int getRetryBatchSize() {
        return retryBatchSize;
    }

    public void setRetryBatchSize(int retryBatchSize) {
        this.retryBatchSize = retryBatchSize;
    }

    public long getRedemptionLinkTtlSeconds() {
        return redemptionLinkTtlSeconds;
    }

    public void setRedemptionLinkTtlSeconds(long redemptionLinkTtlSeconds) {
        this.redemptionLinkTtlSeconds = redemptionLinkTtlSeconds;
    }

    public int getMaxRedemptionFailedAttempts() {
        return maxRedemptionFailedAttempts;
    }

    public void setMaxRedemptionFailedAttempts(int maxRedemptionFailedAttempts) {
        this.maxRedemptionFailedAttempts = maxRedemptionFailedAttempts;
    }

    public int getReminderDaysBeforeEvent() {
        return reminderDaysBeforeEvent;
    }

    public void setReminderDaysBeforeEvent(int reminderDaysBeforeEvent) {
        this.reminderDaysBeforeEvent = reminderDaysBeforeEvent;
    }

    public Sender getSender() {
        return sender;
    }

    public Smtp getSmtp() {
        return smtp;
    }

    public Support getSupport() {
        return support;
    }

    public Sms getSms() {
        return sms;
    }

    public static class Sender {

        private String fromAddress = "";
        private String fromName = "Drops of Hope 2027";
        private String replyTo = "";

        public String getFromAddress() {
            return fromAddress;
        }

        public void setFromAddress(String fromAddress) {
            this.fromAddress = fromAddress;
        }

        public String getFromName() {
            return fromName;
        }

        public void setFromName(String fromName) {
            this.fromName = fromName;
        }

        public String getReplyTo() {
            return replyTo;
        }

        public void setReplyTo(String replyTo) {
            this.replyTo = replyTo;
        }
    }

    public static class Smtp {

        private String host = "smtp-relay.brevo.com";
        private int port = 587;
        private String username = "";
        private String password = "";
        private boolean auth = true;
        private boolean starttls = true;
        private boolean starttlsRequired = true;
        private boolean ssl = false;
        private int connectionTimeoutMs = 5000;
        private int timeoutMs = 8000;
        private int writeTimeoutMs = 8000;

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public boolean isAuth() {
            return auth;
        }

        public void setAuth(boolean auth) {
            this.auth = auth;
        }

        public boolean isStarttls() {
            return starttls;
        }

        public void setStarttls(boolean starttls) {
            this.starttls = starttls;
        }

        public boolean isStarttlsRequired() {
            return starttlsRequired;
        }

        public void setStarttlsRequired(boolean starttlsRequired) {
            this.starttlsRequired = starttlsRequired;
        }

        public boolean isSsl() {
            return ssl;
        }

        public void setSsl(boolean ssl) {
            this.ssl = ssl;
        }

        public int getConnectionTimeoutMs() {
            return connectionTimeoutMs;
        }

        public void setConnectionTimeoutMs(int connectionTimeoutMs) {
            this.connectionTimeoutMs = connectionTimeoutMs;
        }

        public int getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(int timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public int getWriteTimeoutMs() {
            return writeTimeoutMs;
        }

        public void setWriteTimeoutMs(int writeTimeoutMs) {
            this.writeTimeoutMs = writeTimeoutMs;
        }
    }

    public static class Support {

        private String email = "";
        private String phone = "";

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPhone() {
            return phone;
        }

        public void setPhone(String phone) {
            this.phone = phone;
        }
    }

    public static class Sms {

        private String provider = "notify_lk";
        private boolean enabled = false;
        private String apiUrl = "";
        private String apiKey = "";
        private String senderId = "DROPSHOPE";
        @Min(1)
        private int timeoutSeconds = 10;
        private final NotifyLk notifyLk = new NotifyLk();

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getApiUrl() {
            return apiUrl;
        }

        public void setApiUrl(String apiUrl) {
            this.apiUrl = apiUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getSenderId() {
            return senderId;
        }

        public void setSenderId(String senderId) {
            this.senderId = senderId;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public NotifyLk getNotifyLk() {
            return notifyLk;
        }
    }

    public static class NotifyLk {

        private String apiUrl = "https://app.notify.lk/api/v1/send";
        private String userId = "";
        private String apiKey = "";
        private String senderId = "NotifyDEMO";

        public String getApiUrl() {
            return apiUrl;
        }

        public void setApiUrl(String apiUrl) {
            this.apiUrl = apiUrl;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getSenderId() {
            return senderId;
        }

        public void setSenderId(String senderId) {
            this.senderId = senderId;
        }
    }
}
