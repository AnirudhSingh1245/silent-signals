package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads and writes the key/value rows of the user_settings table. */
public class SettingsDao {

    private final DatabaseManager databaseManager;

    public SettingsDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /** Returns every setting, sorted by key. */
    public Map<String, String> findAll() {
        String sql = "SELECT setting_key, setting_value FROM user_settings ORDER BY setting_key";
        Map<String, String> settings = new LinkedHashMap<>();

        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                settings.put(resultSet.getString("setting_key"), resultSet.getString("setting_value"));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read settings", e);
        }
        return settings;
    }

    /** Returns one setting, or defaultValue if the key does not exist. */
    public String get(String key, String defaultValue) {
        String sql = "SELECT setting_value FROM user_settings WHERE setting_key = ?";

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString(1) : defaultValue;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read setting " + key, e);
        }
    }

    /** Inserts or updates a setting value. */
    public void set(String key, String value) {
        String sql = """
                INSERT INTO user_settings (setting_key, setting_value, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT(setting_key) DO UPDATE SET
                    setting_value = excluded.setting_value,
                    updated_at = excluded.updated_at
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.setLong(3, System.currentTimeMillis());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save setting " + key, e);
        }
    }
}
