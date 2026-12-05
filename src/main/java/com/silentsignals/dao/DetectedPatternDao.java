package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.PatternSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Reads rows from the detected_patterns table. */
public class DetectedPatternDao {

    private final DatabaseManager databaseManager;

    public DetectedPatternDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /** Number of patterns that have not been dismissed. */
    public int countActive() {
        String sql = "SELECT COUNT(*) FROM detected_patterns WHERE status <> 'DISMISSED'";
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not count patterns", e);
        }
    }

    /** Patterns that are not dismissed (suggested or accepted), newest first. */
    public List<PatternSummary> findActive(int limit) {
        return query("WHERE status <> 'DISMISSED'", limit);
    }

    /** Patterns still waiting for the user's decision, newest first. */
    public List<PatternSummary> findSuggested(int limit) {
        return query("WHERE status = 'SUGGESTED'", limit);
    }

    // 'whereClause' is always a fixed text written in this class, never user input.
    private List<PatternSummary> query(String whereClause, int limit) {
        String sql = "SELECT id, name, sequence_length, occurrence_count, recurrence_score, "
                + "last_seen_at, explanation, status FROM detected_patterns "
                + whereClause + " ORDER BY last_seen_at DESC LIMIT ?";
        List<PatternSummary> patterns = new ArrayList<>();

        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    patterns.add(new PatternSummary(
                            resultSet.getLong("id"),
                            resultSet.getString("name"),
                            resultSet.getInt("sequence_length"),
                            resultSet.getInt("occurrence_count"),
                            resultSet.getInt("recurrence_score"),
                            resultSet.getLong("last_seen_at"),
                            resultSet.getString("explanation"),
                            resultSet.getString("status")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read patterns", e);
        }
        return patterns;
    }
}
