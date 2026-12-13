package com.silentsignals.view;

import com.silentsignals.dao.DataAccessException;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionDraft;
import com.silentsignals.model.WorkflowActionType;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.service.ApplicationService;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.util.PathUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Workflow Builder: create or edit workflows with OPEN_APPLICATION and OPEN_FILE actions. */
public class WorkflowBuilderPage extends BasePage {

    private final WorkflowService workflowService;
    private final ApplicationService applicationService;
    private final Runnable onWorkflowSaved;

    private final Label modeLabel = new Label("Mode: New workflow");
    private final TextField nameField = new TextField();
    private final TextField descriptionField = new TextField();
    private final ComboBox<MonitoredApp> appCombo = new ComboBox<>();
    private final ObservableList<WorkflowActionDraft> draftActions = FXCollections.observableArrayList();
    private final ListView<WorkflowActionDraft> actionListView = new ListView<>(draftActions);
    private final Label hintLabel = new Label();

    private Long editingWorkflowId;
    private Long sourcePatternId;

    public WorkflowBuilderPage(WorkflowService workflowService,
                               ApplicationService applicationService,
                               Runnable onWorkflowSaved) {
        super("Workflow Builder",
                "Build safe, manual workflows using only two action types: Open Application and Open File.");
        this.workflowService = workflowService;
        this.applicationService = applicationService;
        this.onWorkflowSaved = onWorkflowSaved != null ? onWorkflowSaved : () -> {};

        modeLabel.getStyleClass().add("muted");
        hintLabel.getStyleClass().add("muted");
        hintLabel.setWrapText(true);

        VBox detailsCard = buildDetailsCard();
        VBox actionsCard = buildActionsCard();
        VBox.setVgrow(actionsCard, Priority.ALWAYS);

        Button saveBtn = new Button("Save Workflow");
        saveBtn.getStyleClass().add("primary-button");
        saveBtn.setOnAction(e -> handleSave());

        Button resetBtn = new Button("New / Reset");
        resetBtn.setOnAction(e -> resetToBlank());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(10, hintLabel, spacer, resetBtn, saveBtn);
        footer.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(modeLabel, detailsCard, actionsCard, footer);
    }

    private VBox buildDetailsCard() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        nameField.setPromptText("e.g., Java Dev Workspace");
        nameField.setPrefWidth(340);
        descriptionField.setPromptText("Optional description of what this workflow opens");
        descriptionField.setPrefWidth(520);

        grid.add(new Label("Workflow Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Description:"), 0, 1);
        grid.add(descriptionField, 1, 1);

        VBox card = new VBox(10, sectionTitle("1. Workflow Details"), grid);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(14, 16, 14, 16));
        return card;
    }

    private VBox buildActionsCard() {
        appCombo.setPromptText("Choose an application...");
        appCombo.setPrefWidth(260);
        appCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MonitoredApp item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.displayName() + " (" + item.executableName() + ")");
            }
        });
        appCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(MonitoredApp item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.displayName());
            }
        });

        Button addAppBtn = new Button("+ Add Selected App");
        addAppBtn.getStyleClass().add("primary-button");
        addAppBtn.setOnAction(e -> handleAddSelectedApp());

        Button browseAppBtn = new Button("Browse .exe...");
        browseAppBtn.setOnAction(e -> handleBrowseApp());

        Button addFileBtn = new Button("+ Add File...");
        addFileBtn.setOnAction(e -> handleAddFile());

        HBox addBar = new HBox(10, appCombo, addAppBtn, browseAppBtn, addFileBtn);
        addBar.setAlignment(Pos.CENTER_LEFT);

        actionListView.setPlaceholder(new Label("No actions yet. Add an application or file above."));
        actionListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(WorkflowActionDraft item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    int idx = getIndex() + 1;
                    setText(idx + ". " + item.displayLabel());
                }
            }
        });
        VBox.setVgrow(actionListView, Priority.ALWAYS);

        Button moveUpBtn = new Button("Move Up");
        moveUpBtn.setOnAction(e -> moveSelected(-1));

        Button moveDownBtn = new Button("Move Down");
        moveDownBtn.setOnAction(e -> moveSelected(1));

        Button removeBtn = new Button("Remove Action");
        removeBtn.getStyleClass().add("danger-button");
        removeBtn.setOnAction(e -> handleRemoveSelected());

        HBox reorderBar = new HBox(10, moveUpBtn, moveDownBtn, removeBtn);
        reorderBar.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(10, sectionTitle("2. Ordered Actions (executed in order)"), addBar, actionListView, reorderBar);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(14, 16, 14, 16));
        return card;
    }

    @Override
    protected void load() {
        MonitoredApp prevSelection = appCombo.getValue();
        List<MonitoredApp> apps = applicationService.getAll();
        appCombo.setItems(FXCollections.observableArrayList(apps));
        if (prevSelection != null) {
            apps.stream().filter(a -> a.id() == prevSelection.id()).findFirst().ifPresent(appCombo::setValue);
        } else if (!apps.isEmpty()) {
            appCombo.getSelectionModel().selectFirst();
        }
    }

    public void resetToBlank() {
        editingWorkflowId = null;
        sourcePatternId = null;
        modeLabel.setText("Mode: New workflow");
        nameField.clear();
        descriptionField.clear();
        draftActions.clear();
        hintLabel.setText("");
        refresh();
    }

    public void loadFromPattern(PatternSummary pattern, List<PatternEvent> steps) {
        editingWorkflowId = null;
        sourcePatternId = pattern.id();
        modeLabel.setText("Mode: Creating workflow from detected pattern \"" + pattern.name() + "\"");
        nameField.setText(pattern.name());
        descriptionField.setText("Created from detected pattern (" + pattern.explanation() + ")");
        draftActions.setAll(workflowService.draftFromPatternSteps(steps));
        hintLabel.setText("Application launches from the pattern were pre-filled. You can add specific files below.");
        refresh();
    }

    public void loadForEdit(WorkflowDetail detail) {
        editingWorkflowId = detail.id();
        sourcePatternId = detail.sourcePatternId();
        modeLabel.setText("Mode: Editing saved workflow \"" + detail.name() + "\"");
        nameField.setText(detail.name());
        descriptionField.setText(detail.description() != null ? detail.description() : "");

        List<WorkflowActionDraft> drafts = new ArrayList<>();
        for (WorkflowAction action : detail.actions()) {
            if (action.actionType() == WorkflowActionType.OPEN_APPLICATION && action.applicationId() != null) {
                drafts.add(WorkflowActionDraft.openApplication(
                        action.applicationId(),
                        action.appDisplayName() != null ? action.appDisplayName() : "App #" + action.applicationId(),
                        action.appExecutablePath() != null ? action.appExecutablePath() : ""));
            } else if (action.filePath() != null) {
                drafts.add(WorkflowActionDraft.openFile(action.filePath()));
            }
        }
        draftActions.setAll(drafts);
        hintLabel.setText("Edit actions or reorder them, then click Save Workflow.");
        refresh();
    }

    private void handleAddSelectedApp() {
        MonitoredApp selected = appCombo.getValue();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Application Selected",
                    "Pick an application from the dropdown, or click \"Browse .exe...\" to add one.");
            return;
        }
        draftActions.add(WorkflowActionDraft.openApplication(
                selected.id(), selected.displayName(), selected.executablePath()));
    }

    private void handleBrowseApp() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Application Executable");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Applications (*.exe)", "*.exe"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*"));
        File chosen = chooser.showOpenDialog(ownerWindow());
        if (chosen == null) {
            return;
        }
        String normalized = PathUtil.normalizePath(chosen.getAbsolutePath());
        MonitoredApp app = applicationService.getAll().stream()
                .filter(a -> a.executablePath().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseGet(() -> applicationService.addApplication(
                        PathUtil.friendlyAppName(normalized), normalized, MonitorStatus.MONITORED));
        refresh();
        appCombo.setValue(app);
        draftActions.add(WorkflowActionDraft.openApplication(app.id(), app.displayName(), app.executablePath()));
    }

    private void handleAddFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select File to Open");
        File chosen = chooser.showOpenDialog(ownerWindow());
        if (chosen != null) {
            draftActions.add(WorkflowActionDraft.openFile(PathUtil.normalizePath(chosen.getAbsolutePath())));
        }
    }

    private void moveSelected(int delta) {
        int index = actionListView.getSelectionModel().getSelectedIndex();
        if (index < 0) {
            return;
        }
        int target = index + delta;
        if (target < 0 || target >= draftActions.size()) {
            return;
        }
        WorkflowActionDraft item = draftActions.remove(index);
        draftActions.add(target, item);
        actionListView.getSelectionModel().select(target);
        actionListView.refresh();
    }

    private void handleRemoveSelected() {
        int index = actionListView.getSelectionModel().getSelectedIndex();
        if (index >= 0) {
            draftActions.remove(index);
            actionListView.refresh();
        }
    }

    private void handleSave() {
        try {
            if (editingWorkflowId == null) {
                workflowService.createWorkflow(
                        nameField.getText(),
                        descriptionField.getText(),
                        sourcePatternId,
                        List.copyOf(draftActions));
                hintLabel.setText("Workflow saved.");
            } else {
                workflowService.updateWorkflow(
                        editingWorkflowId,
                        nameField.getText(),
                        descriptionField.getText(),
                        List.copyOf(draftActions));
                hintLabel.setText("Workflow updated.");
            }
            resetToBlank();
            onWorkflowSaved.run();
        } catch (IllegalArgumentException | DataAccessException ex) {
            Dialogs.showError(ownerWindow(), "Could Not Save Workflow", ex.getMessage());
        }
    }

    private static Label sectionTitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    private Window ownerWindow() {
        return getScene() != null ? getScene().getWindow() : null;
    }
}
