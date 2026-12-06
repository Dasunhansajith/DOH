package lk.doh.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import lk.doh.config.NotificationProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class NotifyLkSmsProviderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private NotificationProperties buildProps(int port, boolean enabled) {
        NotificationProperties props = new NotificationProperties();
        props.getSms().setProvider("notify_lk");
        props.getSms().setEnabled(enabled);
        props.getSms().setTimeoutSeconds(5);
        props.getSms().getNotifyLk().setApiUrl("http://127.0.0.1:" + port + "/api/v1/send");
        props.getSms().getNotifyLk().setUserId("test-user-id");
        props.getSms().getNotifyLk().setApiKey("super-secret-notify-key");
        props.getSms().getNotifyLk().setSenderId("NotifyDEMO");
        return props;
    }

    private int startMockServer(
        AtomicInteger statusCode,
        AtomicReference<String> responseBody,
        AtomicReference<String> capturedMethod,
        AtomicReference<String> capturedContentType,
        AtomicReference<String> capturedQuery,
        AtomicReference<Map<String, String>> capturedFormParams
    ) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/send", exchange -> {
            capturedMethod.set(exchange.getRequestMethod());
            capturedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            capturedQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            String rawBody = new String(reqBytes, StandardCharsets.UTF_8);
            capturedFormParams.set(parseForm(rawBody));

            byte[] out = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        return server.getAddress().getPort();
    }

    private Map<String, String> parseForm(String rawBody) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rawBody == null || rawBody.isBlank()) {
            return result;
        }
        for (String pair : rawBody.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String val = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            result.put(key, val);
        }
        return result;
    }

    @Test
    void checksConfigurationAndNormalizesSriLankanPhoneNumbersWithoutPlusPrefix() {
        NotificationProperties disabled = buildProps(8089, false);
        NotifyLkSmsProvider disabledProvider = new NotifyLkSmsProvider(disabled, objectMapper);
        assertThat(disabledProvider.isConfigured()).isFalse();
        assertThat(disabledProvider.providerName()).isEqualTo("notify_lk");
        assertThat(disabledProvider.activeSenderId()).isEqualTo("NotifyDEMO");

        NotificationProperties missingKey = buildProps(8089, true);
        missingKey.getSms().getNotifyLk().setApiKey(" ");
        assertThat(new NotifyLkSmsProvider(missingKey, objectMapper).isConfigured()).isFalse();

        NotificationProperties missingUser = buildProps(8089, true);
        missingUser.getSms().getNotifyLk().setUserId("");
        assertThat(new NotifyLkSmsProvider(missingUser, objectMapper).isConfigured()).isFalse();

        NotificationProperties configured = buildProps(8089, true);
        assertThat(new NotifyLkSmsProvider(configured, objectMapper).isConfigured()).isTrue();

        assertThat(NotifyLkSmsProvider.normalizeNotifyLkPhone("0771234567")).isEqualTo("94771234567");
        assertThat(NotifyLkSmsProvider.normalizeNotifyLkPhone("+94 77-123-4567")).isEqualTo("94771234567");
        assertThat(NotifyLkSmsProvider.normalizeNotifyLkPhone("94719876543")).isEqualTo("94719876543");
        assertThat(NotifyLkSmsProvider.normalizeNotifyLkPhone("invalid")).isNull();
    }

    @Test
    void sendsOfficialNotifyLkFormPostPayloadAndParsesSuccessResponse() throws Exception {
        AtomicInteger status = new AtomicInteger(200);
        AtomicReference<String> body = new AtomicReference<>("{\"status\":\"success\",\"data\":\"Sent\"}");
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<Map<String, String>> form = new AtomicReference<>();

        int port = startMockServer(status, body, method, contentType, query, form);
        NotifyLkSmsProvider provider = new NotifyLkSmsProvider(buildProps(port, true), objectMapper);

        SmsSendResult result = provider.sendSms(
            new SmsMessage(
                "+94771234567",
                "Drops of Hope 2027: Dear Donor, slot confirmed 9:00 AM-9:30 AM. Ref: REG-ABCD1234.",
                "REG-ABCD1234"
            )
        );

        assertThat(result.providerName()).isEqualTo("notify_lk");
        assertThat(result.providerStatus()).isEqualTo("SENT");
        assertThat(result.providerMessageId()).isNotBlank();

        assertThat(method.get()).isEqualTo("POST");
        assertThat(contentType.get()).contains("application/x-www-form-urlencoded");
        // Secrets must never appear in the request URI query string
        assertThat(query.get()).isNull();

        assertThat(form.get())
            .containsEntry("user_id", "test-user-id")
            .containsEntry("api_key", "super-secret-notify-key")
            .containsEntry("sender_id", "NotifyDEMO")
            .containsEntry("to", "94771234567")
            .doesNotContainKey("type");
    }

    @Test
    void setsUnicodeTypeWhenMessageContainsNonAsciiCharacters() throws Exception {
        AtomicInteger status = new AtomicInteger(200);
        AtomicReference<String> body = new AtomicReference<>("{\"status\":\"success\",\"data\":\"Sent\"}");
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<Map<String, String>> form = new AtomicReference<>();

        int port = startMockServer(status, body, method, contentType, query, form);
        NotifyLkSmsProvider provider = new NotifyLkSmsProvider(buildProps(port, true), objectMapper);

        provider.sendSms(new SmsMessage("0712345678", "Drops of Hope 2027 — Slot 9:00 AM", "REG-1111"));

        assertThat(form.get())
            .containsEntry("to", "94712345678")
            .containsEntry("type", "unicode");
    }

    @Test
    void handlesNotifyLkJsonErrorNonRetryablyAndRedactsCredentialsAndPhoneDigits() throws Exception {
        AtomicInteger status = new AtomicInteger(200);
        AtomicReference<String> body = new AtomicReference<>(
            "{\"status\":\"error\",\"data\":\"Auth failed for test-user-id key super-secret-notify-key to 94771234567\"}"
        );
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<Map<String, String>> form = new AtomicReference<>();

        int port = startMockServer(status, body, method, contentType, query, form);
        NotifyLkSmsProvider provider = new NotifyLkSmsProvider(buildProps(port, true), objectMapper);

        assertThatThrownBy(() -> provider.sendSms(new SmsMessage("0771234567", "Test SMS", "REG-1")))
            .isInstanceOf(SmsDeliveryException.class)
            .satisfies(ex -> {
                SmsDeliveryException deliveryEx = (SmsDeliveryException) ex;
                assertThat(deliveryEx.isRetryable()).isFalse();
                assertThat(deliveryEx.getMessage())
                    .doesNotContain("test-user-id")
                    .doesNotContain("super-secret-notify-key")
                    .doesNotContain("94771234567")
                    .doesNotContain("0771234567")
                    .contains("[REDACTED]");
            });
    }

    @Test
    void classifiesRateLimitAndServerErrorsAsRetryableAndAuthOrLengthErrorsAsNonRetryable()
        throws Exception {
        AtomicInteger status = new AtomicInteger(503);
        AtomicReference<String> body = new AtomicReference<>("{\"status\":\"error\",\"message\":\"Service unavailable\"}");
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        AtomicReference<Map<String, String>> form = new AtomicReference<>();

        int port = startMockServer(status, body, method, contentType, query, form);
        NotifyLkSmsProvider provider = new NotifyLkSmsProvider(buildProps(port, true), objectMapper);

        assertThatThrownBy(() -> provider.sendSms(new SmsMessage("0771234567", "Test", "REG-1")))
            .isInstanceOf(SmsDeliveryException.class)
            .satisfies(ex -> assertThat(((SmsDeliveryException) ex).isRetryable()).isTrue());

        status.set(429);
        assertThatThrownBy(() -> provider.sendSms(new SmsMessage("0771234567", "Test", "REG-1")))
            .isInstanceOf(SmsDeliveryException.class)
            .satisfies(ex -> assertThat(((SmsDeliveryException) ex).isRetryable()).isTrue());

        status.set(401);
        body.set("{\"status\":\"error\",\"message\":\"Unauthorized API key\"}");
        assertThatThrownBy(() -> provider.sendSms(new SmsMessage("0771234567", "Test", "REG-1")))
            .isInstanceOf(SmsDeliveryException.class)
            .satisfies(ex -> assertThat(((SmsDeliveryException) ex).isRetryable()).isFalse());

        String oversized = "A".repeat(622);
        assertThatThrownBy(() -> provider.sendSms(new SmsMessage("0771234567", oversized, "REG-1")))
            .isInstanceOf(SmsDeliveryException.class)
            .satisfies(ex -> assertThat(((SmsDeliveryException) ex).isRetryable()).isFalse());
    }
}
