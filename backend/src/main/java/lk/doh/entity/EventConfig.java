package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "event_config")
public class EventConfig extends BaseAuditedEntity {

    @Column(name = "edition_year", nullable = false, unique = true)
    private Integer editionYear;

    @Column(name = "event_name", nullable = false, length = 150)
    private String eventName;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(name = "venue", length = 255)
    private String venue;

    @Column(name = "venue_address", length = 500)
    private String venueAddress;

    @Column(name = "time_zone", nullable = false, length = 60)
    private String timeZone = "Asia/Colombo";

    @Column(name = "slot_duration_minutes", nullable = false)
    private Integer slotDurationMinutes = 30;

    @Enumerated(EnumType.STRING)
    @Column(name = "schedule_status", nullable = false, length = 20)
    private EventScheduleStatus scheduleStatus = EventScheduleStatus.DRAFT;

    @Column(name = "schedule_confirmed_at")
    private Instant scheduleConfirmedAt;

    @Column(name = "registration_open", nullable = false)
    private boolean registrationOpen = false;

    @Column(name = "auto_slot_allocation_enabled", nullable = false)
    private boolean autoSlotAllocationEnabled = true;

    @Column(name = "default_slot_capacity", nullable = false)
    private Integer defaultSlotCapacity = 20;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "public_contact_email", length = 254)
    private String publicContactEmail;

    @Column(name = "public_contact_phone", length = 40)
    private String publicContactPhone;

    @Column(name = "registration_deadline")
    private Instant registrationDeadline;

    @Column(name = "registration_announcement", length = 1000)
    private String registrationAnnouncement;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public Integer getEditionYear() {
        return editionYear;
    }

    public void setEditionYear(Integer editionYear) {
        this.editionYear = editionYear;
    }

    public String getEventName() {
        return eventName;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
    }

    public LocalDate getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDate eventDate) {
        this.eventDate = eventDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public boolean isRegistrationOpen() {
        return registrationOpen;
    }

    public void setRegistrationOpen(boolean registrationOpen) {
        this.registrationOpen = registrationOpen;
    }

    public boolean isAutoSlotAllocationEnabled() {
        return autoSlotAllocationEnabled;
    }

    public void setAutoSlotAllocationEnabled(boolean autoSlotAllocationEnabled) {
        this.autoSlotAllocationEnabled = autoSlotAllocationEnabled;
    }

    public Integer getDefaultSlotCapacity() {
        return defaultSlotCapacity;
    }

    public void setDefaultSlotCapacity(Integer defaultSlotCapacity) {
        this.defaultSlotCapacity = defaultSlotCapacity;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getVenueAddress() {
        return venueAddress;
    }

    public void setVenueAddress(String venueAddress) {
        this.venueAddress = venueAddress;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public Integer getSlotDurationMinutes() {
        return slotDurationMinutes;
    }

    public void setSlotDurationMinutes(Integer slotDurationMinutes) {
        this.slotDurationMinutes = slotDurationMinutes;
    }

    public EventScheduleStatus getScheduleStatus() {
        return scheduleStatus;
    }

    public void setScheduleStatus(EventScheduleStatus scheduleStatus) {
        this.scheduleStatus = scheduleStatus;
    }

    public Instant getScheduleConfirmedAt() {
        return scheduleConfirmedAt;
    }

    public void setScheduleConfirmedAt(Instant scheduleConfirmedAt) {
        this.scheduleConfirmedAt = scheduleConfirmedAt;
    }

    public String getPublicContactEmail() {
        return publicContactEmail;
    }

    public void setPublicContactEmail(String publicContactEmail) {
        this.publicContactEmail = publicContactEmail;
    }

    public String getPublicContactPhone() {
        return publicContactPhone;
    }

    public void setPublicContactPhone(String publicContactPhone) {
        this.publicContactPhone = publicContactPhone;
    }

    public Instant getRegistrationDeadline() {
        return registrationDeadline;
    }

    public void setRegistrationDeadline(Instant registrationDeadline) {
        this.registrationDeadline = registrationDeadline;
    }

    public String getRegistrationAnnouncement() {
        return registrationAnnouncement;
    }

    public void setRegistrationAnnouncement(String registrationAnnouncement) {
        this.registrationAnnouncement = registrationAnnouncement;
    }

    public Long getVersion() {
        return version;
    }
}
