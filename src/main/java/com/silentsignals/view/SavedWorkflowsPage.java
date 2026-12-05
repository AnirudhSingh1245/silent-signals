package com.silentsignals.view;

import com.silentsignals.model.WorkflowSummary;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.util.DateTimeUtil;
import javafx.collections.FXCollections;
import javafx.scene.control.TableView;

/** Lists saved workflows. Run, edit and delete buttons come in a later step. */
public class SavedWorkflowsPage extends BasePage {

    private final WorkflowService workflowService;
    private final TableView<WorkflowSummary> table = new TableView<>();

    public SavedWorkflowsPage(WorkflowService workflowService) {
        super("Saved Workflows",
                "Workflows you have created. Running, editing and deleting will be added in a later step.");
        this.workflowService = workflowService;

        TableSupport.addColumn(table, "Name", 220, WorkflowSummary::name);
        TableSupport.addColumn(table, "Actions", 80, w -> String.valueOf(w.actionCount()));
        TableSupport.addColumn(table, "Created", 160, w -> DateTimeUtil.formatDateTime(w.createdAt()));
        TableSupport.addColumn(table, "Last run", 160, w -> DateTimeUtil.formatOrDash(w.lastExecutedAt()));
        TableSupport.addColumn(table, "Description", 400,
                w -> w.description() == null ? "" : w.description());
        TableSupport.configure(table, "No workflows saved yet.");

        getChildren().add(table);
    }

    @Override
    protected void load() {
        table.setItems(FXCollections.observableArrayList(workflowService.getAll()));
    }
}
