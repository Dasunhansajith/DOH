package lk.doh.ticket;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rate-limited one-time QR ticket redemption endpoint requiring recipient email verification.
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketRedemptionController {

    private final QrTicketRedemptionService redemptionService;

    public TicketRedemptionController(QrTicketRedemptionService redemptionService) {
        this.redemptionService = redemptionService;
    }

    @PostMapping("/redeem")
    public ResponseEntity<TicketRedemptionResponse> redeemTicket(
        @RequestBody(required = false) TicketRedemptionRequest request
    ) {
        String code = request == null ? null : request.code();
        String email = request == null ? null : request.email();
        TicketRedemptionResponse response = redemptionService.redeemTicket(code, email);

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(response);
    }
}

