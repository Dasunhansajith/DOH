package lk.doh.ticket;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import lk.doh.config.TicketProperties;
import org.springframework.stereotype.Component;

/**
 * Renders QR code PNG images from opaque ticket verification URLs using ZXing.
 */
@Component
public class QrCodeRenderer {

    private static final String PNG_DATA_URL_PREFIX = "data:image/png;base64,";

    private final TicketProperties ticketProperties;

    public QrCodeRenderer(TicketProperties ticketProperties) {
        this.ticketProperties = ticketProperties;
    }

    /**
     * Encodes {@code payload} into a scannable PNG byte array.
     */
    public byte[] renderPngBytes(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("QR payload must not be blank.");
        }
        int sizePx = Math.max(160, ticketProperties.getQrSizePx());
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 4);

        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix bitMatrix = writer.encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints);
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);
            return outputStream.toByteArray();
        } catch (WriterException | IOException ex) {
            throw new QrTicketGenerationException("Failed to generate QR ticket image.", ex);
        }
    }

    /**
     * Encodes {@code payload} as a PNG image formatted as a Base64 data URL.
     */
    public String renderPngDataUrl(String payload) {
        byte[] pngBytes = renderPngBytes(payload);
        return PNG_DATA_URL_PREFIX + Base64.getEncoder().encodeToString(pngBytes);
    }
}

