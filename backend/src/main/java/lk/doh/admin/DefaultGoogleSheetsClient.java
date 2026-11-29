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
        String base64 = properties.getServiceAccountJsonBase64();
        if (base64 != null && !base64.isBlank()) {
            return true;
        }
        String path = properties.getServiceAccountJsonPath();
        return path != null && !path.isBlank() && Files.isRegularFile(Path.of(path.trim()));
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

    private GoogleCredentials loadCredentials() throws IOException {
        String base64 = properties.getServiceAccountJsonBase64();
        if (base64 != null && !base64.isBlank()) {
            byte[] decoded = Base64.getDecoder().decode(base64.trim());
            try (InputStream stream = new ByteArrayInputStream(decoded)) {
                return GoogleCredentials
                    .fromStream(stream)
                    .createScoped(List.of(SheetsScopes.SPREADSHEETS));
            }
        }

        String pathStr = properties.getServiceAccountJsonPath();
        if (pathStr == null || pathStr.isBlank()) {
            throw new GoogleSheetsExportException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "GOOGLE_SHEETS_NOT_CONFIGURED",
                "Google service account credentials are not configured."
            );
        }
        Path keyPath = Path.of(pathStr.trim());
        if (!Files.isRegularFile(keyPath)) {
            throw new GoogleSheetsExportException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "GOOGLE_SHEETS_NOT_CONFIGURED",
                "Configured Google service account key file was not found."
            );
        }
        try (InputStream stream = Files.newInputStream(keyPath)) {
            return GoogleCredentials
                .fromStream(stream)
                .createScoped(List.of(SheetsScopes.SPREADSHEETS));
        } catch (IllegalArgumentException ex) {
            throw new GoogleSheetsExportException(
                HttpStatus.BAD_GATEWAY,
                "GOOGLE_SHEETS_CREDENTIALS_INVALID",
                "Google service account JSON credentials could not be parsed.",
                ex
            );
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

