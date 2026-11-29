package lk.doh.admin;

import java.time.Instant;

/**
 * Summary of an authorized Google Sheets donor export run.
 */
public record GoogleSheetsExportResponse(
    int exportedCount,
    int insertedCount,
    int updatedCount,
    String worksheetName,
    Instant syncedAt,
    String message
) {}

