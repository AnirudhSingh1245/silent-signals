package com.silentsignals.view;

import com.silentsignals.model.ActivityFilter;
import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.ApplicationService;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;

import java.util.List;

/** Interactive Activity Timeline: filter by date/type/application, search, and delete history. */
public class TimelinePage extends BasePage {

    private static final int MAX_ROWS = 500;

    private record TypeOption(String label, ActivityType type) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record AppOption(String label, Long applicationId) {
        @Override
        public String toString() {
            return label;
        }
    }

    private final ActivityService activityService;
    private final ApplicationService applicationService;

    private final TextField searchField = new TextField();
    private final DatePicker fromDatePicker = new DatePicker();
    private final DatePicker toDatePicker = new DatePicker();
    private final ComboBox<TypeOption> typeCombo = new ComboBox<>();
    private final ComboBox<AppOption> appCombo = new ComboBox<>();
    private final Label summaryLabel = new Label();
    private final ActivityTable table = new ActivityTable(
            "No activity matches your filters yet. Records appear once monitoring is active.");

    public TimelinePage(ActivityService activityService, ApplicationService applicationService) {
        super("Activity Timeline",
                "Browse, filter, search, and delete recorded application launches and file events.");
        this.activityService = activityService;
        this.applicationService = applicationService;

        searchField.setPromptText("Search app or file name...");
        searchField.setPrefWidth(220);
        searchField.textProperty().addListener((obs, oldV, newV) -> refresh());

        fromDatePicker.setPromptText("From date");
        fromDatePicker.setPrefWidth(130);
        fromDatePicker.valueProperty().addListener((obs, oldV, newV) -> refresh());

        toDatePicker.setPromptText("To date");
        toDatePicker.setPrefWidth(130);
        toDatePicker.valueProperty().addListener((obs, oldV, newV) -> refresh());

        typeCombo.setItems(FXCollections.observableArrayList(
                new TypeOption("All types", null),
                new TypeOption("App launched", ActivityType.APP_LAUNCH),
                new TypeOption("File created", ActivityType.FILE_CREATED),
                new TypeOption("File modified", ActivityType.FILE_MODIFIED),
                new TypeOption("File deleted", ActivityType.FILE_DELETED)));
        typeCombo.getSelectionModel().selectFirst();
        typeCombo.valueProperty().addListener((obs, oldV, newV) -> refresh());

        appCombo.setPrefWidth(170);
        appCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (!updatingApps) {
                refresh();
            }
        });

        Button resetBtn = new Button("Reset");
        resetBtn.setOnAction(e -> handleResetFilters());

        HBox filterBar = new HBox(10, searchField, fromDatePicker, toDatePicker, typeCombo, appCombo, resetBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        Button deleteSelectedBtn = new Button("Delete Selected");
        deleteSelectedBtn.getStyleClass().add("danger-button");
        deleteSelectedBtn.setOnAction(e -> handleDeleteSelected());

        Button clearAllBtn = new Button("Clear All History");
        clearAllBtn.getStyleClass().add("danger-button");
        clearAllBtn.setOnAction(e -> handleClearAll());

        summaryLabel.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actionRow = new HBox(10, summaryLabel, spacer, deleteSelectedBtn, clearAllBtn);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(filterBar, actionRow, table);
    }

    private boolean updatingApps;

    @Override
    protected void load() {
        reloadApplicationOptions();

        ActivityFilter filter = new ActivityFilter(
                fromDatePicker.getValue(),
                toDatePicker.getValue(),
                typeCombo.getValue() != null ? typeCombo.getValue().type() : null,
                appCombo.getValue() != null ? appCombo.getValue().applicationId() : null,
                searchField.getText());

        List<ActivityRecord> records = activityService.search(filter, MAX_ROWS);
        int matchingCount = activityService.countMatching(filter);
        int totalCount = activityService.countAll();

        table.setItems(FXCollections.observableArrayList(records));
        summaryLabel.setText("Showing " + records.size() + " of " + matchingCount
                + " matching (" + totalCount + " total recorded)");
    }

    private void reloadApplicationOptions() {
        updatingApps = true;
        try {
            Long selectedAppId = appCombo.getValue() != null ? appCombo.getValue().applicationId() : null;
            List<AppOption> options = new java.util.ArrayList<>();
            options.add(new AppOption("All applications", null));
            for (MonitoredApp app : applicationService.getAll()) {
                options.add(new AppOption(app.displayName(), app.id()));
            }
            appCombo.setItems(FXCollections.observableArrayList(options));
            AppOption match = options.stream()
                    .filter(o -> java.util.Objects.equals(o.applicationId(), selectedAppId))
                    .findFirst()
                    .orElse(options.get(0));
            appCombo.setValue(match);
        } finally {
            updatingApps = false;
        }
    }

    private void handleResetFilters() {
        searchField.clear();
        fromDatePicker.setValue(null);
        toDatePicker.setValue(null);
        typeCombo.getSelectionModel().selectFirst();
        if (!appCombo.getItems().isEmpty()) {
            appCombo.getSelectionModel().selectFirst();
        }
        refresh();
    }

    private void handleDeleteSelected() {
        ActivityRecord selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Dialogs.showInfo(ownerWindow(), "No Selection", "Select an activity row to delete.");
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Delete Activity Entry",
                "Delete this activity record?",
                selected.typeLabel() + ": " + selected.subject(),
                "Delete");
        if (confirmed) {
            activityService.deleteById(selected.id());
            refresh();
        }
    }

    private void handleClearAll() {
        int total = activityService.countAll();
        if (total == 0) {
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Clear All Activity History",
                "Delete all " + total + " activity records?",
                "This permanently removes your entire activity log.",
                "Delete All");
        if (confirmed) {
            activityService.clearAll();
            refresh();
        }
    }

    private Window ownerWindow() {
        return getScene() != null ? getScene().getWindow() : null;
    }
}
