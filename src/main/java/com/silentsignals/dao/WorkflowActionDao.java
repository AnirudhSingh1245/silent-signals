package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionDraft;
import com.silentsignals.model.WorkflowActionType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Reads and writes rows in the workflow_actions table. */
public class WorkflowActionDao {

    private final DatabaseManager databaseManager;

    public WorkflowActionDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    public List<WorkflowAction> findByWorkflowId(long workflowId) {
        String sql = """
                SELECT wa.id, wa.workflow_id, wa.position, wa.action_type,
                       wa.application_id, app.display_name, app.executable_path,
                       wa.file_path
                FROM workflow_actions wa
                LEFT JOIN applications app ON app.id = wa.application_id
                WHERE wa.workflow_id = ?
                ORDER BY wa.position ASC
                """;
        List<WorkflowAction> actions = new ArrayList<>();
        try (Connection connection = databaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, workflowId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    long appIdVal = rs.getLong("application_id");
                    Long appId = rs.wasNull() ? null : appIdVal;
                    actions.add(new WorkflowAction(
                            rs.getLong("id"),
                            rs.getLong("workflow_id"),
                            rs.getInt("position"),
                            WorkflowActionType.valueOf(rs.getString("action_type")),
                            appId,
                            rs.getString("display_name"),
                            rs.getString("executable_path"),
                            rs.getString("file_path")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load workflow actions", e);
        }
        return actions;
    }

    /** Replaces all actions for a workflow inside an existing transaction. */
    void replaceActions(Connection connection, long workflowId, List<WorkflowActionDraft> actions)
            throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM workflow_actions WHERE workflow_id = ?")) {
            delete.setLong(1, workflowId);
            delete.executeUpdate();
        }

        String insertSql = """
                INSERT INTO workflow_actions (workflow_id, position, action_type, application_id, file_path)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (int i = 0; i < actions.size(); i++) {
                WorkflowActionDraft draft = actions.get(i);
                insert.setLong(1, workflowId);
                insert.setInt(2, i + 1);
                insert.setString(3, draft.actionType().name());
                if (draft.actionType() == WorkflowActionType.OPEN_APPLICATION) {
                    insert.setLong(4, draft.applicationId());
                    insert.setNull(5, Types.VARCHAR);
                } else {
                    insert.setNull(4, Types.INTEGER);
                    insert.setString(5, draft.filePath());
                }
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }
}
