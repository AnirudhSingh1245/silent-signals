package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.service.ApplicationService;
import com.silentsignals.service.FolderService;
import com.silentsignals.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsAndTargetsTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private SettingsService settingsService;
    private ApplicationService applicationService;
    private FolderService folderService;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(tempDir.resolve("targets-test.db"));
        new SchemaInitializer(databaseManager).initialize();
        settingsService = new SettingsService(new SettingsDao(databaseManager));
        applicationService = new ApplicationService(new ApplicationDao(databaseManager));
        folderService = new FolderService(new MonitoredFolderDao(databaseManager));
    }

    @Test
    void consentAndMonitoringLifecycleWorks() {
        assertEquals(MonitoringStatus.NO_CONSENT, settingsService.getMonitoringStatus());
        assertThrows(IllegalStateException.class, () -> settingsService.setMonitoringEnabled(true));

        settingsService.grantConsent(false);
        assertEquals(MonitoringStatus.PAUSED, settingsService.getMonitoringStatus());

        settingsService.setMonitoringEnabled(true);
        assertEquals(MonitoringStatus.ACTIVE, settingsService.getMonitoringStatus());

        settingsService.revokeConsent();
        assertEquals(MonitoringStatus.NO_CONSENT, settingsService.getMonitoringStatus());
        assertFalse(settingsService.isMonitoringEnabled());
    }

    @Test
    void detectionSettingsValidateAndPersist() {
        assertThrows(IllegalArgumentException.class, () -> settingsService.updateDetectionSettings(0, 3, 6, 30));
        assertThrows(IllegalArgumentException.class, () -> settingsService.updateDetectionSettings(30, 1, 6, 30));

        settingsService.updateDetectionSettings(45, 4, 5, 14);
        assertEquals(45, settingsService.getSessionGapMinutes());
        assertEquals(4, settingsService.getMinPatternOccurrences());
        assertEquals(5, settingsService.getMaxPatternLength());
        assertEquals(14, settingsService.getAnalysisWindowDays());
    }

    @Test
    void applicationsCrudAndRestrictProtectionWork() throws SQLException {
        MonitoredApp app = applicationService.addApplication("Notepad", "C:/Windows/notepad.exe", MonitorStatus.MONITORED);
        assertEquals("notepad.exe", app.executableName());
        assertEquals(1, applicationService.getMonitored().size());

        assertThrows(IllegalArgumentException.class,
                () -> applicationService.addApplication("Dup", "C:/Windows/notepad.exe", MonitorStatus.MONITORED));

        applicationService.setStatus(app.id(), MonitorStatus.EXCLUDED);
        assertTrue(applicationService.getMonitored().isEmpty());

        try (Connection c = databaseManager.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("INSERT INTO workflows (name) VALUES ('Notes')");
            st.executeUpdate("INSERT INTO workflow_actions (workflow_id, position, action_type, application_id) "
                    + "VALUES (1, 1, 'OPEN_APPLICATION', " + app.id() + ")");
        }

        assertTrue(applicationService.isUsedInWorkflow(app.id()));
        assertThrows(DataAccessException.class, () -> applicationService.remove(app.id()));
    }

    @Test
    void foldersCrudWorks() throws Exception {
        Path watched = Files.createDirectory(tempDir.resolve("workspace"));
        MonitoredFolder folder = folderService.addFolder(watched, MonitorStatus.MONITORED, true);
        assertTrue(folder.includeSubfolders());
        assertEquals(1, folderService.getMonitored().size());

        folderService.setIncludeSubfolders(folder.id(), false);
        folderService.setStatus(folder.id(), MonitorStatus.EXCLUDED);
        assertEquals(1, folderService.getExcluded().size());
        assertFalse(folderService.getExcluded().get(0).includeSubfolders());

        folderService.remove(folder.id());
        assertTrue(folderService.getAll().isEmpty());
    }
}
