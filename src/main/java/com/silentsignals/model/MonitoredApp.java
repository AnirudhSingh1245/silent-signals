package com.silentsignals.model;

/** An application registered in the applications table. */
public record MonitoredApp(
        long id,
        String displayName,
        String executableName,
        String executablePath,
        MonitorStatus monitorStatus,
        long createdAt) {
}
