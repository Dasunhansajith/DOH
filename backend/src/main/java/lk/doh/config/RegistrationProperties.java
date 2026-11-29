package lk.doh.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.registration")
public class RegistrationProperties {

    private Integer editionYear = 2027;
    private Integer minimumAgeYears;
    private boolean allowWaitlistWhenFull = false;
    private boolean defaultOpenOnInit = false;
    private boolean syncOpenFlagOnStartup = false;

    public Integer getEditionYear() {
        return editionYear;
    }

    public void setEditionYear(Integer editionYear) {
        this.editionYear = editionYear;
    }

    public Integer getMinimumAgeYears() {
        return minimumAgeYears;
    }

    public void setMinimumAgeYears(Integer minimumAgeYears) {
        this.minimumAgeYears = minimumAgeYears;
    }

    public boolean isAllowWaitlistWhenFull() {
        return allowWaitlistWhenFull;
    }

    public void setAllowWaitlistWhenFull(boolean allowWaitlistWhenFull) {
        this.allowWaitlistWhenFull = allowWaitlistWhenFull;
    }

    public boolean isDefaultOpenOnInit() {
        return defaultOpenOnInit;
    }

    public void setDefaultOpenOnInit(boolean defaultOpenOnInit) {
        this.defaultOpenOnInit = defaultOpenOnInit;
    }

    public boolean isSyncOpenFlagOnStartup() {
        return syncOpenFlagOnStartup;
    }

    public void setSyncOpenFlagOnStartup(boolean syncOpenFlagOnStartup) {
        this.syncOpenFlagOnStartup = syncOpenFlagOnStartup;
    }
}
