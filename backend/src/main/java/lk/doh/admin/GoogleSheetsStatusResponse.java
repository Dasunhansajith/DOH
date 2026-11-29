package lk.doh.admin;

/**
 * Safe configuration status returned to the admin UI without revealing keys, paths, or spreadsheet IDs.
 */
public record GoogleSheetsStatusResponse(
    boolean enabled,
    boolean configured,
    boolean spreadsheetConfigured,
    boolean credentialsConfigured,
    String worksheetName,
    String message
) {}

