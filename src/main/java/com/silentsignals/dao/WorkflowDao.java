package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionDraft;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.model.WorkflowSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads and writes rows in the workflows table. */
public class WorkflowDao {

    private final DatabaseManager databaseManager;
    private final WorkflowActionDao actionDao;

    public WorkflowDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
        this.actionDao = new WorkflowActionDao(databaseManager);
    }

    public int countAll() {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM workflows")) {
            return resultSet.next() ? resultSet.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not count workflows", e);
        }
    }

    /** Returns all workflows sorted by name. */
    public List<WorkflowSummary> findAll() {
        String sql = """
                SELECT w.id, w.name, w.description, w.created_at, w.last_executed_at,
                       (SELECT COUNT(*) FROM workflow_actions wa WHERE wa.workflow_id = w.id) AS action_count
                FROM workflows w
                ORDER BY w.name COLLATE NOCASE
                """;
        List<WorkflowSummary> workflows = new ArrayList<>();

        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                long lastExecuted = resultSet.getLong("last_executed_at");
                Long lastExecutedOrNull = resultSet.wasNull() ? null : lastExecuted;

                workflows.add(new WorkflowSummary(
                        resultSet.getLong("id"),
                        resultSet.getString("name"),
                        resultSet.getString("description"),
                        resultSet.getInt("action_count"),
                        resultSet.getLong("created_at"),
                        lastExecutedOrNull));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read workflows", e);
        }
        return workflows;
    }

    public Optional<WorkflowDetail> findDetail(long workflowId) {
        String sql = """
                SELECT id, name, description, source_pattern_id, created_at, last_executed_at
                FROM workflows
                WHERE id = ?
                """;
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, workflowId);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                long srcVal = rs.getLong("source_pattern_id");
                Long sourcePatternId = rs.wasNull() ? null : srcVal;
                long lastExecVal = rs.getLong("last_executed_at");
                Long lastExecutedAt = rs.wasNull() ? null : lastExecVal;
                List<WorkflowAction> actions = actionDao.findByWorkflowId(workflowId);
                return Optional.of(new WorkflowDetail(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("description"),
                        sourcePatternId,
                        rs.getLong("created_at"),
                        lastExecutedAt,
                        actions));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load workflow details", e);
        }
    }

    public long createWorkflow(String name, String description, Long sourcePatternId,
                               List<WorkflowActionDraft> actions) {
        String sql = """
                INSERT INTO workflows (name, description, source_pattern_id, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        long now = System.currentTimeMillis();
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                if (description != null && !description.isBlank()) {
                    ps.setString(2, description.trim());
                } else {
                    ps.setNull(2, Types.VARCHAR);
                }
                if (sourcePatternId != null) {
                    ps.setLong(3, sourcePatternId);
                } else {
                    ps.setNull(3, Types.INTEGER);
                }
                ps.setLong(4, now);
                ps.setLong(5, now);
                ps.executeUpdate();

                long workflowId;
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Insert did not return workflow id");
                    }
                    workflowId = keys.getLong(1);
                }
                actionDao.replaceActions(connection, workflowId, actions);
                connection.commit();
                return workflowId;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE constraint failed")) {
                throw new DataAccessException("A workflow named \"" + name + "\" already exists.", e);
            }
            throw new DataAccessException("Could not save workflow", e);
        }
    }

    public void updateWorkflow(long workflowId, String name, String description,
                               List<WorkflowActionDraft> actions) {
        String sql = """
                UPDATE workflows
                SET name = ?, description = ?, updated_at = ?
                WHERE id = ?
                """;
        long now = System.currentTimeMillis();
        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, name);
                if (description != null && !description.isBlank()) {
                    ps.setString(2, description.trim());
                } else {
                    ps.setNull(2, Types.VARCHAR);
                }
                ps.setLong(3, now);
                ps.setLong(4, workflowId);
                ps.executeUpdate();
                actionDao.replaceActions(connection, workflowId, actions);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE constraint failed")) {
                throw new DataAccessException("A workflow named \"" + name + "\" already exists.", e);
            }
            throw new DataAccessException("Could not update workflow", e);
        }
    }

    public void markExecuted(long workflowId, long executedAt) {
        String sql = "UPDATE workflows SET last_executed_at = ?, updated_at = ? WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, executedAt);
            ps.setLong(2, executedAt);
            ps.setLong(3, workflowId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update workflow execution timestamp", e);
        }
    }

    public void deleteById(long workflowId) {
        String sql = "DELETE FROM workflows WHERE id = ?";
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, workflowId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete workflow", e);
        }
    }
}
