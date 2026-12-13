package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.ActivityFilter;
import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.RawActivityEvent;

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
import java.util.Locale;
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

    /** Logs a monitored application launch. */
    public void logAppLaunch(long applicationId, long occurredAt) {
        String sql = "INSERT INTO activity_logs (activity_type, occurred_at, application_id) VALUES ('APP_LAUNCH', ?, ?)";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, occurredAt);
            statement.setLong(2, applicationId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not log application launch", e);
        }
    }

    /** Logs a file create/modify/delete event inside a monitored folder. */
    public void logFileEvent(ActivityType type, long occurredAt, long folderId, String fileName, String filePath) {
        if (type == ActivityType.APP_LAUNCH) {
            throw new IllegalArgumentException("Use logAppLaunch for APP_LAUNCH events.");
        }
        String sql = """
                INSERT INTO activity_logs (activity_type, occurred_at, folder_id, file_name, file_path)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, type.name());
            statement.setLong(2, occurredAt);
            statement.setLong(3, folderId);
            statement.setString(4, fileName);
            statement.setString(5, filePath);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not log file event", e);
        }
    }

    /** Returns raw activity events since the given timestamp, ordered chronologically for pattern mining. */
    public List<RawActivityEvent> findRawSince(long sinceEpochMillis) {
        String sql = """
                SELECT a.id, a.activity_type, a.occurred_at,
                       a.application_id, app.display_name, app.executable_name,
                       a.folder_id, mf.folder_path, a.file_name, a.file_path
                FROM activity_logs a
                LEFT JOIN applications app ON app.id = a.application_id
                LEFT JOIN monitored_folders mf ON mf.id = a.folder_id
                WHERE a.occurred_at >= ?
                ORDER BY a.occurred_at ASC, a.id ASC
                """;
        List<RawActivityEvent> events = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, sinceEpochMillis);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    long appIdVal = rs.getLong("application_id");
                    Long appId = rs.wasNull() ? null : appIdVal;
                    long folderIdVal = rs.getLong("folder_id");
                    Long folderId = rs.wasNull() ? null : folderIdVal;
                    events.add(new RawActivityEvent(
                            rs.getLong("id"),
                            ActivityType.valueOf(rs.getString("activity_type")),
                            rs.getLong("occurred_at"),
                            appId,
                            rs.getString("display_name"),
                            rs.getString("executable_name"),
                            folderId,
                            rs.getString("folder_path"),
                            rs.getString("file_name"),
                            rs.getString("file_path")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load raw activities for pattern detection", e);
        }
        return events;
    }

    /** Returns filtered activities, newest first. */
    public List<ActivityRecord> findFiltered(ActivityFilter filter, int limit) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);
        String sql = """
                SELECT a.id, a.activity_type, a.occurred_at, app.display_name, a.file_name
                FROM activity_logs a
                LEFT JOIN applications app ON app.id = a.application_id
                """ + where + " ORDER BY a.occurred_at DESC, a.id DESC LIMIT ?";
        params.add(limit);

        List<ActivityRecord> records = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindParameters(statement, params);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    records.add(mapRecord(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not filter activities", e);
        }
        return records;
    }

    /** Counts activities matching the given filter. */
    public int countFiltered(ActivityFilter filter) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);
        String sql = """
                SELECT COUNT(*)
                FROM activity_logs a
                LEFT JOIN applications app ON app.id = a.application_id
                """ + where;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindParameters(statement, params);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not count filtered activities", e);
        }
    }

    /** Deletes a single activity row by id. */
    public void deleteById(long id) {
        String sql = "DELETE FROM activity_logs WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete activity", e);
        }
    }

    /** Deletes every recorded activity row. */
    public int deleteAll() {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            return statement.executeUpdate("DELETE FROM activity_logs");
        } catch (SQLException e) {
            throw new DataAccessException("Could not clear activity logs", e);
        }
    }

    private static ActivityRecord mapRecord(ResultSet resultSet) throws SQLException {
        String type = resultSet.getString("activity_type");
        String subject = "APP_LAUNCH".equals(type)
                ? resultSet.getString("display_name")
                : resultSet.getString("file_name");
        if (subject == null) {
            subject = "(unknown)";
        }
        return new ActivityRecord(
                resultSet.getLong("id"),
                type,
                resultSet.getLong("occurred_at"),
                subject);
    }

    private static String buildWhereClause(ActivityFilter filter, List<Object> params) {
        if (filter == null) {
            return "";
        }
        List<String> clauses = new ArrayList<>();
        if (filter.fromDate() != null) {
            long startMillis = filter.fromDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            clauses.add("a.occurred_at >= ?");
            params.add(startMillis);
        }
        if (filter.toDate() != null) {
            long endExclusive = filter.toDate().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            clauses.add("a.occurred_at < ?");
            params.add(endExclusive);
        }
        if (filter.activityType() != null) {
            clauses.add("a.activity_type = ?");
            params.add(filter.activityType().name());
        }
        if (filter.applicationId() != null) {
            clauses.add("a.application_id = ?");
            params.add(filter.applicationId());
        }
        if (filter.searchText() != null && !filter.searchText().isBlank()) {
            String pattern = "%" + filter.searchText().trim().toLowerCase(Locale.ROOT) + "%";
            clauses.add("(LOWER(COALESCE(app.display_name, '')) LIKE ? "
                    + "OR LOWER(COALESCE(app.executable_name, '')) LIKE ? "
                    + "OR LOWER(COALESCE(a.file_name, '')) LIKE ? "
                    + "OR LOWER(COALESCE(a.file_path, '')) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        return clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
    }

    private static void bindParameters(PreparedStatement statement, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object value = params.get(i);
            int index = i + 1;
            if (value instanceof Long l) {
                statement.setLong(index, l);
            } else if (value instanceof Integer num) {
                statement.setInt(index, num);
            } else {
                statement.setString(index, String.valueOf(value));
            }
        }
    }
}
