package lk.doh.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lk.doh.admin.GoogleSheetsClient.RowUpdate;
import lk.doh.config.GoogleSheetsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Synchronizes authorized donor exports into a designated organizer Google Spreadsheet
 * using {@code Registration Reference} keys to prevent duplicate rows across repeat exports.
 */
@Service
public class GoogleSheetsExportService {

    private static final Logger log = LoggerFactory.getLogger(GoogleSheetsExportService.class);
    private static final Pattern SPREADSHEET_URL_PATTERN =
        Pattern.compile("/spreadsheets/d/([a-zA-Z0-9-_]+)");
    private static final Pattern VALID_SPREADSHEET_ID_PATTERN =
        Pattern.compile("^[a-zA-Z0-9-_]{8,}$");

    private final GoogleSheetsProperties properties;
    private final GoogleSheetsClient googleSheetsClient;
    private final AdminDonorManagementService donorManagementService;
    private final ReentrantLock exportLock = new ReentrantLock();

    public GoogleSheetsExportService(
        GoogleSheetsProperties properties,
        GoogleSheetsClient googleSheetsClient,
        AdminDonorManagementService donorManagementService
    ) {
        this.properties = properties;
        this.googleSheetsClient = googleSheetsClient;
        this.donorManagementService = donorManagementService;
    }

    public GoogleSheetsStatusResponse getStatus() {
        boolean enabled = properties.isEnabled();
        String spreadsheetId = resolveSpreadsheetId(properties.getSpreadsheetId());
        boolean spreadsheetConfigured = spreadsheetId != null;
        boolean credentialsConfigured = googleSheetsClient.areCredentialsConfigured();
        boolean configured = enabled && spreadsheetConfigured && credentialsConfigured;

        String message;
        if (!enabled) {
            message = "Google Sheets export is disabled by server configuration.";
        } else if (!spreadsheetConfigured || !credentialsConfigured) {
            message =
                "Google Sheets export requires GOOGLE_SHEETS_SPREADSHEET_ID and GOOGLE_SERVICE_ACCOUNT_JSON (raw JSON, GOOGLE_SERVICE_ACCOUNT_JSON_PATH, or GOOGLE_SERVICE_ACCOUNT_JSON_BASE64) on the backend.";
        } else {
            message =
                "Ready to sync matching donor records to worksheet \""
                    + properties.getWorksheetName()
                    + "\".";
        }

        return new GoogleSheetsStatusResponse(
            enabled,
            configured,
            spreadsheetConfigured,
            credentialsConfigured,
            properties.getWorksheetName(),
            message
        );
    }

    public GoogleSheetsExportResponse exportMatchingDonors(AdminDonorFilter filter) {
        GoogleSheetsStatusResponse status = getStatus();
        if (!status.configured()) {
            throw new GoogleSheetsExportException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "GOOGLE_SHEETS_NOT_CONFIGURED",
                status.message()
            );
        }

        if (!exportLock.tryLock()) {
            throw new GoogleSheetsExportException(
                HttpStatus.CONFLICT,
                "GOOGLE_SHEETS_EXPORT_IN_PROGRESS",
                "A Google Sheets export is already running. Please wait for it to finish."
            );
        }

        try {
            return executeExport(filter);
        } finally {
            exportLock.unlock();
        }
    }

    private GoogleSheetsExportResponse executeExport(AdminDonorFilter filter) {
        String spreadsheetId = resolveSpreadsheetId(properties.getSpreadsheetId());
        if (spreadsheetId == null) {
            throw new GoogleSheetsExportException(
                HttpStatus.BAD_REQUEST,
                "GOOGLE_SHEETS_INVALID_SPREADSHEET_ID",
                "Configured GOOGLE_SHEETS_SPREADSHEET_ID is invalid."
            );
        }
        String worksheetName = properties.getWorksheetName().trim();

        List<AdminDonorRowResult> matchingDonors =
            donorManagementService.findAllMatchingForExport(filter);
        List<List<Object>> existingValues = googleSheetsClient.readOrInitializeWorksheet(
            spreadsheetId,
            worksheetName
        );

        List<RowUpdate> updates = new ArrayList<>();
        List<List<Object>> appends = new ArrayList<>();

        List<Object> expectedHeaderObjects = new ArrayList<>(SpreadsheetCellSanitizer.EXPORT_HEADERS);
        boolean headerMatches =
            !existingValues.isEmpty() && rowsEqual(existingValues.get(0), expectedHeaderObjects);

        if (existingValues.isEmpty()) {
            appends.add(expectedHeaderObjects);
        } else if (!headerMatches) {
            updates.add(new RowUpdate(1, expectedHeaderObjects));
        }

        Map<String, Integer> referenceToRowNumber = new LinkedHashMap<>();
        for (int i = 1; i < existingValues.size(); i++) {
            List<Object> row = existingValues.get(i);
            if (row == null || row.isEmpty()) {
                continue;
            }
            String refCell = String.valueOf(row.get(0)).trim();
            if (!refCell.isEmpty()) {
                // 1-based sheet row number is index + 1
                referenceToRowNumber.putIfAbsent(refCell, i + 1);
            }
        }

        int insertedCount = 0;
        int updatedCount = 0;

        for (AdminDonorRowResult donorRow : matchingDonors) {
            List<String> sanitizedValues = SpreadsheetCellSanitizer.toExportRow(donorRow);
            List<Object> objectRow = new ArrayList<>(sanitizedValues);
            String referenceKey = sanitizedValues.get(0);

            Integer existingRowNum = referenceToRowNumber.get(referenceKey);
            if (existingRowNum != null) {
                updates.add(new RowUpdate(existingRowNum, objectRow));
                updatedCount++;
            } else {
                appends.add(objectRow);
                insertedCount++;
            }
        }

        if (!updates.isEmpty() || !appends.isEmpty()) {
            googleSheetsClient.upsertRows(spreadsheetId, worksheetName, updates, appends);
        }

        Instant syncedAt = Instant.now();
        log.info(
            "Completed Google Sheets donor export exported={} inserted={} updated={} worksheet={}",
            matchingDonors.size(),
            insertedCount,
            updatedCount,
            worksheetName
        );

        String resultMessage =
            matchingDonors.isEmpty()
                ? "No matching donors to export for the current filters."
                : String.format(
                    "Synced %d donor record(s) to \"%s\" (%d added, %d updated).",
                    matchingDonors.size(),
                    worksheetName,
                    insertedCount,
                    updatedCount
                );

        return new GoogleSheetsExportResponse(
            matchingDonors.size(),
            insertedCount,
            updatedCount,
            worksheetName,
            syncedAt,
            resultMessage
        );
    }

    static String resolveSpreadsheetId(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }
        String trimmed = rawValue.trim();
        Matcher urlMatcher = SPREADSHEET_URL_PATTERN.matcher(trimmed);
        if (urlMatcher.find()) {
            trimmed = urlMatcher.group(1);
        }
        return VALID_SPREADSHEET_ID_PATTERN.matcher(trimmed).matches() ? trimmed : null;
    }

    private boolean rowsEqual(List<Object> actual, List<Object> expected) {
        if (actual == null || actual.size() != expected.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!String.valueOf(actual.get(i)).equals(String.valueOf(expected.get(i)))) {
                return false;
            }
        }
        return true;
    }
}
