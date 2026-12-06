package lk.doh.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lk.doh.config.NotificationProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/**
 * Notify.lk REST API v1 SMS provider implementation.
 *
 * <p>Uses {@code POST https://app.notify.lk/api/v1/send} with {@code application/x-www-form-urlencoded}
 * body parameters ({@code user_id}, {@code api_key}, {@code sender_id}, {@code to}, {@code message},
 * and optional {@code type=unicode}) so credentials never appear in URL query strings, HTTP logs,
 * exception messages, or database audit fields.
 */
@Component
@ConditionalOnExpression(
    "'${app.notification.sms.provider:notify_lk}'.trim().equalsIgnoreCase('notify_lk') "
        + "|| '${app.notification.sms.provider:notify_lk}'.trim().equalsIgnoreCase('notifylk') "
        + "|| '${app.notification.sms.provider:notify_lk}'.trim().equalsIgnoreCase('notify.lk')"
)
public class NotifyLkSmsProvider implements TransactionalSmsProvider {

    public static final String PROVIDER_NAME = "notify_lk";
    private static final int MAX_MESSAGE_CHARS = 621;
    private static final Pattern LONG_DIGIT_SEQUENCE = Pattern.compile("\\b\\d{7,15}\\b");

    private final NotificationProperties notificationProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public NotifyLkSmsProvider(
        NotificationProperties notificationProperties,
        ObjectMapper objectMapper
    ) {
        this(
            notificationProperties,
            objectMapper,
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        );
    }

    NotifyLkSmsProvider(
        NotificationProperties notificationProperties,
        ObjectMapper objectMapper,
        HttpClient httpClient
    ) {
        this.notificationProperties = notificationProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Override
    public String providerName() {
        return PROVIDER_NAME;
    }

    @Override
    public String activeSenderId() {
        String configured = notificationProperties.getSms().getNotifyLk().getSenderId();
        return isNotBlank(configured) ? configured.trim() : null;
    }

    @Override
    public boolean isConfigured() {
        NotificationProperties.Sms sms = notificationProperties.getSms();
        NotificationProperties.NotifyLk notifyLk = sms.getNotifyLk();
        return sms.isEnabled()
            && isNotBlank(notifyLk.getApiUrl())
            && isNotBlank(notifyLk.getUserId())
            && isNotBlank(notifyLk.getApiKey())
            && isNotBlank(notifyLk.getSenderId());
    }

    @Override
    public SmsSendResult sendSms(SmsMessage message) throws SmsDeliveryException {
        if (!isConfigured()) {
            throw new SmsDeliveryException(
                "Notify.lk SMS delivery is disabled or credentials are not configured.",
                false
            );
        }
        if (message == null || !isNotBlank(message.text())) {
            throw new SmsDeliveryException("SMS message body is empty.", false);
        }

        String text = message.text().trim();
        if (text.length() > MAX_MESSAGE_CHARS) {
            throw new SmsDeliveryException(
                "SMS message exceeds Notify.lk 621-character limit.",
                false
            );
        }

        NotificationProperties.Sms sms = notificationProperties.getSms();
        NotificationProperties.NotifyLk notifyLk = sms.getNotifyLk();

        URI endpoint;
        try {
            endpoint = URI.create(notifyLk.getApiUrl().trim());
        } catch (IllegalArgumentException ex) {
            throw new SmsDeliveryException("Configured NOTIFY_LK_API_URL is invalid.", false);
        }

        String recipientPhone = normalizeNotifyLkPhone(message.toPhoneNumber());
        if (recipientPhone == null) {
            throw new SmsDeliveryException("Donor phone number is invalid or missing.", false);
        }

        Map<String, String> formParams = new LinkedHashMap<>();
        formParams.put("user_id", notifyLk.getUserId().trim());
        formParams.put("api_key", notifyLk.getApiKey().trim());
        formParams.put("sender_id", notifyLk.getSenderId().trim());
        formParams.put("to", recipientPhone);
        formParams.put("message", text);
        if (containsNonAscii(text)) {
            formParams.put("type", "unicode");
        }

        String formBody = encodeFormBody(formParams);
        HttpRequest request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(Math.max(1, sms.getTimeoutSeconds())))
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
            .build();

        try {
            HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            return handleResponse(response.statusCode(), response.body(), notifyLk, recipientPhone);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SmsDeliveryException("Notify.lk SMS delivery interrupted.", ex, true);
        } catch (IOException ex) {
            throw new SmsDeliveryException(
                "Network error communicating with Notify.lk SMS gateway ("
                    + ex.getClass().getSimpleName()
                    + ").",
                ex,
                true
            );
        }
    }

    /**
     * Converts Sri Lankan or international numbers into Notify.lk API v1 format:
     * country code + subscriber digits with NO leading '+' (e.g. {@code 94771234567}).
     */
    public static String normalizeNotifyLkPhone(String rawPhone) {
        String e164 = ConfigurableHttpSmsProvider.normalizeSriLankanE164(rawPhone);
        if (e164 == null) {
            return null;
        }
        String digits = e164.startsWith("+") ? e164.substring(1) : e164;
        if (digits.isEmpty() || !digits.chars().allMatch(Character::isDigit)) {
            return null;
        }
        return digits;
    }

    private SmsSendResult handleResponse(
        int httpStatus,
        String body,
        NotificationProperties.NotifyLk notifyLk,
        String recipientPhone
    ) throws SmsDeliveryException {
        JsonNode root = parseJsonOrNull(body);
        String apiStatus = readText(root, "status");

        if (httpStatus >= 200 && httpStatus < 300) {
            if ("success".equalsIgnoreCase(apiStatus)) {
                String dataText = readText(root, "data");
                String messageId = extractMessageId(root);
                String providerStatus =
                    isNotBlank(dataText) ? dataText.toUpperCase(Locale.ROOT) : "SENT";
                if (providerStatus.length() > 60) {
                    providerStatus = "SENT";
                }
                return new SmsSendResult(
                    PROVIDER_NAME,
                    messageId != null ? messageId : "notifylk-" + System.currentTimeMillis(),
                    providerStatus
                );
            }

            if (root != null) {
                String providerError = extractErrorText(root);
                String sanitized = sanitizeError(providerError, notifyLk, recipientPhone);
                boolean retryable = isRetryableGatewayReason(sanitized);
                throw new SmsDeliveryException(
                    sanitized != null
                        ? "Notify.lk rejected SMS request: " + sanitized
                        : "Notify.lk returned an unsuccessful SMS response.",
                    retryable
                );
            }

            throw new SmsDeliveryException(
                "Notify.lk SMS gateway returned an unexpected non-JSON response.",
                true
            );
        }

        boolean retryable = httpStatus == 429 || httpStatus >= 500;
        String sanitized = sanitizeError(extractErrorText(root), notifyLk, recipientPhone);
        String errorMessage =
            sanitized != null
                ? "Notify.lk rejected request with HTTP " + httpStatus + ": " + sanitized
                : "Notify.lk rejected request with HTTP " + httpStatus + ".";
        throw new SmsDeliveryException(errorMessage, retryable);
    }

    private JsonNode parseJsonOrNull(String body) {
        if (!isNotBlank(body)) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (IOException ex) {
            return null;
        }
    }

    private String extractMessageId(JsonNode root) {
        if (root == null) {
            return null;
        }
        String directId = readText(root, "message_id", "messageId", "id");
        if (directId != null) {
            return directId;
        }
        JsonNode dataNode = root.get("data");
        if (dataNode != null && dataNode.isObject()) {
            return readText(dataNode, "message_id", "messageId", "id");
        }
        return null;
    }

    private String extractErrorText(JsonNode root) {
        if (root == null) {
            return null;
        }
        String direct = readText(root, "message", "data", "error");
        if (direct != null) {
            return direct;
        }
        JsonNode errorsNode = root.get("errors");
        if (errorsNode != null && errorsNode.isObject()) {
            var fields = errorsNode.properties().iterator();
            if (fields.hasNext()) {
                JsonNode first = fields.next().getValue();
                if (first.isArray() && !first.isEmpty()) {
                    return first.get(0).asText();
                }
                if (first.isValueNode()) {
                    return first.asText();
                }
            }
        } else if (errorsNode != null && errorsNode.isArray() && !errorsNode.isEmpty()) {
            return errorsNode.get(0).asText();
        }
        return null;
    }

    private String readText(JsonNode node, String... keys) {
        if (node == null) {
            return null;
        }
        for (String key : keys) {
            JsonNode child = node.get(key);
            if (child != null && child.isValueNode()) {
                String value = child.asText();
                if (isNotBlank(value)) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private boolean isRetryableGatewayReason(String sanitizedReason) {
        if (sanitizedReason == null) {
            return false;
        }
        String lower = sanitizedReason.toLowerCase(Locale.ROOT);
        return lower.contains("timeout")
            || lower.contains("rate")
            || lower.contains("limit exceeded")
            || lower.contains("temporarily")
            || lower.contains("try again")
            || lower.contains("unavailable")
            || lower.contains("server error");
    }

    private String sanitizeError(
        String raw,
        NotificationProperties.NotifyLk notifyLk,
        String recipientPhone
    ) {
        if (!isNotBlank(raw)) {
            return null;
        }
        String scrubbed = raw.replaceAll("[\\r\\n\\t]+", " ").trim();
        if (isNotBlank(notifyLk.getApiKey())) {
            scrubbed = scrubbed.replace(notifyLk.getApiKey().trim(), "[REDACTED]");
        }
        if (isNotBlank(notifyLk.getUserId())) {
            scrubbed = scrubbed.replace(notifyLk.getUserId().trim(), "[REDACTED]");
        }
        if (isNotBlank(recipientPhone)) {
            scrubbed = scrubbed.replace(recipientPhone, "[REDACTED]");
            scrubbed = scrubbed.replace("+" + recipientPhone, "[REDACTED]");
            if (recipientPhone.startsWith("94") && recipientPhone.length() > 2) {
                scrubbed = scrubbed.replace("0" + recipientPhone.substring(2), "[REDACTED]");
            }
        }
        scrubbed = LONG_DIGIT_SEQUENCE.matcher(scrubbed).replaceAll("[REDACTED]");
        if (scrubbed.length() > 160) {
            scrubbed = scrubbed.substring(0, 160) + "...";
        }
        return scrubbed.isEmpty() ? null : scrubbed;
    }

    private String encodeFormBody(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                .append('=')
                .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private boolean containsNonAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) > 127) {
                return true;
            }
        }
        return false;
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
