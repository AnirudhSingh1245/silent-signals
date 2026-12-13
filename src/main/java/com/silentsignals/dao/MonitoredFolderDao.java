package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredFolder;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads and writes rows in the monitored_folders table. */
public class MonitoredFolderDao {

    private final DatabaseManager databaseManager;

    public MonitoredFolderDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public List<MonitoredFolder> findAll() {
        String sql = """
                SELECT id, folder_path, monitor_status, include_subfolders, created_at
                FROM monitored_folders
                ORDER BY folder_path COLLATE NOCASE, id
                """;
        return queryList(sql, null);
    }

    public List<MonitoredFolder> findByStatus(MonitorStatus status) {
        String sql = """
                SELECT id, folder_path, monitor_status, include_subfolders, created_at
                FROM monitored_folders
                WHERE monitor_status = ?
                ORDER BY folder_path COLLATE NOCASE, id
                """;
        return queryList(sql, status.name());
    }

    public Optional<MonitoredFolder> findByPath(String folderPath) {
        String sql = """
                SELECT id, folder_path, monitor_status, include_subfolders, created_at
                FROM monitored_folders
                WHERE LOWER(folder_path) = LOWER(?)
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, folderPath);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not look up folder", e);
        }
    }

    public MonitoredFolder insert(String folderPath, MonitorStatus status, boolean includeSubfolders) {
        String sql = """
                INSERT INTO monitored_folders (folder_path, monitor_status, include_subfolders, created_at)
                VALUES (?, ?, ?, ?)
                """;
        long now = System.currentTimeMillis();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, folderPath);
            statement.setString(2, status.name());
            statement.setInt(3, includeSubfolders ? 1 : 0);
            statement.setLong(4, now);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return new MonitoredFolder(keys.getLong(1), folderPath, status, includeSubfolders, now);
                }
            }
            throw new DataAccessException("Insert did not return a folder id", null);
        } catch (SQLException e) {
            throw new DataAccessException("Could not save folder", e);
        }
    }

    public void updateStatus(long id, MonitorStatus status) {
        String sql = "UPDATE monitored_folders SET monitor_status = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update folder status", e);
        }
    }

    public void updateIncludeSubfolders(long id, boolean includeSubfolders) {
        String sql = "UPDATE monitored_folders SET include_subfolders = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, includeSubfolders ? 1 : 0);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update subfolder setting", e);
        }
    }

    public void deleteById(long id) {
        String sql = "DELETE FROM monitored_folders WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete folder", e);
        }
    }

    private List<MonitoredFolder> queryList(String sql, String statusFilter) {
        List<MonitoredFolder> folders = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (statusFilter != null) {
                statement.setString(1, statusFilter);
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    folders.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read monitored folders", e);
        }
        return folders;
    }

    private static MonitoredFolder mapRow(ResultSet rs) throws SQLException {
        return new MonitoredFolder(
                rs.getLong("id"),
                rs.getString("folder_path"),
                MonitorStatus.valueOf(rs.getString("monitor_status")),
                rs.getInt("include_subfolders") == 1,
                rs.getLong("created_at"));
    }
}
