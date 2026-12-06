package lk.doh.admin;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lk.doh.admin.AdminTimeSlotOverviewResponse.TimeSlotView;
import lk.doh.entity.RegistrationStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected admin APIs for configuring event dates/venues, generating 30-minute donation slots,
 * confirming schedules, adjusting slot capacities, inspecting slot rosters, and executing
 * explicit batch allocations for pending and waitlisted donors.
 */
@RestController
@RequestMapping("/api/admin/slots")
@PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN')")
public class AdminTimeSlotController {

    private final AdminTimeSlotService timeSlotService;

    public AdminTimeSlotController(AdminTimeSlotService timeSlotService) {
        this.timeSlotService = timeSlotService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AdminTimeSlotOverviewResponse> getOverview() {
        return noStore(timeSlotService.getOverview());
    }

    @GetMapping("/config/date-change-impact")
    public ResponseEntity<EventDateChangeImpactResponse> previewDateChangeImpact(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate newDate
    ) {
        return noStore(timeSlotService.previewDateChangeImpact(newDate));
    }

    @PutMapping("/config/draft")
    public ResponseEntity<AdminTimeSlotOverviewResponse> saveDraft(
        @Valid @RequestBody AdminSlotEventConfigRequest request
    ) {
        return noStore(timeSlotService.saveDraft(request));
    }

    @PostMapping("/generate")
    public ResponseEntity<AdminTimeSlotOverviewResponse> generateSlots() {
        return noStore(timeSlotService.generateTimeSlots());
    }

    @PostMapping("/confirm")
    public ResponseEntity<AdminTimeSlotOverviewResponse> confirmSchedule() {
        return noStore(timeSlotService.confirmEventSchedule());
    }

    @PatchMapping("/{slotId}/capacity")
    public ResponseEntity<TimeSlotView> updateSlotCapacity(
        @PathVariable UUID slotId,
        @Valid @RequestBody UpdateSlotCapacityRequest request
    ) {
        return noStore(timeSlotService.updateSlotCapacity(slotId, request));
    }

    @GetMapping("/{slotId}/donors")
    public ResponseEntity<List<SlotAssignedDonorResponse>> getSlotDonors(@PathVariable UUID slotId) {
        return noStore(timeSlotService.getDonorsForSlot(slotId));
    }

    @GetMapping("/allocations/pending/preview")
    public ResponseEntity<AllocationPreviewResponse> previewPendingAllocation() {
        return noStore(timeSlotService.previewAllocation(RegistrationStatus.PENDING_SLOT));
    }

    @PostMapping("/allocations/pending/confirm")
    public ResponseEntity<AllocationExecutionResponse> executePendingAllocation() {
        return noStore(timeSlotService.executeAllocation(RegistrationStatus.PENDING_SLOT));
    }

    @GetMapping("/allocations/waitlist/preview")
    public ResponseEntity<AllocationPreviewResponse> previewWaitlistAllocation() {
        return noStore(timeSlotService.previewAllocation(RegistrationStatus.WAITLISTED));
    }

    @PostMapping("/allocations/waitlist/confirm")
    public ResponseEntity<AllocationExecutionResponse> executeWaitlistAllocation() {
        return noStore(timeSlotService.executeAllocation(RegistrationStatus.WAITLISTED));
    }

    private <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header("Pragma", "no-cache")
            .body(body);
    }
}
