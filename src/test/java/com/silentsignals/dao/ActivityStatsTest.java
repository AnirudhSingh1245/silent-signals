package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.service.ActivityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActivityStatsTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(tempDir.resolve("stats-test.db"));
        new SchemaInitializer(databaseManager).initialize();
        execute("INSERT INTO applications (display_name, executable_name, executable_path) "
                        + "VALUES ('IntelliJ IDEA', 'idea64.exe', 'C:/idea64.exe')",
                "INSERT INTO monitored_folders (folder_path) VALUES ('C:/project')");
    }

    private void execute(String... statements) throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.executeUpdate(sql);
            }
        }
    }

    @Test
    void countsAreSplitByKind() throws SQLException {
        execute("INSERT INTO activity_logs (activity_type, occurred_at, application_id) VALUES ('APP_LAUNCH', 1000, 1)",
                "INSERT INTO activity_logs (activity_type, occurred_at, application_id) VALUES ('APP_LAUNCH', 2000, 1)",
                "INSERT INTO activity_logs (activity_type, occurred_at, folder_id, file_name) "
                        + "VALUES ('FILE_CREATED', 3000, 1, 'a.txt')");

        ActivityLogDao dao = new ActivityLogDao(databaseManager);

        assertEquals(3, dao.countAll());
        assertEquals(2, dao.countAppLaunches());
        assertEquals(1, dao.countFileEvents());
    }

    @Test
    void dailyCountsFillQuietDaysWithZero() throws SQLException {
        long now = System.currentTimeMillis();
        long twoDaysAgoNoon = LocalDate.now().minusDays(2).atTime(12, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        execute("INSERT INTO activity_logs (activity_type, occurred_at, application_id) VALUES ('APP_LAUNCH', "
                        + now + ", 1)",
                "INSERT INTO activity_logs (activity_type, occurred_at, application_id) VALUES ('APP_LAUNCH', "
                        + twoDaysAgoNoon + ", 1)");

        List<Integer> counts = new ActivityService(new ActivityLogDao(databaseManager)).getDailyCounts(7);

        assertEquals(7, counts.size());
        assertEquals(1, counts.get(6)); // today
        assertEquals(0, counts.get(5)); // yesterday
        assertEquals(1, counts.get(4)); // two days ago
        assertEquals(2, counts.stream().mapToInt(Integer::intValue).sum());
    }
}
