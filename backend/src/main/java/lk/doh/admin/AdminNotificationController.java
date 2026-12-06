package lk.doh.admin;

import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import lk.doh.entity.NotificationChannel;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected admin APIs for independent Send Email and Send SMS appointment notifications,
 * pre-dispatch previewing, delivery history, and explicit delivery confirmation receipts.
 */
@RestController
@RequestMapping("/api/admin/notifications")
@PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN')")
public class AdminNotificationController {

    private final AdminNotificationService notificationService;

    public AdminNotificationController(AdminNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/providers/status")
    public ResponseEntity<AdminNotificationProviderStatusResponse> getProviderStatus() {
        return noStore(notificationService.getProviderStatus());
    }

    @PostMapping("/preview")
    public ResponseEntity<AdminNotificationPreviewResponse> preview(
        @Valid @RequestBody AdminNotificationPreviewRequest request
    ) {
        return noStore(notificationService.previewNotification(request));
    }

    @PostMapping("/send")
    public ResponseEntity<AdminNotificationSendResponse> send(
        @Valid @RequestBody AdminNotificationSendRequest request
    ) {
        return noStore(notificationService.sendNotification(request));
    }

    @GetMapping("/history")
    public ResponseEntity<AdminNotificationHistoryResponse> history(
        @RequestParam(required = false) NotificationChannel channel
    ) {
        return noStore(notificationService.getHistory(channel));
    }

    @PostMapping("/{jobId}/confirm-delivery")
    public ResponseEntity<Map<String, Object>> confirmDelivery(
        @PathVariable UUID jobId,
        @RequestParam(required = false) String providerStatus
    ) {
        boolean updated = notificationService.confirmDeliveryReceipt(jobId, providerStatus);
        return noStore(Map.of("jobId", jobId, "delivered", updated));
    }

    private <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header("Pragma", "no-cache")
            .body(body);
    }
}
