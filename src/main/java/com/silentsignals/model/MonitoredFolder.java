package com.silentsignals.model;

/** A folder registered in the monitored_folders table. */
public record MonitoredFolder(
        long id,
        String folderPath,
        MonitorStatus monitorStatus,
        boolean includeSubfolders,
        long createdAt) {
}
