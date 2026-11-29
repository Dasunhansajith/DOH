package lk.doh.admin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/**
 * Generates real {@code .xlsx} Excel workbooks via Apache POI with formula-injection neutralization.
 * Never logs exported donor personal information.
 */
@Service
public class DonorExcelExportService {

    public byte[] exportToXlsx(List<AdminDonorRowResult> rows) {
        try (
            XSSFWorkbook workbook = new XSSFWorkbook();
            ByteArrayOutputStream out = new ByteArrayOutputStream()
        ) {
            Sheet sheet = workbook.createSheet("Drops of Hope 2027 Donors");
            sheet.createFreezePane(0, 1);

            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle bodyStyle = createBodyStyle(workbook);

            List<String> headers = SpreadsheetCellSanitizer.EXPORT_HEADERS;
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(24);
            for (int col = 0; col < headers.size(); col++) {
                Cell cell = headerRow.createCell(col);
                cell.setCellValue(headers.get(col));
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (AdminDonorRowResult record : rows) {
                Row row = sheet.createRow(rowIdx++);
                List<String> values = SpreadsheetCellSanitizer.toExportRow(record);
                for (int col = 0; col < values.size(); col++) {
                    Cell cell = row.createCell(col);
                    cell.setCellValue(values.get(col));
                    cell.setCellStyle(bodyStyle);
                }
            }

            for (int col = 0; col < headers.size(); col++) {
                sheet.setColumnWidth(col, resolveColumnWidth(col));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate donor Excel workbook.", ex);
        }
    }

    private CellStyle createHeaderStyle(XSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        font.setFontHeightInPoints((short) 11);

        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_RED.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private CellStyle createBodyStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    private int resolveColumnWidth(int colIndex) {
        return switch (colIndex) {
            case 0, 5, 8, 12 -> 18 * 256;
            case 1, 2, 7, 11 -> 28 * 256;
            default -> 22 * 256;
        };
    }
}

