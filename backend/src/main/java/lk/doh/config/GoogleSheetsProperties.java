package lk.doh.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for organizer-controlled Google Sheets donor export.
 */
@Validated
@ConfigurationProperties(prefix = "app.google-sheets")
public class GoogleSheetsProperties {

    private boolean enabled = true;

    private String spreadsheetId = "";

    @NotBlank
    private String worksheetName = "Donors";

    private String serviceAccountJson = "";

    private String serviceAccountJsonPath = "";

    private String serviceAccountJsonBase64 = "";

    private String applicationName = "Drops of Hope 2027 Organizer Export";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getSpreadsheetId() {
        return spreadsheetId;
    }

    public void setSpreadsheetId(String spreadsheetId) {
        this.spreadsheetId = spreadsheetId;
    }

    public String getWorksheetName() {
        return worksheetName;
    }

    public void setWorksheetName(String worksheetName) {
        this.worksheetName = worksheetName;
    }

    public String getServiceAccountJson() {
        return serviceAccountJson;
    }

    public void setServiceAccountJson(String serviceAccountJson) {
        this.serviceAccountJson = serviceAccountJson;
    }

    public String getServiceAccountJsonPath() {
        return serviceAccountJsonPath;
    }

    public void setServiceAccountJsonPath(String serviceAccountJsonPath) {
        this.serviceAccountJsonPath = serviceAccountJsonPath;
    }

    public String getServiceAccountJsonBase64() {
        return serviceAccountJsonBase64;
    }

    public void setServiceAccountJsonBase64(String serviceAccountJsonBase64) {
        this.serviceAccountJsonBase64 = serviceAccountJsonBase64;
    }

    public String getApplicationName() {
        return applicationName;
    }

    public void setApplicationName(String applicationName) {
        this.applicationName = applicationName;
    }
}
