package lk.doh.admin;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import lk.doh.admin.AdminRecentRegistrationsResponse.RecentDonorItem;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.Faculty;
import lk.doh.entity.QrTicket;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.Semester;
import lk.doh.entity.TicketStatus;
import lk.doh.entity.TimeSlot;

/**
 * Shared formatting and status resolution helpers across admin overview, donor management,
 * and spreadsheet exports.
 */
public final class AdminDonorViewMapper {

    public static final ZoneId COLOMBO_ZONE = ZoneId.of("Asia/Colombo");
    public static final DateTimeFormatter IST_DATETIME_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH).withZone(COLOMBO_ZONE);
    private static final DateTimeFormatter SLOT_TIME_FORMATTER =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withZone(COLOMBO_ZONE);

    private AdminDonorViewMapper() {}

    public static String toRegistrationReference(UUID registrationId) {
        return "REG-" + registrationId.toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    public static String toTicketReference(UUID ticketId) {
        return ticketId == null
            ? null
            : "DOH-" + ticketId.toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    public static String resolveSlotAssignmentStatus(DonorRegistration reg) {
        if (reg.getStatus() == RegistrationStatus.DELETED) {
            return "DELETED";
        }
        if (reg.getStatus() == RegistrationStatus.CANCELLED) {
            return "CANCELLED";
        }
        if (reg.getTimeSlot() != null) {
            return "ASSIGNED";
        }
        if (reg.getStatus() == RegistrationStatus.WAITLISTED) {
            return "WAITLISTED";
        }
        return "PENDING";
    }

    public static String resolveCheckInStatus(DonorRegistration reg, QrTicket ticket) {
        if (reg.getStatus() == RegistrationStatus.DELETED) {
            return "DELETED";
        }
        if (reg.getStatus() == RegistrationStatus.CANCELLED) {
            return "CANCELLED";
        }
        if (
            reg.getStatus() == RegistrationStatus.CHECKED_IN
                || (ticket != null && ticket.getStatus() == TicketStatus.CHECKED_IN)
        ) {
            return "CHECKED_IN";
        }
        if (ticket == null) {
            return "NO_TICKET";
        }
        return switch (ticket.getStatus()) {
            case REVOKED -> "REVOKED";
            case EXPIRED -> "EXPIRED";
            case CHECKED_IN -> "CHECKED_IN";
            case ISSUED -> "NOT_CHECKED_IN";
        };
    }

    public static RecentDonorItem toRecentItem(DonorRegistration reg, QrTicket ticket) {
        TimeSlot slot = reg.getTimeSlot();
        return new RecentDonorItem(
            reg.getId(),
            toRegistrationReference(reg.getId()),
            reg.getFullName(),
            reg.getCreatedAt(),
            reg.getStatus(),
            resolveSlotAssignmentStatus(reg),
            slot == null ? null : slot.getSlotLabel(),
            slot == null ? null : slot.getStartTime(),
            slot == null ? null : slot.getEndTime(),
            resolveCheckInStatus(reg, ticket),
            ticket == null ? null : ticket.getCheckedInAt()
        );
    }

    public static String formatSlotDisplay(TimeSlot slot, RegistrationStatus status) {
        if (slot == null) {
            return switch (status) {
                case PENDING_SLOT -> "Pending Assignment";
                case WAITLISTED -> "Waitlisted";
                case CANCELLED -> "Cancelled";
                case DELETED -> "Deleted";
                default -> "Unassigned";
            };
        }
        String range =
            SLOT_TIME_FORMATTER.format(slot.getStartTime())
                + " - "
                + SLOT_TIME_FORMATTER.format(slot.getEndTime())
                + " (IST)";
        if (slot.getSlotLabel() != null && !slot.getSlotLabel().isBlank()) {
            return slot.getSlotLabel() + " (" + range + ")";
        }
        return range;
    }

    public static String formatBloodGroup(BloodGroup bloodGroup) {
        if (bloodGroup == null) return "";
        return switch (bloodGroup) {
            case A_POS -> "A+";
            case A_NEG -> "A-";
            case B_POS -> "B+";
            case B_NEG -> "B-";
            case AB_POS -> "AB+";
            case AB_NEG -> "AB-";
            case O_POS -> "O+";
            case O_NEG -> "O-";
            case UNKNOWN -> "Not Sure";
        };
    }

    public static String formatFaculty(Faculty faculty) {
        if (faculty == null) return "";
        return switch (faculty) {
            case FACULTY_OF_COMPUTING -> "Faculty of Computing";
            case FACULTY_OF_ENGINEERING -> "Faculty of Engineering";
            case FACULTY_OF_BUSINESS -> "SLIIT Business School";
            case FACULTY_OF_HUMANITIES_AND_SCIENCES -> "Faculty of Humanities & Sciences";
            case CAHM -> "School of Hospitality & Culinary (CAHM)";
            case OTHER -> "Other";
        };
    }

    public static String formatAcademicYear(AcademicYear year) {
        if (year == null) return "";
        return switch (year) {
            case YEAR_1 -> "Year 1";
            case YEAR_2 -> "Year 2";
            case YEAR_3 -> "Year 3";
            case YEAR_4 -> "Year 4";
        };
    }

    public static String formatSemester(Semester semester) {
        if (semester == null) return "";
        return switch (semester) {
            case SEMESTER_1 -> "Semester 1";
            case SEMESTER_2 -> "Semester 2";
        };
    }
}
