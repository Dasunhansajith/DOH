package lk.doh.admin;

import java.util.List;

/**
 * Transport abstraction over Google Sheets API v4 operations for secure upsert exports.
 */
public interface GoogleSheetsClient {

    record RowUpdate(int oneBasedRowIndex, List<Object> values) {}

    boolean areCredentialsConfigured();

    List<List<Object>> readOrInitializeWorksheet(String spreadsheetId, String worksheetName);

    void upsertRows(
        String spreadsheetId,
        String worksheetName,
        List<RowUpdate> updates,
        List<List<Object>> appends
    );
}

