package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads and writes rows in the applications table. */
public class ApplicationDao {

    private final DatabaseManager databaseManager;

    public ApplicationDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public List<MonitoredApp> findAll() {
        String sql = """
                SELECT id, display_name, executable_name, executable_path, monitor_status, created_at
                FROM applications
                ORDER BY display_name COLLATE NOCASE, id
                """;
        return queryList(sql, null);
    }

    public List<MonitoredApp> findByStatus(MonitorStatus status) {
        String sql = """
                SELECT id, display_name, executable_name, executable_path, monitor_status, created_at
                FROM applications
                WHERE monitor_status = ?
                ORDER BY display_name COLLATE NOCASE, id
                """;
        return queryList(sql, status.name());
    }

    public Optional<MonitoredApp> findById(long id) {
        String sql = """
                SELECT id, display_name, executable_name, executable_path, monitor_status, created_at
                FROM applications
                WHERE id = ?
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not find application", e);
        }
    }

    public Optional<MonitoredApp> findByExecutablePath(String executablePath) {
        String sql = """
                SELECT id, display_name, executable_name, executable_path, monitor_status, created_at
                FROM applications
                WHERE LOWER(executable_path) = LOWER(?)
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, executablePath);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up application by path", e);
        }
    }

    public MonitoredApp insert(String displayName, String executableName,
                               String executablePath, MonitorStatus status) {
        String sql = """
                INSERT INTO applications (display_name, executable_name, executable_path, monitor_status, created_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        long now = System.currentTimeMillis();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, displayName);
            statement.setString(2, executableName);
            statement.setString(3, executablePath);
            statement.setString(4, status.name());
            statement.setLong(5, now);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return new MonitoredApp(keys.getLong(1), displayName, executableName, executablePath, status, now);
                }
            }
            throw new DataAccessException("Insert did not return an application id", null);
        } catch (SQLException e) {
            throw new DataAccessException("Could not save application", e);
        }
    }

    public void updateStatus(long id, MonitorStatus status) {
        String sql = "UPDATE applications SET monitor_status = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update application status", e);
        }
    }

    public boolean isUsedInWorkflow(long id) {
        String sql = "SELECT 1 FROM workflow_actions WHERE application_id = ? LIMIT 1";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not check workflow usage", e);
        }
    }

    public void deleteById(long id) {
        String sql = "DELETE FROM applications WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("FOREIGN KEY constraint failed")) {
                throw new DataAccessException(
                        "Cannot remove application because a saved workflow uses it. Set it to Excluded instead.", e);
            }
            throw new DataAccessException("Could not delete application", e);
        }
    }

    private List<MonitoredApp> queryList(String sql, String statusFilter) {
        List<MonitoredApp> apps = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (statusFilter != null) {
                statement.setString(1, statusFilter);
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    apps.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read applications", e);
        }
        return apps;
    }

    private static MonitoredApp mapRow(ResultSet rs) throws SQLException {
        return new MonitoredApp(
                rs.getLong("id"),
                rs.getString("display_name"),
                rs.getString("executable_name"),
                rs.getString("executable_path"),
                MonitorStatus.valueOf(rs.getString("monitor_status")),
                rs.getLong("created_at"));
    }
}
