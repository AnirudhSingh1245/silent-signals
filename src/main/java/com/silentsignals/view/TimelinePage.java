package com.silentsignals.view;

import com.silentsignals.service.ActivityService;
import javafx.collections.FXCollections;
import javafx.scene.control.Label;

/** Lists recorded activities, newest first. Search, filters and delete come in a later step. */
public class TimelinePage extends BasePage {

    private static final int MAX_ROWS = 500;

    private final ActivityService activityService;
    private final Label summaryLabel = new Label();
    private final ActivityTable table = new ActivityTable(
            "No activity recorded yet. Records will appear here once monitoring is switched on.");

    public TimelinePage(ActivityService activityService) {
        super("Activity Timeline",
                "Application launches and file events, newest first. "
                        + "Search, filters and deletion will be added in a later step.");
        this.activityService = activityService;

        summaryLabel.getStyleClass().add("muted");
        getChildren().addAll(summaryLabel, table);
    }

    @Override
    protected void load() {
        var records = activityService.getRecent(MAX_ROWS);
        table.setItems(FXCollections.observableArrayList(records));
        summaryLabel.setText("Showing " + records.size() + " of " + activityService.countAll() + " activities");
    }
}
