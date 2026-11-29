package lk.doh.admin;

import java.time.LocalDate;

/**
 * Impact summary displayed in the Date Change Confirmation Modal before saving a new event date.
 */
public record EventDateChangeImpactResponse(
    LocalDate previousEventDate,
    LocalDate newEventDate,
    long assignedDonorsAffected,
    long previouslyNotifiedDonors
) {}

