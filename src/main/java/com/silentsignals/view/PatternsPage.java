package com.silentsignals.view;

import com.silentsignals.model.ActivityType;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.service.PatternService;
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
import java.util.function.Consumer;

/** Interactive Detected Patterns page: scan activity, inspect steps, create workflows or dismiss. */
public class PatternsPage extends BasePage {

    private final PatternService patternService;
    private final Consumer<PatternSummary> onCreateWorkflowFromPattern;

    private final TableView<PatternSummary> table = new TableView<>();
    private final Label statusFeedback = new Label();
    private final Label explanationLabel = new Label("Select a pattern above to inspect its steps and explanation.");
    private final ListView<String> stepsList = new ListView<>();

    public PatternsPage(PatternService patternService,
                        Consumer<PatternSummary> onCreateWorkflowFromPattern) {
        super("Detected Patterns",
                "Recurring workflows that Silent Signals found in your activity. "
                        + "Nothing is ever executed without your approval.");
        this.patternService = patternService;
        this.onCreateWorkflowFromPattern = onCreateWorkflowFromPattern != null
                ? onCreateWorkflowFromPattern
                : p -> {};

        Button scanBtn = new Button("Scan Activity Now");
        scanBtn.getStyleClass().add("primary-button");
        scanBtn.setOnAction(e -> handleScanNow());

        Button createWorkflowBtn = new Button("Create Workflow from Selected");
        createWorkflowBtn.getStyleClass().add("success-button");
        createWorkflowBtn.setOnAction(e -> handleCreateWorkflow());

        Button dismissBtn = new Button("Dismiss Pattern");
        dismissBtn.getStyleClass().add("danger-button");
        dismissBtn.setOnAction(e -> handleDismiss());

        statusFeedback.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, scanBtn, statusFeedback, spacer, createWorkflowBtn, dismissBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableSupport.addColumn(table, "Pattern", 240, PatternSummary::name);
        TableSupport.addColumn(table, "Steps", 65, p -> String.valueOf(p.sequenceLength()));
        TableSupport.addColumn(table, "Repeats", 80, p -> String.valueOf(p.occurrenceCount()));
        TableSupport.addColumn(table, "Score", 65, p -> String.valueOf(p.recurrenceScore()));
        TableSupport.addColumn(table, "Status", 95, PatternSummary::status);
        TableSupport.addColumn(table, "Last detected", 150, p -> DateTimeUtil.formatDateTime(p.lastSeenAt()));
        TableSupport.addColumn(table, "Why it was detected", 320, PatternSummary::explanation);
        TableSupport.configure(table,
                "No patterns detected yet. Record some activity, then click \"Scan Activity Now\".");

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> showDetails(selected));

        explanationLabel.setWrapText(true);
        explanationLabel.getStyleClass().add("muted");
        stepsList.setPlaceholder(new Label("No pattern selected."));
        stepsList.setPrefHeight(130);

        VBox detailCard = new VBox(8,
                sectionHeading("Pattern Steps & Evidence"),
                explanationLabel,
                stepsList);
        detailCard.getStyleClass().add("card");
        detailCard.setPadding(new Insets(14, 16, 14, 16));

        getChildren().addAll(toolbar, table, detailCard);
    }

    @Override
    protected void load() {
        List<PatternSummary> patterns = patternService.getActive(500);
        table.setItems(FXCollections.observableArrayList(patterns));
        if (!patterns.isEmpty() && table.getSelectionModel().getSelectedItem() == null) {
            table.getSelectionModel().selectFirst();
        } else {
            showDetails(table.getSelectionModel().getSelectedItem());
        }
    }

    private void showDetails(PatternSummary selected) {
        if (selected == null) {
            explanationLabel.setText("Select a pattern above to inspect its steps and explanation.");
            stepsList.setItems(FXCollections.observableArrayList());
            return;
        }
        explanationLabel.setText(selected.explanation());
        List<PatternEvent> events = patternService.getSteps(selected.id());
        List<String> lines = new ArrayList<>();
        for (PatternEvent ev : events) {
            String kind = ev.eventType() == ActivityType.APP_LAUNCH ? "Launch app" : "File activity";
            lines.add(ev.position() + ". " + ev.displayLabel() + "  (" + kind + ")");
        }
        stepsList.setItems(FXCollections.observableArrayList(lines));
    }

    private void handleScanNow() {
        int found = patternService.runDetection();
        statusFeedback.setText(found == 0
                ? "Scan complete: no recurring patterns met your threshold yet."
                : "Scan complete: " + found + " recurring pattern(s) evaluated.");
        refresh();
    }

    private void handleCreateWorkflow() {
        PatternSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Pattern Selected", "Select a pattern first.");
            return;
        }
        patternService.acceptPattern(selected.id());
        onCreateWorkflowFromPattern.accept(selected);
    }

    private void handleDismiss() {
        PatternSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Pattern Selected", "Select a pattern to dismiss.");
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Dismiss Pattern",
                "Dismiss \"" + selected.name() + "\"?",
                "Dismissed suggestions will not reappear even if you perform the sequence again.",
                "Dismiss");
        if (confirmed) {
            patternService.dismissPattern(selected.id());
            statusFeedback.setText("Pattern dismissed.");
            refresh();
        }
    }

    private static Label sectionHeading(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    private Window ownerWindow() {
        return getScene() != null ? getScene().getWindow() : null;
    }
}
