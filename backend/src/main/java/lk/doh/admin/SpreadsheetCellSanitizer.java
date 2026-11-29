package lk.doh.admin;

import java.util.List;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.QrTicket;
import lk.doh.entity.TimeSlot;

/**
 * Prevents spreadsheet formula injection across both Apache POI Excel workbooks and Google Sheets
 * and provides one canonical column schema for all matching donor exports.
 */
public final class SpreadsheetCellSanitizer {

    public static final List<String> EXPORT_HEADERS = List.of(
        "Registration Reference",
        "Donor Name",
        "Email",
        "Phone",
        "Registered At (IST)",
        "SLIIT Student",
        "IT Number",
        "Faculty",
        "Blood Group",
        "Registration Status",
        "Slot Assignment Status",
        "Assigned Time Slot",
        "QR Ticket Reference",
        "QR Ticket Status",
        "Check-in Status",
        "Checked-in At (IST)"
    );

    private SpreadsheetCellSanitizer() {}

    /**
     * Neutralizes values that could trigger formula execution when opened in Excel/Sheets
     * ({@code =}, {@code +}, {@code -}, {@code @}, leading tab/carriage-return).
     */
    public static String sanitizeCellValue(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String trimmedStart = raw.stripLeading();
        if (!trimmedStart.isEmpty()) {
            char first = trimmedStart.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + raw;
            }
        }
        if (raw.charAt(0) == '\t' || raw.charAt(0) == '\r') {
            return "'" + raw;
        }
        return raw;
    }

    public static List<String> toExportRow(AdminDonorRowResult row) {
        DonorRegistration reg = row.registration();
        QrTicket ticket = row.ticket();
        TimeSlot slot = reg.getTimeSlot();

        String registeredAtIst =
            reg.getCreatedAt() == null
                ? ""
                : AdminDonorViewMapper.IST_DATETIME_FORMATTER.format(reg.getCreatedAt());
        String checkedInAtIst =
            ticket == null || ticket.getCheckedInAt() == null
                ? ""
                : AdminDonorViewMapper.IST_DATETIME_FORMATTER.format(ticket.getCheckedInAt());

        return List.of(
            sanitizeCellValue(AdminDonorViewMapper.toRegistrationReference(reg.getId())),
            sanitizeCellValue(reg.getFullName()),
            sanitizeCellValue(reg.getEmail()),
            sanitizeCellValue(reg.getPhone()),
            sanitizeCellValue(registeredAtIst),
            reg.isSliitStudent() ? "Yes" : "No",
            sanitizeCellValue(reg.getItNumber()),
            sanitizeCellValue(AdminDonorViewMapper.formatFaculty(reg.getFaculty())),
            sanitizeCellValue(AdminDonorViewMapper.formatBloodGroup(reg.getBloodGroup())),
            sanitizeCellValue(reg.getStatus().name()),
            sanitizeCellValue(AdminDonorViewMapper.resolveSlotAssignmentStatus(reg)),
            sanitizeCellValue(AdminDonorViewMapper.formatSlotDisplay(slot, reg.getStatus())),
            sanitizeCellValue(
                ticket == null ? "" : AdminDonorViewMapper.toTicketReference(ticket.getId())
            ),
            sanitizeCellValue(ticket == null ? "NONE" : ticket.getStatus().name()),
            sanitizeCellValue(AdminDonorViewMapper.resolveCheckInStatus(reg, ticket)),
            sanitizeCellValue(checkedInAtIst)
        );
    }
}

