package com.silentsignals.view;

import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.model.WorkflowSummary;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.service.workflow.WorkflowExecutor;
import com.silentsignals.service.workflow.WorkflowExecutor.ExecutionResult;
import com.silentsignals.util.DateTimeUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Saved Workflows page: inspect actions, run with confirmation, edit or delete. */
public class SavedWorkflowsPage extends BasePage {

    private final WorkflowService workflowService;
    private final WorkflowExecutor workflowExecutor;
    private final Consumer<WorkflowDetail> onEditWorkflow;
    private final Runnable onNewWorkflow;

    private final TableView<WorkflowSummary> table = new TableView<>();
    private final ListView<String> actionPreviewList = new ListView<>();
    private final Label feedbackLabel = new Label();

    public SavedWorkflowsPage(WorkflowService workflowService,
                              WorkflowExecutor workflowExecutor,
                              Consumer<WorkflowDetail> onEditWorkflow,
                              Runnable onNewWorkflow) {
        super("Saved Workflows",
                "Run, edit, or delete your saved workflows. Every run asks for confirmation first.");
        this.workflowService = workflowService;
        this.workflowExecutor = workflowExecutor;
        this.onEditWorkflow = onEditWorkflow != null ? onEditWorkflow : w -> {};
        this.onNewWorkflow = onNewWorkflow != null ? onNewWorkflow : () -> {};

        Button runBtn = new Button("Run Workflow");
        runBtn.getStyleClass().add("success-button");
        runBtn.setOnAction(e -> handleRun());

        Button editBtn = new Button("Edit in Builder");
        editBtn.getStyleClass().add("primary-button");
        editBtn.setOnAction(e -> handleEdit());

        Button newBtn = new Button("+ New Workflow");
        newBtn.setOnAction(e -> this.onNewWorkflow.run());

        Button deleteBtn = new Button("Delete");
        deleteBtn.getStyleClass().add("danger-button");
        deleteBtn.setOnAction(e -> handleDelete());

        feedbackLabel.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(10, runBtn, editBtn, newBtn, feedbackLabel, spacer, deleteBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableSupport.addColumn(table, "Name", 220, WorkflowSummary::name);
        TableSupport.addColumn(table, "Actions", 75, w -> String.valueOf(w.actionCount()));
        TableSupport.addColumn(table, "Created", 160, w -> DateTimeUtil.formatDateTime(w.createdAt()));
        TableSupport.addColumn(table, "Last run", 160, w -> DateTimeUtil.formatOrDash(w.lastExecutedAt()));
        TableSupport.addColumn(table, "Description", 360,
                w -> w.description() == null ? "" : w.description());
        TableSupport.configure(table, "No workflows saved yet. Create one in Workflow Builder or from a pattern.");

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> showPreview(selected));

        actionPreviewList.setPlaceholder(new Label("Select a workflow above to preview its actions."));
        actionPreviewList.setPrefHeight(140);
        Label previewTitle = new Label("Workflow Actions Preview");
        previewTitle.getStyleClass().add("section-title");
        VBox previewCard = new VBox(8, previewTitle, actionPreviewList);
        previewCard.getStyleClass().add("card");
        previewCard.setPadding(new Insets(14, 16, 14, 16));

        getChildren().addAll(toolbar, table, previewCard);
    }

    @Override
    protected void load() {
        List<WorkflowSummary> all = workflowService.getAll();
        table.setItems(FXCollections.observableArrayList(all));
        if (!all.isEmpty() && table.getSelectionModel().getSelectedItem() == null) {
            table.getSelectionModel().selectFirst();
        } else {
            showPreview(table.getSelectionModel().getSelectedItem());
        }
    }

    private void showPreview(WorkflowSummary selected) {
        if (selected == null) {
            actionPreviewList.setItems(FXCollections.observableArrayList());
            return;
        }
        List<WorkflowAction> actions = workflowService.getActions(selected.id());
        List<String> lines = new ArrayList<>();
        for (WorkflowAction action : actions) {
            lines.add(action.position() + ". " + action.typeLabel() + ": " + action.targetLabel());
        }
        actionPreviewList.setItems(FXCollections.observableArrayList(lines));
    }

    private void handleRun() {
        WorkflowSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Selection", "Select a workflow to run.");
            return;
        }
        Optional<WorkflowDetail> detailOpt = workflowService.getDetail(selected.id());
        if (detailOpt.isEmpty()) {
            refresh();
            return;
        }
        WorkflowDetail detail = detailOpt.get();
        if (!WorkflowExecutionDialog.confirmRun(ownerWindow(), detail)) {
            feedbackLabel.setText("Workflow run cancelled.");
            return;
        }

        ExecutionResult result = workflowExecutor.execute(detail);
        refresh();
        if (result.allSucceeded()) {
            feedbackLabel.setText("Executed \"" + detail.name() + "\" (" + result.succeededCount() + " action(s)).");
        } else {
            Dialogs.showError(ownerWindow(), "Workflow Completed With Errors",
                    "Completed " + result.succeededCount() + " of " + result.totalCount() + " action(s):\n\n"
                            + String.join("\n", result.errors()));
        }
    }

    private void handleEdit() {
        WorkflowSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Selection", "Select a workflow to edit.");
            return;
        }
        workflowService.getDetail(selected.id()).ifPresent(onEditWorkflow);
    }

    private void handleDelete() {
        WorkflowSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Selection", "Select a workflow to delete.");
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Delete Workflow",
                "Delete \"" + selected.name() + "\"?",
                "This deletes the saved workflow and its actions. Recorded activity history is not affected.",
                "Delete");
        if (confirmed) {
            workflowService.delete(selected.id());
            feedbackLabel.setText("Deleted workflow: " + selected.name());
            refresh();
        }
    }

    private Window ownerWindow() {
        return getScene() != null ? getScene().getWindow() : null;
    }
}
