package lk.doh.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for QR ticket token generation and rendering.
 */
@Validated
@ConfigurationProperties(prefix = "app.ticket")
public class TicketProperties {

    @NotBlank
    private String publicBaseUrl = "http://localhost:5173";

    @Min(160)
    private int qrSizePx = 280;

    @Min(32)
    private int tokenByteLength = 32;

    @Min(1)
    private int verifyRateLimitMaxRequests = 30;

    @Min(1)
    private int verifyRateLimitWindowSeconds = 60;

    @Min(1)
    private int redeemRateLimitMaxRequests = 15;

    @Min(1)
    private int redeemRateLimitWindowSeconds = 60;

    public String getPublicBaseUrl() {
        return publicBaseUrl;
    }

    public void setPublicBaseUrl(String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    public int getQrSizePx() {
        return qrSizePx;
    }

    public void setQrSizePx(int qrSizePx) {
        this.qrSizePx = qrSizePx;
    }

    public int getTokenByteLength() {
        return tokenByteLength;
    }

    public void setTokenByteLength(int tokenByteLength) {
        this.tokenByteLength = tokenByteLength;
    }

    public int getVerifyRateLimitMaxRequests() {
        return verifyRateLimitMaxRequests;
    }

    public void setVerifyRateLimitMaxRequests(int verifyRateLimitMaxRequests) {
        this.verifyRateLimitMaxRequests = verifyRateLimitMaxRequests;
    }

    public int getVerifyRateLimitWindowSeconds() {
        return verifyRateLimitWindowSeconds;
    }

    public void setVerifyRateLimitWindowSeconds(int verifyRateLimitWindowSeconds) {
        this.verifyRateLimitWindowSeconds = verifyRateLimitWindowSeconds;
    }

    public int getRedeemRateLimitMaxRequests() {
        return redeemRateLimitMaxRequests;
    }

    public void setRedeemRateLimitMaxRequests(int redeemRateLimitMaxRequests) {
        this.redeemRateLimitMaxRequests = redeemRateLimitMaxRequests;
    }

    public int getRedeemRateLimitWindowSeconds() {
        return redeemRateLimitWindowSeconds;
    }

    public void setRedeemRateLimitWindowSeconds(int redeemRateLimitWindowSeconds) {
        this.redeemRateLimitWindowSeconds = redeemRateLimitWindowSeconds;
    }
}

