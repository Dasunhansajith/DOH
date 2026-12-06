package lk.doh.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Immutable security and configuration audit log for admin settings, registration toggles,
 * password changes, and staff account changes. Never stores passwords or secret credentials.
 */
@Entity
@Table(name = "admin_activity_audits")
public class AdminActivityAudit extends BaseAuditedEntity {

    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "admin_user_id")
    private UUID adminUserId;

    @Column(name = "admin_email", nullable = false, length = 254)
    private String adminEmail;

    @Column(name = "admin_name", length = 150)
    private String adminName;

    @Column(name = "category", nullable = false, length = 40)
    private String category;

    @Column(name = "action", nullable = false, length = 60)
    private String action;

    @Column(name = "summary", nullable = false, length = 600)
    private String summary;

    public UUID getEventId() {
        return eventId;
    }

    public void setEventId(UUID eventId) {
        this.eventId = eventId;
    }

    public UUID getAdminUserId() {
        return adminUserId;
    }

    public void setAdminUserId(UUID adminUserId) {
        this.adminUserId = adminUserId;
    }

    public String getAdminEmail() {
        return adminEmail;
    }

    public void setAdminEmail(String adminEmail) {
        this.adminEmail = adminEmail;
    }

    public String getAdminName() {
        return adminName;
    }

    public void setAdminName(String adminName) {
        this.adminName = adminName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }
}
