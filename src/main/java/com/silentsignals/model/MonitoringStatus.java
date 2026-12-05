package com.silentsignals.model;

/** The three states of the monitoring indicator. */
public enum MonitoringStatus {

    NO_CONSENT("Off", "Monitoring off (no consent given yet)"),
    PAUSED("Paused", "Monitoring paused"),
    ACTIVE("Active", "Monitoring active");

    private final String shortLabel;
    private final String description;

    MonitoringStatus(String shortLabel, String description) {
        this.shortLabel = shortLabel;
        this.description = description;
    }

    /** One word, used on the dashboard card. */
    public String getShortLabel() {
        return shortLabel;
    }

    /** A full sentence, used by the sidebar indicator. */
    public String getDescription() {
        return description;
    }
}
