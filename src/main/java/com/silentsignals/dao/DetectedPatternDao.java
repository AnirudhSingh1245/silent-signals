package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.PatternStatus;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.service.pattern.PatternCandidate;
import com.silentsignals.service.pattern.SequenceSimilarity;
import com.silentsignals.service.pattern.TokenizedEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads and writes rows in the detected_patterns and pattern_events tables. */
public class DetectedPatternDao {

    private record StoredPatternKeys(long id, String fingerprint, PatternStatus status, List<String> eventKeys) {
    }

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
        return query("WHERE status <> 'DISMISSED'", "recurrence_score DESC, last_seen_at DESC", limit);
    }

    /** Patterns still waiting for the user's decision, newest first. */
    public List<PatternSummary> findSuggested(int limit) {
        return query("WHERE status = 'SUGGESTED'", "last_seen_at DESC", limit);
    }

    public void updateStatus(long patternId, PatternStatus status) {
        String sql = "UPDATE detected_patterns SET status = ?, updated_at = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setLong(2, System.currentTimeMillis());
            statement.setLong(3, patternId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update pattern status", e);
        }
    }

    /**
     * Persists detected candidates into detected_patterns and pattern_events:
     * - exact fingerprint match updates metrics while preserving status (SUGGESTED/ACCEPTED/DISMISSED)
     * - near-duplicate (LCS similarity >= 0.8) updates existing SUGGESTED pattern or respects DISMISSED/ACCEPTED
     * - novel sequences insert as SUGGESTED.
     */
    public void upsertCandidates(List<PatternCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);
            try {
                List<StoredPatternKeys> existing = loadStoredPatternKeys(connection);
                Map<String, StoredPatternKeys> byFingerprint = new HashMap<>();
                for (StoredPatternKeys item : existing) {
                    byFingerprint.put(item.fingerprint(), item);
                }

                for (PatternCandidate candidate : candidates) {
                    StoredPatternKeys exactMatch = byFingerprint.get(candidate.fingerprint());
                    if (exactMatch != null) {
                        updatePatternMetrics(connection, exactMatch.id(), candidate, now);
                        continue;
                    }

                    StoredPatternKeys similarMatch = findSimilar(existing, candidate.eventKeys());
                    if (similarMatch != null) {
                        if (similarMatch.status() == PatternStatus.SUGGESTED) {
                            updatePatternMetrics(connection, similarMatch.id(), candidate, now);
                        }
                        continue;
                    }

                    long newId = insertPattern(connection, candidate, now);
                    insertPatternEvents(connection, newId, candidate.steps());
                    StoredPatternKeys inserted = new StoredPatternKeys(
                            newId, candidate.fingerprint(), PatternStatus.SUGGESTED, candidate.eventKeys());
                    existing.add(inserted);
                    byFingerprint.put(inserted.fingerprint(), inserted);
                }

                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save detected patterns", e);
        }
    }

    private StoredPatternKeys findSimilar(List<StoredPatternKeys> existing, List<String> candidateKeys) {
        for (StoredPatternKeys stored : existing) {
            if (SequenceSimilarity.areSimilar(stored.eventKeys(), candidateKeys)) {
                return stored;
            }
        }
        return null;
    }

    private List<StoredPatternKeys> loadStoredPatternKeys(Connection connection) throws SQLException {
        String patternsSql = "SELECT id, fingerprint, status FROM detected_patterns";
        String eventsSql = "SELECT pattern_id, event_key FROM pattern_events ORDER BY pattern_id, position ASC";

        Map<Long, List<String>> keysByPattern = new HashMap<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(eventsSql)) {
            while (rs.next()) {
                keysByPattern.computeIfAbsent(rs.getLong("pattern_id"), k -> new ArrayList<>())
                        .add(rs.getString("event_key"));
            }
        }

        List<StoredPatternKeys> list = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(patternsSql)) {
            while (rs.next()) {
                long id = rs.getLong("id");
                list.add(new StoredPatternKeys(
                        id,
                        rs.getString("fingerprint"),
                        PatternStatus.valueOf(rs.getString("status")),
                        keysByPattern.getOrDefault(id, List.of())));
            }
        }
        return list;
    }

    private void updatePatternMetrics(Connection connection, long patternId,
                                      PatternCandidate candidate, long now) throws SQLException {
        String sql = """
                UPDATE detected_patterns
                SET occurrence_count = ?, confidence = ?, frequency_per_week = ?,
                    recurrence_score = ?, first_seen_at = ?, last_seen_at = ?,
                    explanation = ?, updated_at = ?
                WHERE id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, candidate.occurrenceCount());
            ps.setDouble(2, candidate.confidence());
            ps.setDouble(3, candidate.frequencyPerWeek());
            ps.setInt(4, candidate.recurrenceScore());
            ps.setLong(5, candidate.firstSeenAt());
            ps.setLong(6, candidate.lastSeenAt());
            ps.setString(7, candidate.explanation());
            ps.setLong(8, now);
            ps.setLong(9, patternId);
            ps.executeUpdate();
        }
    }

    private long insertPattern(Connection connection, PatternCandidate candidate, long now) throws SQLException {
        String sql = """
                INSERT INTO detected_patterns (
                    fingerprint, name, sequence_length, occurrence_count,
                    confidence, frequency_per_week, recurrence_score,
                    first_seen_at, last_seen_at, explanation, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'SUGGESTED', ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, candidate.fingerprint());
            ps.setString(2, candidate.name());
            ps.setInt(3, candidate.steps().size());
            ps.setInt(4, candidate.occurrenceCount());
            ps.setDouble(5, candidate.confidence());
            ps.setDouble(6, candidate.frequencyPerWeek());
            ps.setInt(7, candidate.recurrenceScore());
            ps.setLong(8, candidate.firstSeenAt());
            ps.setLong(9, candidate.lastSeenAt());
            ps.setString(10, candidate.explanation());
            ps.setLong(11, now);
            ps.setLong(12, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new SQLException("Insert did not return pattern id");
        }
    }

    private void insertPatternEvents(Connection connection, long patternId,
                                     List<TokenizedEvent> steps) throws SQLException {
        String sql = """
                INSERT INTO pattern_events (
                    pattern_id, position, event_type, event_key,
                    application_id, folder_id, file_extension, display_label)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < steps.size(); i++) {
                TokenizedEvent step = steps.get(i);
                ps.setLong(1, patternId);
                ps.setInt(2, i + 1);
                ps.setString(3, step.eventType().name());
                ps.setString(4, step.eventKey());
                if (step.applicationId() != null) {
                    ps.setLong(5, step.applicationId());
                } else {
                    ps.setNull(5, Types.INTEGER);
                }
                if (step.folderId() != null) {
                    ps.setLong(6, step.folderId());
                } else {
                    ps.setNull(6, Types.INTEGER);
                }
                if (step.fileExtension() != null) {
                    ps.setString(7, step.fileExtension());
                } else {
                    ps.setNull(7, Types.VARCHAR);
                }
                ps.setString(8, step.displayLabel());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // 'whereClause' and 'orderBy' are fixed literals in this class, never user input.
    private List<PatternSummary> query(String whereClause, String orderBy, int limit) {
        String sql = "SELECT id, name, sequence_length, occurrence_count, recurrence_score, "
                + "last_seen_at, explanation, status FROM detected_patterns "
                + whereClause + " ORDER BY " + orderBy + " LIMIT ?";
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
