package com.silentsignals.service.monitoring;

import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.service.SettingsService;

/** Coordinates starting, reloading, pausing and shutting down background monitors. */
public class MonitoringCoordinator {

    private final SettingsService settingsService;
    private final AppMonitorService appMonitorService;
    private final FileMonitorService fileMonitorService;

    public MonitoringCoordinator(SettingsService settingsService,
                                 AppMonitorService appMonitorService,
                                 FileMonitorService fileMonitorService) {
        this.settingsService = settingsService;
        this.appMonitorService = appMonitorService;
        this.fileMonitorService = fileMonitorService;
    }

    /** Starts, reloads or stops monitors to match the user's current settings. */
    public synchronized void syncWithSettings() {
        MonitoringStatus status = settingsService.getMonitoringStatus();
        boolean active = status == MonitoringStatus.ACTIVE;

        if (active && settingsService.isAppMonitoringEnabled()) {
            if (!appMonitorService.isRunning()) {
                appMonitorService.start();
            }
        } else {
            appMonitorService.stop();
        }

        if (active && settingsService.isFileMonitoringEnabled()) {
            fileMonitorService.reload();
        } else {
            fileMonitorService.stop();
        }
    }

    public synchronized void shutdown() {
        appMonitorService.stop();
        fileMonitorService.stop();
    }
}
