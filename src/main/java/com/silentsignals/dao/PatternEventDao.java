package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.PatternEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Reads ordered steps from the pattern_events table. */
public class PatternEventDao {

    private final DatabaseManager databaseManager;

    public PatternEventDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public List<PatternEvent> findByPatternId(long patternId) {
        String sql = """
                SELECT id, pattern_id, position, event_type, event_key,
                       application_id, folder_id, file_extension, display_label
                FROM pattern_events
                WHERE pattern_id = ?
                ORDER BY position ASC
                """;
        List<PatternEvent> events = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, patternId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    long appIdVal = rs.getLong("application_id");
                    Long appId = rs.wasNull() ? null : appIdVal;
                    long folderIdVal = rs.getLong("folder_id");
                    Long folderId = rs.wasNull() ? null : folderIdVal;
                    events.add(new PatternEvent(
                            rs.getLong("id"),
                            rs.getLong("pattern_id"),
                            rs.getInt("position"),
                            ActivityType.valueOf(rs.getString("event_type")),
                            rs.getString("event_key"),
                            appId,
                            folderId,
                            rs.getString("file_extension"),
                            rs.getString("display_label")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load pattern steps", e);
        }
        return events;
    }
}
