package com.silentsignals.model;

/** Whether an application or folder is actively monitored or explicitly excluded. */
public enum MonitorStatus {
    MONITORED("Monitored"),
    EXCLUDED("Excluded");

    private final String label;

    MonitorStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
