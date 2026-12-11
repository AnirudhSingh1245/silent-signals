package com.silentsignals;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.dao.DetectedPatternDao;
import com.silentsignals.dao.MonitoredFolderDao;
import com.silentsignals.dao.PatternEventDao;
import com.silentsignals.dao.SettingsDao;
import com.silentsignals.dao.WorkflowActionDao;
import com.silentsignals.dao.WorkflowDao;
import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.ApplicationService;
import com.silentsignals.service.FolderService;
import com.silentsignals.service.PatternService;
import com.silentsignals.service.SettingsService;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.service.monitoring.AppMonitorService;
import com.silentsignals.service.monitoring.FileMonitorService;
import com.silentsignals.service.monitoring.MonitoringCoordinator;
import com.silentsignals.service.workflow.WorkflowExecutor;
import com.silentsignals.view.MainView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.concurrent.atomic.AtomicBoolean;

/** JavaFX entry point for Silent Signals. */
public class App extends Application {

    private MonitoringCoordinator monitoringCoordinator;

    @Override
    public void start(Stage stage) {
        Parent root;
        try {
            DatabaseManager databaseManager = DatabaseManager.createDefault();
            new SchemaInitializer(databaseManager).initialize();

            SettingsDao settingsDao = new SettingsDao(databaseManager);
            ApplicationDao applicationDao = new ApplicationDao(databaseManager);
            MonitoredFolderDao folderDao = new MonitoredFolderDao(databaseManager);
            ActivityLogDao activityLogDao = new ActivityLogDao(databaseManager);

            SettingsService settingsService = new SettingsService(settingsDao);
            ApplicationService applicationService = new ApplicationService(applicationDao);
            FolderService folderService = new FolderService(folderDao);
            ActivityService activityService = new ActivityService(activityLogDao);
            PatternService patternService = new PatternService(
                    new DetectedPatternDao(databaseManager),
                    new PatternEventDao(databaseManager),
                    activityLogDao,
                    settingsService);
            WorkflowService workflowService = new WorkflowService(
                    new WorkflowDao(databaseManager),
                    new WorkflowActionDao(databaseManager),
                    applicationDao);
            WorkflowExecutor workflowExecutor = new WorkflowExecutor(workflowService);

            final MainView[] viewHolder = new MainView[1];
            AtomicBoolean refreshQueued = new AtomicBoolean(false);
            Runnable refreshUiOnActivity = () -> {
                if (refreshQueued.compareAndSet(false, true)) {
                    Platform.runLater(() -> {
                        refreshQueued.set(false);
                        if (viewHolder[0] != null) {
                            viewHolder[0].refreshCurrentPage();
                        }
                    });
                }
            };

            AppMonitorService appMonitor = new AppMonitorService(applicationDao, activityLogDao, refreshUiOnActivity);
            FileMonitorService fileMonitor = new FileMonitorService(folderDao, activityLogDao, refreshUiOnActivity);
            monitoringCoordinator = new MonitoringCoordinator(settingsService, appMonitor, fileMonitor);

            MainView mainView = new MainView(
                    settingsService,
                    applicationService,
                    folderService,
                    activityService,
                    patternService,
                    workflowService,
                    workflowExecutor,
                    databaseManager.getDatabasePath().toString(),
                    monitoringCoordinator::syncWithSettings);
            viewHolder[0] = mainView;
            root = mainView;

            monitoringCoordinator.syncWithSettings();
        } catch (Exception e) {
            e.printStackTrace();
            root = buildErrorView(e);
        }

        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(App.class.getResource("/css/dark-theme.css").toExternalForm());

        stage.setTitle("Silent Signals");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (monitoringCoordinator != null) {
            monitoringCoordinator.shutdown();
        }
    }

    private Parent buildErrorView(Exception e) {
        Label title = new Label("Silent Signals could not start");
        title.getStyleClass().add("page-title");
        Label message = new Label(String.valueOf(e.getMessage()));
        message.getStyleClass().add("error-label");
        message.setWrapText(true);

        VBox box = new VBox(12, title, message);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(40));
        return box;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
