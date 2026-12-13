package com.silentsignals.view;

import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.model.WorkflowSummary;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.PatternService;
import com.silentsignals.service.SettingsService;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.util.DateTimeUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The dashboard: stat tiles, workflow map, charts, suggestions and recent activity. */
public class DashboardPage extends BasePage {

    private static final int CHART_DAYS = 7;

    private final SettingsService settingsService;
    private final ActivityService activityService;
    private final PatternService patternService;
    private final WorkflowService workflowService;
    private final Runnable onConfigChanged;

    private final StatusIndicator statusPill = new StatusIndicator();
    private final Button monitorActionButton = new Button();
    private final StatCard activityCard = new StatCard("Activities", "pulse", "#a78bfa");
    private final StatCard patternCard = new StatCard("Patterns", "flow", "#4b8bff");
    private final StatCard workflowCard = new StatCard("Workflows", "book", "#2dd4a0");
    private final StatCard statusCard = new StatCard("Monitoring", "shield", "#8b6cff");

    private final WorkflowMapPane mapPane = new WorkflowMapPane();
    private final ComboBox<WorkflowSummary> workflowPicker = new ComboBox<>();
    private final TableView<PatternSummary> patternTable = new TableView<>();
    private final ActivityMixChart mixChart = new ActivityMixChart();
    private final DayBars dayBars = new DayBars();
    private final ListView<String> suggestionList = new ListView<>();
    private final ListView<String> recentList = new ListView<>();

    public DashboardPage(SettingsService settingsService, ActivityService activityService,
                         PatternService patternService, WorkflowService workflowService,
                         Runnable onConfigChanged) {
        super("Dashboard", "What Silent Signals has recorded and discovered on this computer.");
        this.settingsService = settingsService;
        this.activityService = activityService;
        this.patternService = patternService;
        this.workflowService = workflowService;
        this.onConfigChanged = onConfigChanged != null ? onConfigChanged : () -> {};

        monitorActionButton.getStyleClass().add("primary-button");
        monitorActionButton.setOnAction(e -> handleMonitorAction());

        Button scanPatternsButton = new Button("Scan Patterns");
        scanPatternsButton.setOnAction(e -> {
            patternService.runDetection();
            refresh();
        });

        // Put the status pill and action buttons on the same row as the title.
        Node titleLabel = getChildren().remove(0);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox header = new HBox(10, titleLabel, headerSpacer, statusPill, scanPatternsButton, monitorActionButton);
        header.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(0, header);

        // Tables and lists with muted empty-state messages
        TableSupport.addColumn(patternTable, "Pattern", 180, PatternSummary::name);
        TableSupport.addColumn(patternTable, "Repeats", 70, p -> String.valueOf(p.occurrenceCount()));
        TableSupport.addColumn(patternTable, "Score", 60, p -> String.valueOf(p.recurrenceScore()));
        TableSupport.configure(patternTable, "No patterns yet.");
        patternTable.setPlaceholder(mutedLabel("No patterns yet."));
        patternTable.getSelectionModel().selectedItemProperty().addListener((obs, oldV, selected) -> {
            if (selected != null) {
                mapPane.setFlow(selected, patternService.getSteps(selected.id()));
            }
        });
        suggestionList.setPlaceholder(
                mutedLabel("No suggestions yet. They appear after enough activity is recorded."));
        recentList.setPlaceholder(mutedLabel("No activity recorded yet."));

        workflowPicker.setPromptText("Choose a saved workflow");
        workflowPicker.setMaxWidth(280);
        workflowPicker.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(WorkflowSummary workflow) {
                return workflow == null ? "" : workflow.name();
            }

            @Override
            public WorkflowSummary fromString(String value) {
                return null;
            }
        });
        workflowPicker.setOnAction(e -> {
            WorkflowSummary selected = workflowPicker.getValue();
            if (selected != null) {
                workflowService.getDetail(selected.id()).ifPresent(mapPane::setWorkflow);
            }
        });
        Label mapPickerLabel = new Label("Saved workflow");
        mapPickerLabel.getStyleClass().add("muted");
        HBox mapToolbar = new HBox(10, mapPickerLabel, workflowPicker);
        mapToolbar.setAlignment(Pos.CENTER_LEFT);

        // Main column: stat tiles, map, bottom row
        HBox statsRow = new HBox(14, activityCard, patternCard, workflowCard, statusCard);

        VBox patternsCard = card("Detected patterns", patternTable);
        VBox mixCard = card("Activity mix", mixChart);
        VBox daysCard = card("Activity per day", dayBars);
        patternsCard.setPrefWidth(360);
        mixCard.setPrefWidth(250);
        daysCard.setPrefWidth(250);
        HBox.setHgrow(patternsCard, Priority.ALWAYS);
        HBox.setHgrow(mixCard, Priority.ALWAYS);
        HBox.setHgrow(daysCard, Priority.ALWAYS);
        HBox bottomRow = new HBox(16, patternsCard, mixCard, daysCard);
        bottomRow.setMinHeight(190);
        bottomRow.setPrefHeight(190);
        bottomRow.setMaxHeight(190);

        VBox mainColumn = new VBox(10, statsRow, mapToolbar, mapPane, bottomRow);
        VBox.setVgrow(mapPane, Priority.ALWAYS);
        HBox.setHgrow(mainColumn, Priority.ALWAYS);

        // Right column: suggestions and recent activity
        VBox suggestionsCard = card("Workflow suggestions", suggestionList);
        suggestionsCard.setMinHeight(170);
        suggestionsCard.setPrefHeight(170);
        VBox recentCard = card("Recent activity", recentList);
        VBox.setVgrow(recentCard, Priority.ALWAYS);
        VBox rightColumn = new VBox(16, suggestionsCard, recentCard);
        rightColumn.setMinWidth(300);
        rightColumn.setPrefWidth(300);
        rightColumn.setMaxWidth(300);

        HBox body = new HBox(16, mainColumn, rightColumn);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().add(body);
    }

    @Override
    protected void load() {
        MonitoringStatus status = settingsService.getMonitoringStatus();
        statusPill.update(status);
        statusCard.setValue(status.getShortLabel());
        monitorActionButton.setText(switch (status) {
            case NO_CONSENT -> "Set up monitoring";
            case ACTIVE -> "Pause";
            case PAUSED -> "Resume";
        });
        activityCard.setValue(String.valueOf(activityService.countAll()));
        patternCard.setValue(String.valueOf(patternService.countActive()));
        workflowCard.setValue(String.valueOf(workflowService.countAll()));

        List<PatternSummary> activePatterns = patternService.getActive(5);
        patternTable.setItems(FXCollections.observableArrayList(activePatterns));
        List<WorkflowSummary> savedWorkflows = workflowService.getAll();
        workflowPicker.setItems(FXCollections.observableArrayList(savedWorkflows));
        workflowPicker.setDisable(savedWorkflows.isEmpty());
        workflowPicker.setVisible(activePatterns.isEmpty());
        workflowPicker.setManaged(activePatterns.isEmpty());

        if (activePatterns.isEmpty()) {
            WorkflowSummary selectedWorkflow = workflowPicker.getValue();
            long selectedWorkflowId = selectedWorkflow == null ? -1 : selectedWorkflow.id();
            if (selectedWorkflow == null || savedWorkflows.stream()
                    .noneMatch(workflow -> workflow.id() == selectedWorkflowId)) {
                selectedWorkflow = savedWorkflows.isEmpty() ? null : savedWorkflows.get(0);
                workflowPicker.setValue(selectedWorkflow);
            }
            if (selectedWorkflow == null) {
                mapPane.clearFlow();
            } else {
                workflowService.getDetail(selectedWorkflow.id()).ifPresentOrElse(
                        mapPane::setWorkflow, mapPane::clearFlow);
            }
        } else {
            WorkflowSummary selectedWorkflow = workflowPicker.getValue();
            if (selectedWorkflow != null) {
                workflowPicker.setValue(null);
            }
            PatternSummary selected = patternTable.getSelectionModel().getSelectedItem();
            PatternSummary toShow = (selected != null && activePatterns.stream().anyMatch(p -> p.id() == selected.id()))
                    ? selected
                    : activePatterns.get(0);
            mapPane.setFlow(toShow, patternService.getSteps(toShow.id()));
        }
        mixChart.setValues(activityService.countAppLaunches(), activityService.countFileEvents());
        dayBars.setCounts(activityService.getDailyCounts(CHART_DAYS), lastDayNames(CHART_DAYS));

        List<String> suggestionLines = patternService.getRecentSuggestions(6).stream()
                .map(p -> p.name() + "\nScore " + p.recurrenceScore()
                        + " \u00B7 seen " + p.occurrenceCount() + " times")
                .toList();
        suggestionList.setItems(FXCollections.observableArrayList(suggestionLines));

        List<String> recentLines = new ArrayList<>();
        for (ActivityRecord record : activityService.getRecent(8)) {
            recentLines.add(record.subject() + "\n" + record.typeLabel()
                    + " \u00B7 " + DateTimeUtil.formatDateTime(record.occurredAt()));
        }
        recentList.setItems(FXCollections.observableArrayList(recentLines));
    }

    private void handleMonitorAction() {
        MonitoringStatus status = settingsService.getMonitoringStatus();
        if (status == MonitoringStatus.NO_CONSENT) {
            Optional<Boolean> consent = ConsentDialog.show(getScene() != null ? getScene().getWindow() : null);
            if (consent.isPresent()) {
                settingsService.grantConsent(consent.get());
                refresh();
                onConfigChanged.run();
            }
        } else {
            settingsService.setMonitoringEnabled(status != MonitoringStatus.ACTIVE);
            refresh();
            onConfigChanged.run();
        }
    }

    /** Short English day names for the last 'days' days, oldest first. */
    private static List<String> lastDayNames(int days) {
        List<String> names = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int offset = days - 1; offset >= 0; offset--) {
            names.add(today.minusDays(offset).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
        }
        return names;
    }

    private static Label mutedLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        label.setWrapText(true);
        label.setAlignment(Pos.CENTER);
        return label;
    }

    /** A rounded panel with a heading and content that fills the rest of the panel. */
    private static VBox card(String heading, Node content) {
        Label headingLabel = new Label(heading);
        headingLabel.getStyleClass().add("section-title");
        VBox box = new VBox(10, headingLabel, content);
        box.getStyleClass().add("panel");
        box.setPadding(new Insets(16, 18, 16, 18));
        box.setMinWidth(0);
        VBox.setVgrow(content, Priority.ALWAYS);
        return box;
    }
}
