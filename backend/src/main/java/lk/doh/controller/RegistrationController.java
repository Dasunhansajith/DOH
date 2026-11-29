package lk.doh.controller;

import jakarta.validation.Valid;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.dto.DonorRegistrationResponse;
import lk.doh.service.RegistrationService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/registrations")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    public ResponseEntity<DonorRegistrationResponse> register(
        @Valid @RequestBody DonorRegistrationRequest request
    ) {
        DonorRegistrationResponse response = registrationService.registerDonor(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .body(response);
    }
}

