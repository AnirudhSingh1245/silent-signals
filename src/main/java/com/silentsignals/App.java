package com.silentsignals;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.DetectedPatternDao;
import com.silentsignals.dao.SettingsDao;
import com.silentsignals.dao.WorkflowDao;
import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.PatternService;
import com.silentsignals.service.SettingsService;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.view.MainView;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** JavaFX entry point for Silent Signals. */
public class App extends Application {

    @Override
    public void start(Stage stage) {
        Parent root;
        try {
            DatabaseManager databaseManager = DatabaseManager.createDefault();
            new SchemaInitializer(databaseManager).initialize();

            SettingsService settingsService = new SettingsService(new SettingsDao(databaseManager));
            ActivityService activityService = new ActivityService(new ActivityLogDao(databaseManager));
            PatternService patternService = new PatternService(new DetectedPatternDao(databaseManager));
            WorkflowService workflowService = new WorkflowService(new WorkflowDao(databaseManager));

            root = new MainView(settingsService, activityService, patternService, workflowService,
                    databaseManager.getDatabasePath().toString());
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
