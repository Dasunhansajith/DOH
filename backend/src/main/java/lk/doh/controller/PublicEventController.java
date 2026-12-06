package lk.doh.controller;

import lk.doh.dto.PublicEventResponse;
import lk.doh.service.PublicEventService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Unauthenticated, read-only public endpoint returning authoritative campaign schedule,
 * registration availability, and official organizer contact info (zero donor PII).
 */
@RestController
@RequestMapping("/api/public")
public class PublicEventController {

    private final PublicEventService publicEventService;

    public PublicEventController(PublicEventService publicEventService) {
        this.publicEventService = publicEventService;
    }

    @GetMapping("/event")
    public ResponseEntity<PublicEventResponse> getPublicEvent() {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(publicEventService.getPublicEventInfo());
    }
}
