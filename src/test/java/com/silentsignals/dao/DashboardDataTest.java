package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.WorkflowSummary;
import com.silentsignals.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardDataTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(tempDir.resolve("dashboard-test.db"));
        new SchemaInitializer(databaseManager).initialize();
    }

    /** Test helper: runs INSERT/UPDATE statements directly. */
    private void execute(String... statements) throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.executeUpdate(sql);
            }
        }
    }

    @Test
    void emptyDatabaseGivesZeroCounts() {
        assertEquals(0, new ActivityLogDao(databaseManager).countAll());
        assertEquals(0, new DetectedPatternDao(databaseManager).countActive());
        assertEquals(0, new WorkflowDao(databaseManager).countAll());
        assertTrue(new ActivityLogDao(databaseManager).findRecent(10).isEmpty());
        assertTrue(new WorkflowDao(databaseManager).findAll().isEmpty());
    }

    @Test
    void recentActivitiesAreNewestFirst() throws SQLException {
        execute(
                "INSERT INTO applications (display_name, executable_name, executable_path) "
                        + "VALUES ('IntelliJ IDEA', 'idea64.exe', 'C:/idea64.exe')",
                "INSERT INTO monitored_folders (folder_path) VALUES ('C:/project')",
                "INSERT INTO activity_logs (activity_type, occurred_at, application_id) "
                        + "VALUES ('APP_LAUNCH', 1000, 1)",
                "INSERT INTO activity_logs (activity_type, occurred_at, folder_id, file_name) "
                        + "VALUES ('FILE_MODIFIED', 2000, 1, 'Main.java')");

        ActivityLogDao dao = new ActivityLogDao(databaseManager);
        List<ActivityRecord> recent = dao.findRecent(10);

        assertEquals(2, dao.countAll());
        assertEquals(2, recent.size());
        assertEquals("Main.java", recent.get(0).subject());
        assertEquals("File modified", recent.get(0).typeLabel());
        assertEquals("IntelliJ IDEA", recent.get(1).subject());
        assertEquals("App launched", recent.get(1).typeLabel());
        assertEquals(1, dao.findRecent(1).size());
    }

    @Test
    void dismissedPatternsAreNotCounted() throws SQLException {
        String columns = "(fingerprint, name, sequence_length, occurrence_count, confidence, "
                + "frequency_per_week, recurrence_score, first_seen_at, last_seen_at, explanation, status)";
        execute(
                "INSERT INTO detected_patterns " + columns
                        + " VALUES ('fp1', 'A to B', 2, 4, 0.8, 2.0, 75, 1000, 5000, 'Seen 4 times', 'SUGGESTED')",
                "INSERT INTO detected_patterns " + columns
                        + " VALUES ('fp2', 'C to D', 2, 3, 0.6, 1.0, 50, 1000, 4000, 'Seen 3 times', 'DISMISSED')",
                "INSERT INTO detected_patterns " + columns
                        + " VALUES ('fp3', 'E to F', 3, 5, 0.9, 3.0, 85, 1000, 6000, 'Seen 5 times', 'ACCEPTED')");

        DetectedPatternDao dao = new DetectedPatternDao(databaseManager);

        assertEquals(2, dao.countActive());
        assertEquals(2, dao.findActive(10).size());

        List<PatternSummary> suggested = dao.findSuggested(10);
        assertEquals(1, suggested.size());
        assertEquals("A to B", suggested.get(0).name());
        assertEquals(75, suggested.get(0).recurrenceScore());
    }

    @Test
    void workflowsReportTheirActionCount() throws SQLException {
        execute(
                "INSERT INTO applications (display_name, executable_name, executable_path) "
                        + "VALUES ('IntelliJ IDEA', 'idea64.exe', 'C:/idea64.exe')",
                "INSERT INTO workflows (name, description) VALUES ('Dev setup', 'Open my tools')",
                "INSERT INTO workflow_actions (workflow_id, position, action_type, application_id) "
                        + "VALUES (1, 1, 'OPEN_APPLICATION', 1)",
                "INSERT INTO workflow_actions (workflow_id, position, action_type, file_path) "
                        + "VALUES (1, 2, 'OPEN_FILE', 'C:/docs/readme.txt')");

        List<WorkflowSummary> workflows = new WorkflowDao(databaseManager).findAll();

        assertEquals(1, workflows.size());
        assertEquals("Dev setup", workflows.get(0).name());
        assertEquals(2, workflows.get(0).actionCount());
        assertNull(workflows.get(0).lastExecutedAt());
    }

    @Test
    void monitoringStatusFollowsSettings() throws SQLException {
        SettingsService service = new SettingsService(new SettingsDao(databaseManager));
        assertEquals(MonitoringStatus.NO_CONSENT, service.getMonitoringStatus());

        execute("UPDATE user_settings SET setting_value = 'true' WHERE setting_key = 'consent_given'");
        assertEquals(MonitoringStatus.PAUSED, service.getMonitoringStatus());

        execute("UPDATE user_settings SET setting_value = 'true' WHERE setting_key = 'monitoring_enabled'");
        assertEquals(MonitoringStatus.ACTIVE, service.getMonitoringStatus());
    }

    @Test
    void allSettingsAreReadInKeyOrder() {
        Map<String, String> settings = new SettingsDao(databaseManager).findAll();

        assertEquals(8, settings.size());
        assertEquals("analysis_window_days", settings.keySet().iterator().next());
        assertEquals("false", settings.get("consent_given"));
    }
}
