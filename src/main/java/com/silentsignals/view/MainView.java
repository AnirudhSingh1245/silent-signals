package com.silentsignals.view;

import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.PatternService;
import com.silentsignals.service.SettingsService;
import com.silentsignals.service.WorkflowService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** The main window: icon rail on the left, the selected page in the center. */
public class MainView extends BorderPane {

    private final ToggleGroup navigationGroup = new ToggleGroup();
    private final VBox navigationBox = new VBox(8);
    private final Circle statusDot = new Circle(5);
    private final Tooltip statusTooltip = new Tooltip();
    private final SettingsService settingsService;

    public MainView(SettingsService settingsService, ActivityService activityService,
                    PatternService patternService, WorkflowService workflowService,
                    String dataLocation) {
        this.settingsService = settingsService;

        // Keep one button always selected: if the user clicks the selected one, re-select it.
        navigationGroup.selectedToggleProperty().addListener((observable, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
            }
        });

        setLeft(buildRail());

        DashboardPage dashboard = new DashboardPage(
                settingsService, activityService, patternService, workflowService);
        ToggleButton dashboardButton = addPage("Dashboard", "home", dashboard);
        addPage("Activity Timeline", "clock", new TimelinePage(activityService));
        addPage("Detected Patterns", "pulse", new PatternsPage(patternService));
        addPage("Workflow Builder", "plus", new WorkflowBuilderPage());
        addPage("Saved Workflows", "book", new SavedWorkflowsPage(workflowService));
        addPage("Settings and Privacy", "shield", new SettingsPage(settingsService, dataLocation));

        dashboardButton.setSelected(true);
        showPage(dashboard);
    }

    private VBox buildRail() {
        Pane logo = Icons.create("pulse", 26, "#4b8bff");
        VBox.setMargin(logo, new Insets(6, 0, 14, 0));

        navigationBox.setAlignment(Pos.TOP_CENTER);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        statusDot.setFill(Color.web("#6b7aa3"));
        Tooltip.install(statusDot, statusTooltip);
        VBox.setMargin(statusDot, new Insets(0, 0, 10, 0));

        VBox rail = new VBox(8, logo, navigationBox, spacer, statusDot);
        rail.getStyleClass().add("rail");
        rail.setAlignment(Pos.TOP_CENTER);
        rail.setPadding(new Insets(16, 12, 16, 12));
        rail.setMinWidth(68);
        rail.setPrefWidth(68);
        rail.setMaxWidth(68);
        return rail;
    }

    /** Adds an icon button that shows the given page when clicked. */
    private ToggleButton addPage(String label, String iconName, BasePage page) {
        ToggleButton button = new ToggleButton();
        button.setGraphic(Icons.create(iconName, 20, null));
        button.setTooltip(new Tooltip(label));
        button.setAccessibleText(label);
        button.getStyleClass().add("nav-button");
        button.setToggleGroup(navigationGroup);
        button.setMinSize(44, 44);
        button.setPrefSize(44, 44);
        button.setMaxSize(44, 44);
        button.setOnAction(event -> showPage(page));
        navigationBox.getChildren().add(button);
        return button;
    }

    private void showPage(BasePage page) {
        page.refresh();
        setCenter(page);
        refreshStatusDot();
    }

    private void refreshStatusDot() {
        try {
            MonitoringStatus status = settingsService.getMonitoringStatus();
            statusDot.setFill(switch (status) {
                case ACTIVE -> Color.web("#34d399");
                case PAUSED -> Color.web("#f2b84b");
                case NO_CONSENT -> Color.web("#6b7aa3");
            });
            statusTooltip.setText(status.getDescription());
        } catch (RuntimeException e) {
            e.printStackTrace(); // the page itself already shows database errors
        }
    }
}
