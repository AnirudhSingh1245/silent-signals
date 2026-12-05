package com.silentsignals.service;

import com.silentsignals.dao.SettingsDao;
import com.silentsignals.model.MonitoringStatus;

import java.util.Map;

/** Business logic around user settings. */
public class SettingsService {

    private final SettingsDao settingsDao;

    public SettingsService(SettingsDao settingsDao) {
        this.settingsDao = settingsDao;
    }

    public MonitoringStatus getMonitoringStatus() {
        boolean consentGiven = Boolean.parseBoolean(settingsDao.get("consent_given", "false"));
        boolean monitoringEnabled = Boolean.parseBoolean(settingsDao.get("monitoring_enabled", "false"));

        if (!consentGiven) {
            return MonitoringStatus.NO_CONSENT;
        }
        return monitoringEnabled ? MonitoringStatus.ACTIVE : MonitoringStatus.PAUSED;
    }

    public Map<String, String> getAllSettings() {
        return settingsDao.findAll();
    }
}
