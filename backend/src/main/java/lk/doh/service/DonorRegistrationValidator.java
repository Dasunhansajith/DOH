package lk.doh.service;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lk.doh.dto.DonorRegistrationRequest;
import lk.doh.exception.InvalidRegistrationInputException;

/**
 * Validates domain-level registration input constraints and normalizes donor inputs.
 * Never logs donor personal information.
 */
final class DonorRegistrationValidator {

    private static final ZoneId COLOMBO_ZONE = ZoneId.of("Asia/Colombo");
    private static final LocalDate MIN_VALID_DOB = LocalDate.of(1900, 1, 1);

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    // Local 10 digits (0[1-9]XXXXXXXX) or international (+94 / 94 / 0094 followed by 9 digits)
    private static final Pattern SL_LOCAL_PHONE = Pattern.compile("^0([1-9]\\d{8})$");
    private static final Pattern SL_INTL_PHONE = Pattern.compile("^(?:\\+?94|0094)([1-9]\\d{8})$");
    private static final Pattern IT_NUMBER_PATTERN = Pattern.compile("^[A-Za-z0-9/-]{4,40}$");

    private DonorRegistrationValidator() {}

    static NormalizedDonorInput validateAndNormalize(DonorRegistrationRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String fullName = collapseWhitespace(request.fullName());
        if (fullName.length() < 2 || fullName.length() > 150) {
            fieldErrors.put("fullName", "Full name must be between 2 and 150 characters.");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            fieldErrors.put("email", "Please provide a valid email address.");
        }
        String normalizedPhone = normalizeSriLankanPhone(request.phone());
        if (normalizedPhone == null) {
            fieldErrors.put(
                "phone",
                "Enter a valid Sri Lankan phone number (e.g. 0771234567 or +94771234567)."
            );
        }

        LocalDate todayColombo = LocalDate.now(COLOMBO_ZONE);
        if (request.dateOfBirth().isBefore(MIN_VALID_DOB) || !request.dateOfBirth().isBefore(todayColombo)) {
            fieldErrors.put("dateOfBirth", "Please provide a valid past date of birth.");
        }

        String normalizedItNumber = null;
        if (Boolean.TRUE.equals(request.isSliitStudent())) {
            String rawIt = request.itNumber() == null ? "" : request.itNumber().trim().toUpperCase(Locale.ROOT);
            if (rawIt.isEmpty()) {
                fieldErrors.put("itNumber", "IT Number / Student ID is required for SLIIT students.");
            } else if (!IT_NUMBER_PATTERN.matcher(rawIt).matches()) {
                fieldErrors.put("itNumber", "Enter a valid SLIIT Student ID (e.g. IT23123456).");
            } else {
                normalizedItNumber = rawIt;
            }

            if (request.faculty() == null) {
                fieldErrors.put("faculty", "Faculty is required for SLIIT students.");
            }
            if (request.academicYear() == null) {
                fieldErrors.put("academicYear", "Academic year is required for SLIIT students.");
            }
            if (request.semester() == null) {
                fieldErrors.put("semester", "Semester is required for SLIIT students.");
            }
        } else if (request.itNumber() != null && !request.itNumber().trim().isEmpty()) {
            String rawIt = request.itNumber().trim().toUpperCase(Locale.ROOT);
            if (!IT_NUMBER_PATTERN.matcher(rawIt).matches()) {
                fieldErrors.put("itNumber", "Enter a valid Student ID format.");
            } else {
                normalizedItNumber = rawIt;
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw new InvalidRegistrationInputException(
                "One or more registration fields are invalid.",
                fieldErrors
            );
        }

        return new NormalizedDonorInput(
            fullName,
            normalizedEmail,
            normalizedPhone,
            request.dateOfBirth(),
            normalizedItNumber
        );
    }

    static int calculateAgeYears(LocalDate dateOfBirth, LocalDate eventDate) {
        LocalDate referenceDate = eventDate != null ? eventDate : LocalDate.now(COLOMBO_ZONE);
        return Period.between(dateOfBirth, referenceDate).getYears();
    }

    private static String normalizeSriLankanPhone(String rawPhone) {
        if (rawPhone == null) {
            return null;
        }
        String compact = rawPhone.replaceAll("[\\s\\-()]", "");
        var localMatcher = SL_LOCAL_PHONE.matcher(compact);
        if (localMatcher.matches()) {
            return "+94" + localMatcher.group(1);
        }
        var intlMatcher = SL_INTL_PHONE.matcher(compact);
        if (intlMatcher.matches()) {
            return "+94" + intlMatcher.group(1);
        }
        return null;
    }

    private static String collapseWhitespace(String input) {
        return input == null ? "" : input.trim().replaceAll("\\s+", " ");
    }

    record NormalizedDonorInput(
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        String itNumber
    ) {}
}
