package com.silentsignals.service.monitoring;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.dao.MonitoredFolderDao;
import com.silentsignals.dao.SettingsDao;
import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.service.SettingsService;
import com.silentsignals.service.monitoring.AppMonitorService.ProcessSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitoringServicesTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private ApplicationDao applicationDao;
    private MonitoredFolderDao folderDao;
    private ActivityLogDao activityLogDao;
    private SettingsService settingsService;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(tempDir.resolve("monitor-test.db"));
        new SchemaInitializer(databaseManager).initialize();
        applicationDao = new ApplicationDao(databaseManager);
        folderDao = new MonitoredFolderDao(databaseManager);
        activityLogDao = new ActivityLogDao(databaseManager);
        settingsService = new SettingsService(new SettingsDao(databaseManager));
    }

    @Test
    void appMonitorLogsOnlyNewlyLaunchedMonitoredAppsWithCooldown() {
        applicationDao.insert("Notepad", "notepad.exe", "C:/Windows/notepad.exe", MonitorStatus.MONITORED);
        applicationDao.insert("Calculator", "calc.exe", "C:/Windows/calc.exe", MonitorStatus.EXCLUDED);

        AppMonitorService service = new AppMonitorService(applicationDao, activityLogDao, () -> {}, 5000L);
        service.seedKnownProcesses(List.of(new ProcessSnapshot(100L, "C:/Windows/notepad.exe")));

        // Already running PID 100 must not log; null/blank command and excluded calc must not log
        int first = service.pollOnce(List.of(
                new ProcessSnapshot(100L, "C:/Windows/notepad.exe"),
                new ProcessSnapshot(101L, null),
                new ProcessSnapshot(102L, "C:/Windows/calc.exe")), 10_000L);
        assertEquals(0, first);

        // New PID 200 for notepad logs once; helper PID 201 within cooldown is debounced
        int second = service.pollOnce(List.of(
                new ProcessSnapshot(100L, "C:/Windows/notepad.exe"),
                new ProcessSnapshot(200L, "C:/Windows/notepad.exe"),
                new ProcessSnapshot(201L, "C:/Windows/notepad.exe")), 11_000L);
        assertEquals(1, second);

        // After cooldown expires, a fresh launch logs again
        int third = service.pollOnce(List.of(
                new ProcessSnapshot(300L, "C:/Windows/notepad.exe")), 17_000L);
        assertEquals(1, third);

        List<ActivityRecord> records = activityLogDao.findRecent(10);
        assertEquals(2, records.size());
        assertEquals("APP_LAUNCH", records.get(0).type());
        assertEquals("Notepad", records.get(0).subject());
    }

    @Test
    void fileMonitorFiltersIgnoresAndDebouncesEvents() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("projects"));
        Path excluded = Files.createDirectory(root.resolve("private"));
        MonitoredFolder watched = folderDao.insert(root.toString(), MonitorStatus.MONITORED, true);
        folderDao.insert(excluded.toString(), MonitorStatus.EXCLUDED, true);

        FileMonitorService service = new FileMonitorService(folderDao, activityLogDao, () -> {}, 1500L);
        service.start();
        try {
            // Normal file accepted
            assertTrue(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_MODIFIED, root.resolve("Main.java"), 1000L));
            // Duplicate within debounce window rejected
            assertFalse(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_MODIFIED, root.resolve("Main.java"), 2000L));
            // After debounce window accepted
            assertTrue(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_MODIFIED, root.resolve("Main.java"), 3000L));
            // Ignored temp/office/git files rejected
            assertFalse(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_CREATED, root.resolve("draft.tmp"), 4000L));
            assertFalse(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_CREATED, root.resolve("~$report.docx"), 4000L));
            assertFalse(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_MODIFIED, root.resolve(".git/index"), 4000L));
            // Excluded subfolder rejected
            assertFalse(service.recordFileEventIfAccepted(
                    watched.id(), ActivityType.FILE_CREATED, excluded.resolve("secret.txt"), 4000L));

            assertEquals(2, activityLogDao.countFileEvents());
        } finally {
            service.stop();
        }
    }

    @Test
    void fileMonitorWatchServiceDetectsRealFileCreation() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("live-watch"));
        folderDao.insert(root.toString(), MonitorStatus.MONITORED, true);

        FileMonitorService service = new FileMonitorService(folderDao, activityLogDao, () -> {}, 200L);
        service.start();
        try {
            Files.writeString(root.resolve("notes.txt"), "hello");
            long deadline = System.currentTimeMillis() + 5000L;
            while (System.currentTimeMillis() < deadline && activityLogDao.countFileEvents() == 0) {
                Thread.sleep(50);
            }
            assertTrue(activityLogDao.countFileEvents() >= 1);
            assertEquals("notes.txt", activityLogDao.findRecent(5).get(0).subject());
        } finally {
            service.stop();
        }
    }

    @Test
    void monitoringCoordinatorRespectsConsentAndToggles() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("coord-watch"));
        folderDao.insert(root.toString(), MonitorStatus.MONITORED, false);

        AppMonitorService appMonitor = new AppMonitorService(applicationDao, activityLogDao, () -> {});
        FileMonitorService fileMonitor = new FileMonitorService(folderDao, activityLogDao, () -> {});
        MonitoringCoordinator coordinator = new MonitoringCoordinator(settingsService, appMonitor, fileMonitor);

        try {
            coordinator.syncWithSettings();
            assertFalse(appMonitor.isRunning());
            assertFalse(fileMonitor.isRunning());

            settingsService.grantConsent(true);
            coordinator.syncWithSettings();
            assertTrue(appMonitor.isRunning());
            assertTrue(fileMonitor.isRunning());

            settingsService.setFileMonitoringEnabled(false);
            coordinator.syncWithSettings();
            assertTrue(appMonitor.isRunning());
            assertFalse(fileMonitor.isRunning());

            settingsService.setMonitoringEnabled(false);
            coordinator.syncWithSettings();
            assertFalse(appMonitor.isRunning());
            assertFalse(fileMonitor.isRunning());
        } finally {
            coordinator.shutdown();
        }
    }
}
