package lk.doh.admin;

import jakarta.validation.Valid;
import java.util.UUID;
import lk.doh.entity.CheckInMethod;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected organizer APIs for QR scanner verification, explicit donor arrival check-in, and
 * paginated check-in history.
 */
@RestController
@RequestMapping("/api/admin/check-ins")
@PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN', 'CHECK_IN_STAFF')")
public class AdminCheckInController {

    private final AdminCheckInService checkInService;

    public AdminCheckInController(AdminCheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping("/verify")
    public ResponseEntity<AdminTicketScanVerifyResponse> verifyTicketForCheckIn(
        @Valid @RequestBody AdminTicketScanVerifyRequest request
    ) {
        return noStore(checkInService.verifyForAdmin(request.qrValue()));
    }

    @PostMapping("/confirm")
    public ResponseEntity<AdminCheckInConfirmResponse> confirmCheckIn(
        @Valid @RequestBody AdminCheckInConfirmRequest request
    ) {
        return noStore(checkInService.confirmCheckIn(request));
    }

    @GetMapping
    public ResponseEntity<AdminCheckInHistoryResponse> listCheckIns(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) UUID slotId,
        @RequestParam(required = false) String staff,
        @RequestParam(required = false) CheckInMethod method,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "15") int size
    ) {
        return noStore(checkInService.getCheckInHistory(search, slotId, staff, method, page, size));
    }

    private <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(body);
    }
}
