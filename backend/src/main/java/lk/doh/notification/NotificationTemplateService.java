package lk.doh.notification;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lk.doh.config.NotificationProperties;
import lk.doh.entity.DonorRegistration;
import lk.doh.entity.EventConfig;
import lk.doh.entity.NotificationJob;
import lk.doh.entity.NotificationType;
import lk.doh.entity.RegistrationStatus;
import lk.doh.entity.TimeSlot;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Renders branded Drops of Hope 2027 transactional HTML + plain-text emails.
 * Escapes all dynamic text against HTML injection and never invents unconfigured dates or venues.
 */
@Service
public class NotificationTemplateService {

    private static final ZoneId COLOMBO_ZONE = ZoneId.of("Asia/Colombo");
    private static final DateTimeFormatter DATE_FORMATTER =
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FORMATTER =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final NotificationProperties notificationProperties;

    public NotificationTemplateService(NotificationProperties notificationProperties) {
        this.notificationProperties = notificationProperties;
    }

    public NotificationTemplateContent render(
        NotificationJob job,
        String redemptionUrl,
        String previousSlotSummary
    ) {
        DonorRegistration registration = job.getDonorRegistration();
        EventConfig event = registration.getEvent();
        TimeSlot currentSlot = registration.getTimeSlot();

        String eventName = nonBlankOr(event.getEventName(), "Drops of Hope 2027");
        String donorName = nonBlankOr(registration.getFullName(), "Donor");
        String reference = formatRegistrationReference(registration);
        String eventDate = formatEventDate(event.getEventDate());
        String venue = formatVenueWithAddress(event);
        String currentSlotDisplay = formatTimeSlot(currentSlot, registration.getStatus());
        String statusDisplay = formatRegistrationStatus(registration.getStatus());

        NotificationType type = job.getNotificationType();
        int effectiveVersion = resolveEffectiveVersion(job, registration);
        boolean updatedAppointment =
            type == NotificationType.APPOINTMENT_CONFIRMED && effectiveVersion > 1;
        String subject = buildSubject(type, eventName, reference, updatedAppointment);
        String heading = buildHeading(type, updatedAppointment);
        String introParagraph = buildIntroParagraph(
            type,
            registration.getStatus(),
            previousSlotSummary,
            updatedAppointment
        );
        String pendingGuidance = buildPendingGuidance(type, registration.getStatus(), updatedAppointment);

        String htmlBody =
            buildHtmlEmail(
                eventName,
                donorName,
                reference,
                statusDisplay,
                eventDate,
                venue,
                currentSlotDisplay,
                previousSlotSummary,
                type,
                heading,
                introParagraph,
                pendingGuidance,
                redemptionUrl
            );

        String plainTextBody =
            buildPlainTextEmail(
                eventName,
                donorName,
                reference,
                statusDisplay,
                eventDate,
                venue,
                currentSlotDisplay,
                previousSlotSummary,
                type,
                heading,
                introParagraph,
                pendingGuidance,
                redemptionUrl
            );

        return new NotificationTemplateContent(subject, htmlBody, plainTextBody);
    }

    private String buildSubject(
        NotificationType type,
        String eventName,
        String reference,
        boolean updatedAppointment
    ) {
        return switch (type) {
            case REGISTRATION_CONFIRMATION ->
                eventName + " — Registration Confirmed (" + reference + ")";
            case TIME_SLOT_ASSIGNED ->
                eventName + " — Your Donation Time Slot Is Assigned (" + reference + ")";
            case TIME_SLOT_CHANGED ->
                eventName + " — Important Update: Your Donation Time Slot Changed (" + reference + ")";
            case EVENT_DETAILS_UPDATED ->
                eventName + " — Campaign Schedule & Venue Update (" + reference + ")";
            case DONATION_REMINDER ->
                eventName + " — Upcoming Blood Donation Reminder (" + reference + ")";
            case APPOINTMENT_CONFIRMED ->
                updatedAppointment
                    ? "Drops of Hope 2027 — Updated Donation Appointment Details"
                    : "Drops of Hope 2027 — Your Donation Appointment Is Confirmed";
        };
    }

    private String buildHeading(NotificationType type, boolean updatedAppointment) {
        return switch (type) {
            case REGISTRATION_CONFIRMATION -> "Thank You for Registering to Save Lives";
            case TIME_SLOT_ASSIGNED -> "Your Donation Time Slot Has Been Assigned";
            case TIME_SLOT_CHANGED -> "Your Donation Time Slot Has Changed";
            case EVENT_DETAILS_UPDATED -> "Updated Campaign Schedule & Venue Details";
            case DONATION_REMINDER -> "Friendly Reminder for Your Upcoming Donation";
            case APPOINTMENT_CONFIRMED ->
                updatedAppointment
                    ? "Your Blood Donation Appointment Details Have Changed"
                    : "Your Blood Donation Appointment Is Confirmed";
        };
    }

    private String buildIntroParagraph(
        NotificationType type,
        RegistrationStatus status,
        String previousSlotSummary,
        boolean updatedAppointment
    ) {
        return switch (type) {
            case REGISTRATION_CONFIRMATION ->
                status == RegistrationStatus.PENDING_SLOT
                    ? "Your registration for Drops of Hope 2027 (FCSC — SLIIT) has been recorded. Your appointment time slot will be assigned and shared with you once campaign time windows are finalized."
                    : "Your registration for Drops of Hope 2027 (FCSC — SLIIT) has been recorded and your donation pass is ready below.";
            case TIME_SLOT_ASSIGNED ->
                "Good news! Event organizers have assigned your blood donation time slot for Drops of Hope 2027.";
            case TIME_SLOT_CHANGED ->
                previousSlotSummary != null && !previousSlotSummary.isBlank()
                    ? "Please note that your assigned donation window has been updated from \""
                        + previousSlotSummary
                        + "\" to the new slot shown below."
                    : "Please note that your assigned donation time slot for Drops of Hope 2027 has been updated.";
            case EVENT_DETAILS_UPDATED ->
                "Event organizers have updated the official schedule or venue details for Drops of Hope 2027. Please review the latest confirmed information below.";
            case DONATION_REMINDER ->
                "Drops of Hope 2027 is approaching! Please review your registration details and access your Digital Donor QR Pass before arriving on campaign day.";
            case APPOINTMENT_CONFIRMED ->
                updatedAppointment
                    ? "Please note that your Drops of Hope 2027 (FCSC SLIIT) blood donation appointment details have changed. Please review your latest confirmed schedule below."
                    : "Thank you for registering for Drops of Hope 2027, organized by FCSC SLIIT. Your blood donation appointment has been confirmed.";
        };
    }

    private String buildPendingGuidance(
        NotificationType type,
        RegistrationStatus status,
        boolean updatedAppointment
    ) {
        if (status == RegistrationStatus.PENDING_SLOT) {
            return "Why is my time slot pending? The FCSC — SLIIT team is finalizing donor arrival windows. No extra action is needed from you right now — we will email your assigned time slot automatically as soon as scheduling opens.";
        }
        if (status == RegistrationStatus.WAITLISTED) {
            return "Your registration is currently recorded on the waitlist. We will send another notification immediately if an appointment window becomes available.";
        }
        if (type == NotificationType.DONATION_REMINDER) {
            return "Please ensure you are well-rested, hydrated, and have eaten a light meal prior to your donation window.";
        }
        if (type == NotificationType.APPOINTMENT_CONFIRMED) {
            return updatedAppointment
                ? "Please bring your existing Digital QR Ticket (no new ticket is needed) and arrive 10 minutes before your updated time slot with a valid Student ID or National ID."
                : "Please bring your Digital QR Ticket (or screenshot/PDF from registration) and arrive 10 minutes before your scheduled time slot with a valid Student ID or National ID.";
        }
        return "Please arrive a few minutes before your scheduled window and keep your QR ticket ready at check-in.";
    }

    private String buildHtmlEmail(
        String eventName,
        String donorName,
        String reference,
        String statusDisplay,
        String eventDate,
        String venue,
        String currentSlotDisplay,
        String previousSlotSummary,
        NotificationType type,
        String heading,
        String introParagraph,
        String pendingGuidance,
        String redemptionUrl
    ) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\"/>")
            .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1.0\"/>")
            .append("<title>").append(esc(eventName)).append("</title></head>")
            .append("<body style=\"margin:0;padding:0;background-color:#FAF9F7;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#171717;\">")
            .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background-color:#FAF9F7;padding:24px 12px;\">")
            .append("<tr><td align=\"center\">")
            .append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"max-width:600px;background-color:#FFFFFF;border-radius:20px;overflow:hidden;border:1px solid #EAE6E0;\">");

        // Header banner
        html.append("<tr><td style=\"background-color:#C8102E;padding:28px 32px;color:#FFFFFF;\">")
            .append("<p style=\"margin:0;font-size:11px;font-weight:700;letter-spacing:2px;text-transform:uppercase;color:#FFE4E8;\">FCSC — SLIIT BLOOD DONATION CAMPAIGN</p>")
            .append("<h1 style=\"margin:8px 0 0 0;font-size:24px;line-height:1.25;font-weight:800;color:#FFFFFF;\">")
            .append(esc(eventName))
            .append("</h1></td></tr>");

        // Main body
        html.append("<tr><td style=\"padding:32px;\">")
            .append("<p style=\"margin:0 0 12px 0;font-size:16px;font-weight:700;color:#171717;\">Dear ")
            .append(esc(donorName))
            .append(",</p>")
            .append("<h2 style=\"margin:0 0 12px 0;font-size:20px;line-height:1.3;font-weight:700;color:#171717;\">")
            .append(esc(heading))
            .append("</h2>")
            .append("<p style=\"margin:0 0 24px 0;font-size:15px;line-height:1.6;color:#444444;\">")
            .append(esc(introParagraph))
            .append("</p>");

        // Summary card
        html.append("<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"background-color:#FAF9F7;border:1px solid #E7E2DA;border-radius:14px;padding:18px 20px;margin-bottom:24px;\">");
        appendSummaryRowHtml(html, "Registration Reference", reference);
        appendSummaryRowHtml(html, "Registration Status", statusDisplay);
        appendSummaryRowHtml(html, "Event Date", eventDate);
        appendSummaryRowHtml(html, type == NotificationType.APPOINTMENT_CONFIRMED ? "Time Slot" : "Donation Time Slot", currentSlotDisplay);
        if (type == NotificationType.TIME_SLOT_CHANGED && previousSlotSummary != null && !previousSlotSummary.isBlank()) {
            appendSummaryRowHtml(html, "Previous Time Slot", previousSlotSummary);
        }
        appendSummaryRowHtml(html, "Venue", venue);
        html.append("</table>");

        // Guidance box
        html.append("<div style=\"background-color:#FFF7ED;border-left:4px solid #C8102E;border-radius:8px;padding:14px 16px;margin-bottom:24px;\">")
            .append("<p style=\"margin:0;font-size:14px;line-height:1.55;color:#292524;\">")
            .append(esc(pendingGuidance))
            .append("</p></div>");

        // QR access CTA
        if (redemptionUrl != null && !redemptionUrl.isBlank()) {
            html.append("<div style=\"background-color:#082920;border-radius:14px;padding:24px;color:#FAF9F7;margin-bottom:24px;\">")
                .append("<p style=\"margin:0 0 6px 0;font-size:11px;font-weight:700;letter-spacing:1.8px;text-transform:uppercase;color:#6EE7B7;\">SECURE DIGITAL DONOR PASS</p>")
                .append("<p style=\"margin:0 0 14px 0;font-size:15px;font-weight:700;color:#FFFFFF;\">Access Your Official QR Ticket</p>")
                .append("<p style=\"margin:0 0 18px 0;font-size:13px;line-height:1.55;color:#D1FAE5;\">For your privacy, QR passes are unlocked through an expiring one-time verification link after confirming your registered email address.</p>")
                .append("<a href=\"")
                .append(esc(redemptionUrl))
                .append("\" style=\"display:inline-block;background-color:#10B981;color:#052E23;text-decoration:none;font-size:14px;font-weight:700;padding:12px 22px;border-radius:999px;\">View &amp; Download QR Ticket</a>")
                .append("<p style=\"margin:14px 0 0 0;font-size:11px;line-height:1.5;color:#A7F3D0;\">If the button does not open automatically, copy this one-time link into your browser:<br/>")
                .append("<span style=\"word-break:break-all;color:#ECFDF5;\">")
                .append(esc(redemptionUrl))
                .append("</span></p></div>");
        }

        // Optional configured support block
        String supportHtml = buildSupportBlockHtml();
        if (!supportHtml.isEmpty()) {
            html.append(supportHtml);
        }

        html.append("</td></tr>");

        // Footer
        html.append("<tr><td style=\"background-color:#171717;padding:20px 32px;text-align:center;\">")
            .append("<p style=\"margin:0 0 4px 0;font-size:13px;font-weight:700;color:#FFFFFF;\">Every Drop Counts. Every Life Matters.</p>")
            .append("<p style=\"margin:0;font-size:11px;color:#A3A3A3;\">Sent by Drops of Hope 2027 &mdash; FCSC SLIIT. Your personal information is protected.</p>")
            .append("</td></tr>");

        html.append("</table></td></tr></table></body></html>");
        return html.toString();
    }

    private void appendSummaryRowHtml(StringBuilder html, String label, String value) {
        html.append("<tr>")
            .append("<td style=\"padding:6px 0;font-size:12px;font-weight:700;letter-spacing:0.6px;text-transform:uppercase;color:#666666;width:42%;vertical-align:top;\">")
            .append(esc(label))
            .append("</td>")
            .append("<td style=\"padding:6px 0;font-size:14px;font-weight:600;color:#171717;vertical-align:top;\">")
            .append(esc(value))
            .append("</td>")
            .append("</tr>");
    }

    private String buildSupportBlockHtml() {
        String email = trimOrNull(notificationProperties.getSupport().getEmail());
        String phone = trimOrNull(notificationProperties.getSupport().getPhone());
        if (email == null && phone == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<p style=\"margin:0;font-size:13px;line-height:1.6;color:#666666;\"><strong>Need help?</strong> Contact the FCSC SLIIT organizing team");
        if (email != null) {
            sb.append(" at <a href=\"mailto:")
                .append(esc(email))
                .append("\" style=\"color:#C8102E;\">")
                .append(esc(email))
                .append("</a>");
        }
        if (phone != null) {
            sb.append(" or call <strong>").append(esc(phone)).append("</strong>");
        }
        sb.append(".</p>");
        return sb.toString();
    }

    private String buildPlainTextEmail(
        String eventName,
        String donorName,
        String reference,
        String statusDisplay,
        String eventDate,
        String venue,
        String currentSlotDisplay,
        String previousSlotSummary,
        NotificationType type,
        String heading,
        String introParagraph,
        String pendingGuidance,
        String redemptionUrl
    ) {
        StringBuilder text = new StringBuilder();
        text.append(eventName.toUpperCase(Locale.ENGLISH)).append("\n");
        text.append("FCSC — SLIIT Blood Donation Campaign\n")
            .append("========================================\n\n")
            .append("Dear ").append(donorName).append(",\n\n")
            .append(heading).append("\n\n")
            .append(introParagraph).append("\n\n")
            .append("Event Date:             ").append(eventDate).append("\n")
            .append("Time Slot:              ").append(currentSlotDisplay).append("\n");
        if (type == NotificationType.TIME_SLOT_CHANGED && previousSlotSummary != null && !previousSlotSummary.isBlank()) {
            text.append("Previous Time Slot:     ").append(previousSlotSummary).append("\n");
        }
        text.append("Venue:                  ").append(venue).append("\n")
            .append("Registration Reference: ").append(reference).append("\n")
            .append("Registration Status:    ").append(statusDisplay).append("\n\n")
            .append(pendingGuidance).append("\n\n");

        if (redemptionUrl != null && !redemptionUrl.isBlank()) {
            text.append("SECURE DIGITAL DONOR QR PASS\n")
                .append("Access your QR pass using this expiring one-time link (requires your registered email):\n")
                .append(redemptionUrl).append("\n\n");
        }

        String supportEmail = trimOrNull(notificationProperties.getSupport().getEmail());
        String supportPhone = trimOrNull(notificationProperties.getSupport().getPhone());
        if (supportEmail != null || supportPhone != null) {
            text.append("Support Contact: ");
            if (supportEmail != null) {
                text.append(supportEmail);
            }
            if (supportEmail != null && supportPhone != null) {
                text.append(" | ");
            }
            if (supportPhone != null) {
                text.append(supportPhone);
            }
            text.append("\n\n");
        }

        text.append("Every Drop Counts. Every Life Matters.\n")
            .append("Your personal information is protected.\n");
        return text.toString();
    }

    public String renderAppointmentSms(DonorRegistration registration) {
        return renderAppointmentSms(registration, registration.getAppointmentVersion());
    }

    public String renderAppointmentSms(DonorRegistration registration, Integer appointmentVersion) {
        EventConfig event = registration.getEvent();
        TimeSlot slot = registration.getTimeSlot();
        String donorName = nonBlankOr(registration.getFullName(), "Donor");
        String dateText =
            event.getEventDate() == null
                ? "TBA"
                : DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(event.getEventDate());
        String slotText = formatConciseSmsSlot(slot);
        String venue = nonBlankOr(event.getVenue(), "SLIIT Campus");
        String reference = formatRegistrationReference(registration);
        boolean isUpdate = appointmentVersion != null && appointmentVersion > 1;

        if (isUpdate) {
            return "Drops of Hope 2027: Dear "
                + donorName
                + ", your appointment details have been updated: "
                + dateText
                + ", "
                + slotText
                + " at "
                + venue
                + ". Ref: "
                + reference
                + ". Please bring your existing QR ticket. - FCSC SLIIT";
        }

        return "Drops of Hope 2027: Dear "
            + donorName
            + ", your donation appointment is confirmed for "
            + dateText
            + ", "
            + slotText
            + " at "
            + venue
            + ". Ref: "
            + reference
            + ". Please bring your QR ticket. - FCSC SLIIT";
    }

    private int resolveEffectiveVersion(NotificationJob job, DonorRegistration registration) {
        if (job.getAppointmentVersion() != null) {
            return job.getAppointmentVersion();
        }
        return registration.getAppointmentVersion() == null ? 1 : registration.getAppointmentVersion();
    }

    public int calculateSmsSegments(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        boolean gsm7 = isGsm7Compatible(text);
        int singleLimit = gsm7 ? 160 : 70;
        int multiLimit = gsm7 ? 153 : 67;
        int len = text.length();
        if (len <= singleLimit) {
            return 1;
        }
        return (int) Math.ceil((double) len / multiLimit);
    }

    private String formatConciseSmsSlot(TimeSlot slot) {
        if (slot == null) {
            return "TBA";
        }
        String start = TIME_FORMATTER.format(slot.getStartTime().atZone(COLOMBO_ZONE));
        String end = TIME_FORMATTER.format(slot.getEndTime().atZone(COLOMBO_ZONE));
        return start + "-" + end;
    }

    private String formatVenueWithAddress(EventConfig event) {
        String venue = trimOrNull(event.getVenue());
        String address = trimOrNull(event.getVenueAddress());
        if (venue == null && address == null) {
            return "To Be Announced";
        }
        if (venue != null && address != null && !venue.equalsIgnoreCase(address)) {
            return venue + " — " + address;
        }
        return venue != null ? venue : address;
    }

    private boolean isGsm7Compatible(String text) {
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < 32 && ch != '\n' && ch != '\r') {
                return false;
            }
            if (ch > 126) {
                return false;
            }
        }
        return true;
    }

    public static String formatTimeSlot(TimeSlot slot, RegistrationStatus status) {
        if (slot == null) {
            return switch (status) {
                case PENDING_SLOT -> "Pending Assignment (will be shared later)";
                case WAITLISTED -> "Waitlisted (pending availability)";
                case CANCELLED -> "Cancelled";
                case DELETED -> "Deleted";
                default -> "Not Assigned";
            };
        }

        String start = TIME_FORMATTER.format(slot.getStartTime().atZone(COLOMBO_ZONE));
        String end = TIME_FORMATTER.format(slot.getEndTime().atZone(COLOMBO_ZONE));
        String range = start + " – " + end + " (IST)";
        if (slot.getSlotLabel() != null && !slot.getSlotLabel().isBlank()) {
            return slot.getSlotLabel() + " (" + range + ")";
        }
        return range;
    }

    private String formatEventDate(LocalDate eventDate) {
        return eventDate == null ? "To Be Announced" : DATE_FORMATTER.format(eventDate);
    }

    private String formatRegistrationReference(DonorRegistration registration) {
        String compact = registration.getId().toString().replace("-", "").toUpperCase(Locale.ROOT);
        return "REG-" + compact.substring(0, 8);
    }

    private String formatRegistrationStatus(RegistrationStatus status) {
        return switch (status) {
            case CONFIRMED -> "Confirmed";
            case PENDING_SLOT -> "Pending Time Slot (PENDING_SLOT)";
            case WAITLISTED -> "Waitlisted";
            case CANCELLED -> "Cancelled";
            case CHECKED_IN -> "Checked In";
            case DELETED -> "Deleted";
        };
    }

    private String nonBlankOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String esc(String raw) {
        return HtmlUtils.htmlEscape(raw == null ? "" : raw);
    }
}
