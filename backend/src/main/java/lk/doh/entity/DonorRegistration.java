package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "donor_registrations")
public class DonorRegistration extends BaseAuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private EventConfig event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "time_slot_id")
    private TimeSlot timeSlot;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "phone", nullable = false, length = 30)
    private String phone;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "blood_group", length = 20)
    private BloodGroup bloodGroup;

    @Column(name = "is_sliit_student", nullable = false)
    private boolean sliitStudent;

    @Column(name = "it_number", length = 40)
    private String itNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "faculty", length = 80)
    private Faculty faculty;

    @Enumerated(EnumType.STRING)
    @Column(name = "academic_year", length = 20)
    private AcademicYear academicYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "semester", length = 20)
    private Semester semester;

    @Column(name = "consent_accepted", nullable = false)
    private boolean consentAccepted = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RegistrationStatus status = RegistrationStatus.CONFIRMED;

    @Column(name = "appointment_version", nullable = false)
    private Integer appointmentVersion = 0;

    @Column(name = "notification_consent", nullable = false)
    private boolean notificationConsent = true;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by_admin_id")
    private UUID deletedByAdminId;

    @Column(name = "deleted_by_email", length = 254)
    private String deletedByEmail;

    public EventConfig getEvent() {
        return event;
    }

    public void setEvent(EventConfig event) {
        this.event = event;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = timeSlot;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public BloodGroup getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(BloodGroup bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public boolean isSliitStudent() {
        return sliitStudent;
    }

    public void setSliitStudent(boolean sliitStudent) {
        this.sliitStudent = sliitStudent;
    }

    public String getItNumber() {
        return itNumber;
    }

    public void setItNumber(String itNumber) {
        this.itNumber = itNumber;
    }

    public Faculty getFaculty() {
        return faculty;
    }

    public void setFaculty(Faculty faculty) {
        this.faculty = faculty;
    }

    public AcademicYear getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(AcademicYear academicYear) {
        this.academicYear = academicYear;
    }

    public Semester getSemester() {
        return semester;
    }

    public void setSemester(Semester semester) {
        this.semester = semester;
    }

    public boolean isConsentAccepted() {
        return consentAccepted;
    }

    public void setConsentAccepted(boolean consentAccepted) {
        this.consentAccepted = consentAccepted;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public void setStatus(RegistrationStatus status) {
        this.status = status;
    }

    public Integer getAppointmentVersion() {
        return appointmentVersion;
    }

    public void setAppointmentVersion(Integer appointmentVersion) {
        this.appointmentVersion = appointmentVersion;
    }

    public boolean isNotificationConsent() {
        return notificationConsent;
    }

    public void setNotificationConsent(boolean notificationConsent) {
        this.notificationConsent = notificationConsent;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }

    public UUID getDeletedByAdminId() {
        return deletedByAdminId;
    }

    public void setDeletedByAdminId(UUID deletedByAdminId) {
        this.deletedByAdminId = deletedByAdminId;
    }

    public String getDeletedByEmail() {
        return deletedByEmail;
    }

    public void setDeletedByEmail(String deletedByEmail) {
        this.deletedByEmail = deletedByEmail;
    }

    public boolean isDeleted() {
        return status == RegistrationStatus.DELETED || deletedAt != null;
    }
}
