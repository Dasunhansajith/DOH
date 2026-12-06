package lk.doh.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import lk.doh.config.NotificationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Environment-configured HTTP SMS gateway provider supporting clean retry classification and
 * zero credential/phone logging.
 */
@Component
@ConditionalOnProperty(prefix = "app.notification.sms", name = "provider", havingValue = "http", matchIfMissing = true)
public class ConfigurableHttpSmsProvider implements TransactionalSmsProvider {

    private final NotificationProperties notificationProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public ConfigurableHttpSmsProvider(
        NotificationProperties notificationProperties,
        ObjectMapper objectMapper
    ) {
        this.notificationProperties = notificationProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    @Override
    public String providerName() {
        String configured = notificationProperties.getSms().getProvider();
        return configured == null || configured.isBlank() ? "http" : configured.trim().toLowerCase();
    }

    @Override
    public String activeSenderId() {
        String configured = notificationProperties.getSms().getSenderId();
        return isNotBlank(configured) ? configured.trim() : null;
    }

    @Override
    public boolean isConfigured() {
        NotificationProperties.Sms sms = notificationProperties.getSms();
        return sms.isEnabled()
            && isNotBlank(sms.getApiUrl())
            && isNotBlank(sms.getApiKey())
            && isNotBlank(sms.getSenderId());
    }

    @Override
    public SmsSendResult sendSms(SmsMessage message) throws SmsDeliveryException {
        if (!isConfigured()) {
            throw new SmsDeliveryException(
                "SMS delivery is disabled or gateway credentials are not configured.",
                false
            );
        }

        NotificationProperties.Sms sms = notificationProperties.getSms();
        URI endpoint;
        try {
            endpoint = URI.create(sms.getApiUrl().trim());
        } catch (IllegalArgumentException ex) {
            throw new SmsDeliveryException("Configured SMS_API_URL is invalid.", false);
        }

        String normalizedPhone = normalizeSriLankanE164(message.toPhoneNumber());
        if (normalizedPhone == null) {
            throw new SmsDeliveryException("Donor phone number is invalid or missing.", false);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", normalizedPhone);
        payload.put("senderId", sms.getSenderId().trim());
        payload.put("message", message.text());
        payload.put("reference", message.reference());

        String requestBody;
        try {
            requestBody = objectMapper.writeValueAsString(payload);
        } catch (IOException ex) {
            throw new SmsDeliveryException("Failed serializing SMS payload.", ex, false);
        }

        HttpRequest request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(Math.max(1, sms.getTimeoutSeconds())))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Authorization", "Bearer " + sms.getApiKey().trim())
            .POST(HttpRequest.BodyPublishers.ofString(requestBody))
            .build();

        try {
            HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                String messageId = extractField(response.body(), "messageId", "id");
                String providerStatus = extractField(response.body(), "status");
                return new SmsSendResult(
                    providerName(),
                    messageId == null ? "sms-" + System.currentTimeMillis() : messageId,
                    providerStatus == null ? "ACCEPTED" : providerStatus
                );
            }
            boolean retryable = status == 429 || status >= 500;
            throw new SmsDeliveryException(
                "SMS gateway rejected request with HTTP " + status + ".",
                retryable
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SmsDeliveryException("SMS delivery interrupted.", ex, true);
        } catch (IOException ex) {
            throw new SmsDeliveryException(
                "Network error communicating with SMS gateway (" + ex.getClass().getSimpleName() + ").",
                ex,
                true
            );
        }
    }

    private String extractField(String body, String... keys) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            for (String key : keys) {
                JsonNode node = root.get(key);
                if (node != null && node.isValueNode() && !node.asText().isBlank()) {
                    return node.asText().trim();
                }
            }
        } catch (IOException ignored) {
            // Non-JSON response bodies still indicate HTTP acceptance.
        }
        return null;
    }

    public static String normalizeSriLankanE164(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return null;
        }
        String compact = rawPhone.replaceAll("[\\s\\-()]", "");
        if (compact.startsWith("+94") && compact.length() == 12 && compact.substring(1).chars().allMatch(Character::isDigit)) {
            return compact;
        }
        if (compact.startsWith("94") && compact.length() == 11 && compact.chars().allMatch(Character::isDigit)) {
            return "+" + compact;
        }
        if (compact.startsWith("0") && compact.length() == 10 && compact.chars().allMatch(Character::isDigit)) {
            return "+94" + compact.substring(1);
        }
        if (compact.startsWith("+") && compact.length() >= 10 && compact.substring(1).chars().allMatch(Character::isDigit)) {
            return compact;
        }
        return null;
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
