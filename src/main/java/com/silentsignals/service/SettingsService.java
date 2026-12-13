package com.silentsignals.service;

import com.silentsignals.dao.SettingsDao;
import com.silentsignals.model.MonitoringStatus;

import java.util.Map;

/** Business logic around user settings, consent and monitoring state. */
public class SettingsService {

    public static final String KEY_CONSENT_GIVEN = "consent_given";
    public static final String KEY_MONITORING_ENABLED = "monitoring_enabled";
    public static final String KEY_APP_MONITORING_ENABLED = "app_monitoring_enabled";
    public static final String KEY_FILE_MONITORING_ENABLED = "file_monitoring_enabled";
    public static final String KEY_SESSION_GAP_MINUTES = "session_gap_minutes";
    public static final String KEY_MIN_PATTERN_OCCURRENCES = "min_pattern_occurrences";
    public static final String KEY_MAX_PATTERN_LENGTH = "max_pattern_length";
    public static final String KEY_ANALYSIS_WINDOW_DAYS = "analysis_window_days";

    private final SettingsDao settingsDao;

    public SettingsService(SettingsDao settingsDao) {
        this.settingsDao = settingsDao;
    }

    public MonitoringStatus getMonitoringStatus() {
        boolean consentGiven = isConsentGiven();
        boolean monitoringEnabled = isMonitoringEnabled();

        if (!consentGiven) {
            return MonitoringStatus.NO_CONSENT;
        }
        return monitoringEnabled ? MonitoringStatus.ACTIVE : MonitoringStatus.PAUSED;
    }

    public boolean isConsentGiven() {
        return Boolean.parseBoolean(settingsDao.get(KEY_CONSENT_GIVEN, "false"));
    }

    public boolean isMonitoringEnabled() {
        return Boolean.parseBoolean(settingsDao.get(KEY_MONITORING_ENABLED, "false"));
    }

    public boolean isAppMonitoringEnabled() {
        return Boolean.parseBoolean(settingsDao.get(KEY_APP_MONITORING_ENABLED, "true"));
    }

    public boolean isFileMonitoringEnabled() {
        return Boolean.parseBoolean(settingsDao.get(KEY_FILE_MONITORING_ENABLED, "true"));
    }

    public int getSessionGapMinutes() {
        return getInt(KEY_SESSION_GAP_MINUTES, 30);
    }

    public int getMinPatternOccurrences() {
        return getInt(KEY_MIN_PATTERN_OCCURRENCES, 3);
    }

    public int getMaxPatternLength() {
        return getInt(KEY_MAX_PATTERN_LENGTH, 6);
    }

    public int getAnalysisWindowDays() {
        return getInt(KEY_ANALYSIS_WINDOW_DAYS, 30);
    }

    public void grantConsent(boolean enableMonitoringNow) {
        settingsDao.set(KEY_CONSENT_GIVEN, "true");
        settingsDao.set(KEY_MONITORING_ENABLED, String.valueOf(enableMonitoringNow));
    }

    public void revokeConsent() {
        settingsDao.set(KEY_MONITORING_ENABLED, "false");
        settingsDao.set(KEY_CONSENT_GIVEN, "false");
    }

    public void setMonitoringEnabled(boolean enabled) {
        if (enabled && !isConsentGiven()) {
            throw new IllegalStateException("Consent must be given before monitoring can be enabled.");
        }
        settingsDao.set(KEY_MONITORING_ENABLED, String.valueOf(enabled));
    }

    public void setAppMonitoringEnabled(boolean enabled) {
        settingsDao.set(KEY_APP_MONITORING_ENABLED, String.valueOf(enabled));
    }

    public void setFileMonitoringEnabled(boolean enabled) {
        settingsDao.set(KEY_FILE_MONITORING_ENABLED, String.valueOf(enabled));
    }

    public void updateDetectionSettings(int sessionGapMinutes, int minOccurrences,
                                        int maxPatternLength, int analysisWindowDays) {
        if (sessionGapMinutes < 1 || sessionGapMinutes > 240) {
            throw new IllegalArgumentException("Session gap must be between 1 and 240 minutes.");
        }
        if (minOccurrences < 2 || minOccurrences > 50) {
            throw new IllegalArgumentException("Minimum occurrences must be between 2 and 50.");
        }
        if (maxPatternLength < 2 || maxPatternLength > 10) {
            throw new IllegalArgumentException("Max pattern length must be between 2 and 10.");
        }
        if (analysisWindowDays < 1 || analysisWindowDays > 365) {
            throw new IllegalArgumentException("Analysis window must be between 1 and 365 days.");
        }
        settingsDao.set(KEY_SESSION_GAP_MINUTES, String.valueOf(sessionGapMinutes));
        settingsDao.set(KEY_MIN_PATTERN_OCCURRENCES, String.valueOf(minOccurrences));
        settingsDao.set(KEY_MAX_PATTERN_LENGTH, String.valueOf(maxPatternLength));
        settingsDao.set(KEY_ANALYSIS_WINDOW_DAYS, String.valueOf(analysisWindowDays));
    }

    public Map<String, String> getAllSettings() {
        return settingsDao.findAll();
    }

    private int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(settingsDao.get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
