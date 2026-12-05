package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.ActivityRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads rows from the activity_logs table. */
public class ActivityLogDao {

    private final DatabaseManager databaseManager;

    public ActivityLogDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public int countAll() {
        return count("SELECT COUNT(*) FROM activity_logs");
    }

    public int countAppLaunches() {
        return count("SELECT COUNT(*) FROM activity_logs WHERE activity_type = 'APP_LAUNCH'");
    }

    public int countFileEvents() {
        return count("SELECT COUNT(*) FROM activity_logs WHERE activity_type <> 'APP_LAUNCH'");
    }

    // 'sql' is always a fixed text written in this class, never user input.
    private int count(String sql) {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not count activities", e);
        }
    }

    /** Number of activities per local calendar day, for the last 'days' days (today included). */
    public Map<LocalDate, Integer> countPerDay(int days) {
        long since = LocalDate.now().minusDays(days - 1L)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        String sql = """
                SELECT date(occurred_at / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS total
                FROM activity_logs
                WHERE occurred_at >= ?
                GROUP BY day
                """;
        Map<LocalDate, Integer> result = new HashMap<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, since);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    result.put(LocalDate.parse(resultSet.getString("day")), resultSet.getInt("total"));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not count activities per day", e);
        }
        return result;
    }

    /** Returns up to 'limit' activities, newest first. */
    public List<ActivityRecord> findRecent(int limit) {
        String sql = """
                SELECT a.id, a.activity_type, a.occurred_at, app.display_name, a.file_name
                FROM activity_logs a
                LEFT JOIN applications app ON app.id = a.application_id
                ORDER BY a.occurred_at DESC, a.id DESC
                LIMIT ?
                """;
        List<ActivityRecord> records = new ArrayList<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String type = resultSet.getString("activity_type");
                    String subject = "APP_LAUNCH".equals(type)
                            ? resultSet.getString("display_name")
                            : resultSet.getString("file_name");
                    if (subject == null) {
                        subject = "(unknown)";
                    }
                    records.add(new ActivityRecord(
                            resultSet.getLong("id"),
                            type,
                            resultSet.getLong("occurred_at"),
                            subject));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read activities", e);
        }
        return records;
    }
}
