package lk.doh.ticket;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only QR verification endpoint.
 * Token is sent in the POST JSON body rather than query string to keep server access logs clean.
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketVerificationController {

    private final TicketVerificationService ticketVerificationService;

    public TicketVerificationController(TicketVerificationService ticketVerificationService) {
        this.ticketVerificationService = ticketVerificationService;
    }

    @PostMapping("/verify")
    public ResponseEntity<TicketVerificationResponse> verifyTicket(
        @RequestBody(required = false) TicketVerificationRequest request
    ) {
        String rawToken = request == null ? null : request.token();
        TicketVerificationResponse response = ticketVerificationService.verifyToken(rawToken);
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(response);
    }
}

