package lk.doh.admin;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lk.doh.admin.AdminDonorDetailResponse;
import lk.doh.admin.AdminDonorDetailResponse.SlotAuditEntry;
import lk.doh.entity.RegistrationStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected Donor Management listing, detail view, manual slot reassignment, Excel export, and
 * Google Sheets export APIs.
 */
@RestController
@RequestMapping("/api/admin/donors")
@PreAuthorize("hasAnyRole('ADMIN', 'LEAD_ADMIN')")
public class AdminDonorManagementController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final AdminDonorManagementService donorManagementService;
    private final AdminDonorSlotReassignmentService slotReassignmentService;
    private final AdminDonorDeletionService donorDeletionService;
    private final DonorExcelExportService excelExportService;
    private final GoogleSheetsExportService googleSheetsExportService;

    public AdminDonorManagementController(
        AdminDonorManagementService donorManagementService,
        AdminDonorSlotReassignmentService slotReassignmentService,
        AdminDonorDeletionService donorDeletionService,
        DonorExcelExportService excelExportService,
        GoogleSheetsExportService googleSheetsExportService
    ) {
        this.donorManagementService = donorManagementService;
        this.slotReassignmentService = slotReassignmentService;
        this.donorDeletionService = donorDeletionService;
        this.excelExportService = excelExportService;
        this.googleSheetsExportService = googleSheetsExportService;
    }

    @GetMapping
    public ResponseEntity<AdminDonorListResponse> listDonors(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) RegistrationStatus registrationStatus,
        @RequestParam(required = false) String slotStatus,
        @RequestParam(required = false) String checkInStatus,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "15") int size
    ) {
        AdminDonorFilter filter = AdminDonorFilter.normalize(
            search,
            registrationStatus,
            slotStatus,
            checkInStatus
        );
        return noStoreOk(donorManagementService.listDonors(filter, page, size));
    }

    @GetMapping("/{registrationId}")
    public ResponseEntity<AdminDonorDetailResponse> getDonorDetail(
        @PathVariable UUID registrationId
    ) {
        return noStoreOk(donorManagementService.getDonorDetails(registrationId));
    }

    @PatchMapping("/{registrationId}/time-slot")
    public ResponseEntity<ReassignDonorSlotResponse> reassignDonorSlot(
        @PathVariable UUID registrationId,
        @Valid @RequestBody ReassignDonorSlotRequest request
    ) {
        return noStoreOk(slotReassignmentService.reassignDonorSlot(registrationId, request));
    }

    @GetMapping("/{registrationId}/slot-history")
    public ResponseEntity<List<SlotAuditEntry>> getDonorSlotHistory(
        @PathVariable UUID registrationId
    ) {
        return noStoreOk(slotReassignmentService.getAuditHistoryForDonor(registrationId));
    }

    @DeleteMapping("/{registrationId}")
    public ResponseEntity<AdminDeleteDonorResponse> deleteDonorRegistration(
        @PathVariable UUID registrationId,
        @Valid @RequestBody AdminDeleteDonorRequest request
    ) {
        return noStoreOk(donorDeletionService.deleteDonorRegistration(registrationId, request));
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) RegistrationStatus registrationStatus,
        @RequestParam(required = false) String slotStatus,
        @RequestParam(required = false) String checkInStatus
    ) {
        AdminDonorFilter filter = AdminDonorFilter.normalize(
            search,
            registrationStatus,
            slotStatus,
            checkInStatus
        );
        List<AdminDonorRowResult> rows = donorManagementService.findAllMatchingForExport(filter);
        byte[] workbookBytes = excelExportService.exportToXlsx(rows);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(
            ContentDisposition.attachment()
                .filename("drops-of-hope-2027-donors.xlsx")
                .build()
        );
        headers.setCacheControl(CacheControl.noStore().mustRevalidate());
        headers.setPragma("no-cache");
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Referrer-Policy", "no-referrer");

        return ResponseEntity.ok().headers(headers).body(workbookBytes);
    }

    @GetMapping("/export/google-sheets/status")
    public ResponseEntity<GoogleSheetsStatusResponse> googleSheetsStatus() {
        return noStoreOk(googleSheetsExportService.getStatus());
    }

    @PostMapping("/export/google-sheets")
    public ResponseEntity<GoogleSheetsExportResponse> exportGoogleSheets(
        @RequestBody(required = false) AdminDonorFilter requestFilter
    ) {
        AdminDonorFilter normalized =
            requestFilter == null
                ? new AdminDonorFilter(null, null, null, null)
                : AdminDonorFilter.normalize(
                    requestFilter.search(),
                    requestFilter.registrationStatus(),
                    requestFilter.slotStatus(),
                    requestFilter.checkInStatus()
                );
        return noStoreOk(googleSheetsExportService.exportMatchingDonors(normalized));
    }

    private <T> ResponseEntity<T> noStoreOk(T body) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().mustRevalidate())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .header("X-Content-Type-Options", "nosniff")
            .header("Referrer-Policy", "no-referrer")
            .body(body);
    }
}
