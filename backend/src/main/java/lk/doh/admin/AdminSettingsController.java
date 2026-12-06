package lk.doh.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import lk.doh.admin.AdminSettingsOverviewResponse.StaffAccountView;
import lk.doh.security.AdminPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected Lead Admin APIs for campaign configuration, registration availability controls,
 * notification diagnostics, password security, staff role provisioning, and audit views.
 */
@RestController
@RequestMapping("/api/admin/settings")
@PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN')")
public class AdminSettingsController {

    private final AdminSettingsService settingsService;

    public AdminSettingsController(AdminSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AdminSettingsOverviewResponse> getOverview(
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(settingsService.getSettingsOverview(principal));
    }

    @PutMapping("/event")
    public ResponseEntity<AdminSettingsOverviewResponse> updateEventSettings(
        @Valid @RequestBody UpdateEventSettingsRequest request,
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(settingsService.updateEventSettings(request, principal));
    }

    @PutMapping("/registration")
    public ResponseEntity<AdminSettingsOverviewResponse> updateRegistrationSettings(
        @Valid @RequestBody UpdateRegistrationSettingsRequest request,
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(settingsService.updateRegistrationSettings(request, principal));
    }

    @PostMapping("/security/change-password")
    public ResponseEntity<Map<String, Boolean>> changePassword(
        @Valid @RequestBody AdminChangePasswordRequest request,
        @AuthenticationPrincipal AdminPrincipal principal,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        settingsService.changeOwnPassword(request, principal, httpRequest, httpResponse);
        return noStore(Map.of("passwordUpdated", true));
    }

    @PostMapping("/staff")
    public ResponseEntity<StaffAccountView> createStaffAccount(
        @Valid @RequestBody CreateStaffAccountRequest request,
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(settingsService.createStaffAccount(request, principal));
    }

    @PatchMapping("/staff/{staffId}")
    public ResponseEntity<StaffAccountView> updateStaffAccount(
        @PathVariable UUID staffId,
        @Valid @RequestBody UpdateStaffAccountRequest request,
        @AuthenticationPrincipal AdminPrincipal principal
    ) {
        return noStore(settingsService.updateStaffAccount(staffId, request, principal));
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
