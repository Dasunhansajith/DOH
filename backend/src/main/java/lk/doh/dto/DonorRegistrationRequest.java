package lk.doh.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lk.doh.entity.AcademicYear;
import lk.doh.entity.BloodGroup;
import lk.doh.entity.Faculty;
import lk.doh.entity.Semester;

/**
 * Validated request payload for donor registration (`POST /api/registrations`).
 * Donors cannot choose or supply appointment time slots.
 */
public record DonorRegistrationRequest(
    @NotBlank(message = "Full name is required.")
    @Size(min = 2, max = 150, message = "Full name must be between 2 and 150 characters.")
    String fullName,

    @NotBlank(message = "Email address is required.")
    @Pattern(
        regexp = "^\\s*[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\s*$",
        message = "Please provide a valid email address."
    )
    @Size(max = 254, message = "Email address must not exceed 254 characters.")
    String email,

    @NotBlank(message = "Phone number is required.")
    @Size(max = 30, message = "Phone number must not exceed 30 characters.")
    String phone,

    @NotNull(message = "Date of birth is required.")
    @Past(message = "Date of birth must be in the past.")
    LocalDate dateOfBirth,

    BloodGroup bloodGroup,

    @NotNull(message = "Student status (isSliitStudent) is required.")
    Boolean isSliitStudent,

    @Size(max = 40, message = "IT number must not exceed 40 characters.")
    String itNumber,

    Faculty faculty,

    AcademicYear academicYear,

    Semester semester,

    @NotNull(message = "Campaign consent is required.")
    @AssertTrue(message = "You must accept the campaign consent notice to register.")
    Boolean consentAccepted
) {}
