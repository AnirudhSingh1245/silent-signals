package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.WorkflowSummary;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Reads rows from the workflows table. */
public class WorkflowDao {

    private final DatabaseManager databaseManager;

    public WorkflowDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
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
}
