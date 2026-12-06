package lk.doh.admin;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.api.services.sheets.v4.model.AddSheetRequest;
import com.google.api.services.sheets.v4.model.BatchUpdateSpreadsheetRequest;
import com.google.api.services.sheets.v4.model.BatchUpdateValuesRequest;
import com.google.api.services.sheets.v4.model.Request;
import com.google.api.services.sheets.v4.model.Sheet;
import com.google.api.services.sheets.v4.model.SheetProperties;
import com.google.api.services.sheets.v4.model.Spreadsheet;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import lk.doh.config.GoogleSheetsProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Official Google Sheets API v4 client backed by a backend-only Service Account credential.
 * Never makes spreadsheets public and always writes values using {@code RAW} input mode.
 */
@Component
public class DefaultGoogleSheetsClient implements GoogleSheetsClient {

    private final GoogleSheetsProperties properties;

    public DefaultGoogleSheetsClient(GoogleSheetsProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean areCredentialsConfigured() {
        return isCandidateUsable(properties.getServiceAccountJson(), true)
            || hasNonBlankBase64(properties.getServiceAccountJsonBase64())
            || isCandidateUsable(properties.getServiceAccountJsonPath(), true);
    }

    @Override
    public List<List<Object>> readOrInitializeWorksheet(String spreadsheetId, String worksheetName) {
        try {
            Sheets sheets = buildSheetsService();
            Spreadsheet spreadsheet = sheets.spreadsheets().get(spreadsheetId).execute();
            boolean worksheetExists = spreadsheet
                .getSheets()
                .stream()
                .map(Sheet::getProperties)
                .map(SheetProperties::getTitle)
                .anyMatch(title -> worksheetName.equals(title));

            if (!worksheetExists) {
                AddSheetRequest addSheet = new AddSheetRequest()
                    .setProperties(new SheetProperties().setTitle(worksheetName));
                BatchUpdateSpreadsheetRequest createReq = new BatchUpdateSpreadsheetRequest()
                    .setRequests(List.of(new Request().setAddSheet(addSheet)));
                sheets.spreadsheets().batchUpdate(spreadsheetId, createReq).execute();
                return List.of();
            }

            ValueRange response = sheets
                .spreadsheets()
                .values()
                .get(spreadsheetId, formatSheetRange(worksheetName, "A:P"))
                .execute();
            return response.getValues() == null ? List.of() : response.getValues();
        } catch (GoogleJsonResponseException ex) {
            throw translateGoogleException(ex);
        } catch (IOException | GeneralSecurityException ex) {
            throw new GoogleSheetsExportException(
                HttpStatus.BAD_GATEWAY,
                "GOOGLE_SHEETS_API_ERROR",
                "Unable to communicate with Google Sheets API.",
                ex
            );
        }
    }

    @Override
    public void upsertRows(
        String spreadsheetId,
        String worksheetName,
        List<RowUpdate> updates,
        List<List<Object>> appends
    ) {
        try {
            Sheets sheets = buildSheetsService();

            if (!updates.isEmpty()) {
                List<ValueRange> ranges = new ArrayList<>(updates.size());
                for (RowUpdate update : updates) {
                    String range = formatSheetRange(
                        worksheetName,
                        "A" + update.oneBasedRowIndex() + ":P" + update.oneBasedRowIndex()
                    );
                    ranges.add(
                        new ValueRange()
                            .setRange(range)
                            .setValues(List.of(update.values()))
                    );
                }
                BatchUpdateValuesRequest batchReq = new BatchUpdateValuesRequest()
                    .setValueInputOption("RAW")
                    .setData(ranges);
                sheets.spreadsheets().values().batchUpdate(spreadsheetId, batchReq).execute();
            }

            if (!appends.isEmpty()) {
                ValueRange appendBody = new ValueRange().setValues(appends);
                sheets
                    .spreadsheets()
                    .values()
                    .append(spreadsheetId, formatSheetRange(worksheetName, "A:P"), appendBody)
                    .setValueInputOption("RAW")
                    .setInsertDataOption("INSERT_ROWS")
                    .execute();
            }
        } catch (GoogleJsonResponseException ex) {
            throw translateGoogleException(ex);
        } catch (IOException | GeneralSecurityException ex) {
            throw new GoogleSheetsExportException(
                HttpStatus.BAD_GATEWAY,
                "GOOGLE_SHEETS_API_ERROR",
                "Failed while writing donor export rows to Google Sheets.",
                ex
            );
        }
    }

    private Sheets buildSheetsService() throws IOException, GeneralSecurityException {
        GoogleCredentials credentials = loadCredentials();
        return new Sheets.Builder(
            GoogleNetHttpTransport.newTrustedTransport(),
            GsonFactory.getDefaultInstance(),
            new HttpCredentialsAdapter(credentials)
        )
            .setApplicationName(properties.getApplicationName())
            .build();
    }

    private GoogleCredentials loadCredentials() {
        byte[] jsonBytes = resolveCredentialJsonBytes();
        try {
            return parseServiceAccountCredentials(jsonBytes);
        } catch (IOException | RuntimeException primaryEx) {
            // If .properties/.env loader converted escaped \n in private_key to literal newlines,
            // retry once with literal line breaks normalized into JSON \n escapes.
            String rawText = new String(jsonBytes, StandardCharsets.UTF_8);
            if (rawText.contains("\n") || rawText.contains("\r")) {
                String normalized = rawText.replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
                try {
                    return parseServiceAccountCredentials(normalized.getBytes(StandardCharsets.UTF_8));
                } catch (IOException | RuntimeException retryEx) {
                    throw invalidCredentialsException(retryEx);
                }
            }
            throw invalidCredentialsException(primaryEx);
        }
    }

    private GoogleCredentials parseServiceAccountCredentials(byte[] jsonBytes) throws IOException {
        try (InputStream stream = new ByteArrayInputStream(jsonBytes)) {
            return GoogleCredentials
                .fromStream(stream)
                .createScoped(List.of(SheetsScopes.SPREADSHEETS));
        }
    }

    private GoogleSheetsExportException invalidCredentialsException(Throwable cause) {
        return new GoogleSheetsExportException(
            HttpStatus.BAD_GATEWAY,
            "GOOGLE_SHEETS_CREDENTIALS_INVALID",
            "Google service account JSON credentials are invalid or could not be parsed.",
            cause
        );
    }

    private byte[] resolveCredentialJsonBytes() {
        String inlineOrAny = properties.getServiceAccountJson();
        if (inlineOrAny != null && !inlineOrAny.isBlank()) {
            byte[] resolved = tryResolveFlexibleCredential(inlineOrAny);
            if (resolved != null) {
                return resolved;
            }
            throw new GoogleSheetsExportException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "GOOGLE_SHEETS_NOT_CONFIGURED",
                "Configured GOOGLE_SERVICE_ACCOUNT_JSON value is not valid inline JSON, Base64 JSON, or an existing file."
            );
        }

        String base64 = properties.getServiceAccountJsonBase64();
        if (base64 != null && !base64.isBlank()) {
            try {
                return Base64.getDecoder().decode(base64.trim());
            } catch (IllegalArgumentException ex) {
                throw new GoogleSheetsExportException(
                    HttpStatus.BAD_GATEWAY,
                    "GOOGLE_SHEETS_CREDENTIALS_INVALID",
                    "Configured GOOGLE_SERVICE_ACCOUNT_JSON_BASE64 is not valid Base64 JSON.",
                    ex
                );
            }
        }

        String pathStr = properties.getServiceAccountJsonPath();
        if (pathStr != null && !pathStr.isBlank()) {
            byte[] resolved = tryResolveFlexibleCredential(pathStr);
            if (resolved != null) {
                return resolved;
            }
            throw new GoogleSheetsExportException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "GOOGLE_SHEETS_NOT_CONFIGURED",
                "Configured Google service account key file was not found."
            );
        }

        throw new GoogleSheetsExportException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "GOOGLE_SHEETS_NOT_CONFIGURED",
            "Google service account credentials are not configured."
        );
    }

    private boolean isCandidateUsable(String rawCandidate, boolean allowFlexible) {
        if (rawCandidate == null || rawCandidate.isBlank()) {
            return false;
        }
        String unwrapped = unwrapOuterQuotesIfJson(rawCandidate.trim());
        if (unwrapped.startsWith("{")) {
            return true;
        }
        if (isExistingRegularFile(unwrapped)) {
            return true;
        }
        return allowFlexible && tryDecodeBase64Json(unwrapped) != null;
    }

    private boolean hasNonBlankBase64(String base64) {
        return base64 != null && !base64.isBlank();
    }

    private byte[] tryResolveFlexibleCredential(String rawCandidate) {
        String unwrapped = unwrapOuterQuotesIfJson(rawCandidate.trim());
        if (unwrapped.startsWith("{")) {
            return unwrapped.getBytes(StandardCharsets.UTF_8);
        }
        if (isExistingRegularFile(unwrapped)) {
            try {
                return Files.readAllBytes(Path.of(unwrapped));
            } catch (IOException ex) {
                throw new GoogleSheetsExportException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GOOGLE_SHEETS_NOT_CONFIGURED",
                    "Unable to read configured Google service account key file.",
                    ex
                );
            }
        }
        return tryDecodeBase64Json(unwrapped);
    }

    private String unwrapOuterQuotesIfJson(String trimmed) {
        if (trimmed.length() >= 2) {
            if (trimmed.startsWith("'{") && trimmed.endsWith("}'")) {
                return trimmed.substring(1, trimmed.length() - 1).trim();
            }
            if (trimmed.startsWith("\"{") && trimmed.endsWith("}\"")) {
                return trimmed.substring(1, trimmed.length() - 1).trim();
            }
        }
        return trimmed;
    }

    private boolean isExistingRegularFile(String candidatePath) {
        if (candidatePath.contains("{") || candidatePath.contains("\n") || candidatePath.contains("\r")) {
            return false;
        }
        try {
            return Files.isRegularFile(Path.of(candidatePath));
        } catch (InvalidPathException ex) {
            return false;
        }
    }

    private byte[] tryDecodeBase64Json(String candidate) {
        try {
            byte[] decoded = Base64.getDecoder().decode(candidate);
            String asText = new String(decoded, StandardCharsets.UTF_8).trim();
            return asText.startsWith("{") ? decoded : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String formatSheetRange(String worksheetName, String cellRange) {
        String escapedTitle = worksheetName.replace("'", "''");
        return "'" + escapedTitle + "'!" + cellRange;
    }

    private GoogleSheetsExportException translateGoogleException(GoogleJsonResponseException ex) {
        int status = ex.getStatusCode();
        if (status == 429) {
            return new GoogleSheetsExportException(
                HttpStatus.TOO_MANY_REQUESTS,
                "GOOGLE_SHEETS_RATE_LIMITED",
                "Google Sheets API quota limit reached. Please wait a minute and retry.",
                ex
            );
        }
        if (status == 403 || status == 401) {
            return new GoogleSheetsExportException(
                HttpStatus.BAD_GATEWAY,
                "GOOGLE_SHEETS_PERMISSION_DENIED",
                "Google service account is not authorized to edit the configured spreadsheet. Verify the spreadsheet is shared with the service account email as Editor.",
                ex
            );
        }
        if (status == 404) {
            return new GoogleSheetsExportException(
                HttpStatus.BAD_GATEWAY,
                "GOOGLE_SHEETS_SPREADSHEET_NOT_FOUND",
                "Configured Google Spreadsheet ID could not be found.",
                ex
            );
        }
        return new GoogleSheetsExportException(
            HttpStatus.BAD_GATEWAY,
            "GOOGLE_SHEETS_API_ERROR",
            "Google Sheets API returned an error (HTTP " + status + ").",
            ex
        );
    }
}
