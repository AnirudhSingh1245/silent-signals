package com.silentsignals.view;

import com.silentsignals.service.SettingsService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.util.Map;

/** Read-only for now: privacy promises, database location and the stored settings. */
public class SettingsPage extends BasePage {

    private final SettingsService settingsService;
    private final Label statusLabel = new Label();
    private final TableView<Map.Entry<String, String>> settingsTable = new TableView<>();

    public SettingsPage(SettingsService settingsService, String dataLocation) {
        super("Settings and Privacy",
                "You stay in control. Controls to pause, exclude and delete data will be added in the next steps.");
        this.settingsService = settingsService;

        Label heading = new Label("Privacy");
        heading.getStyleClass().add("section-title");

        Label promises = new Label(String.join("\n",
                "\u2022 All data is stored only on this computer.",
                "\u2022 Silent Signals contains no networking code: nothing is uploaded or synchronized.",
                "\u2022 It never records keystrokes, screenshots, clipboard contents or file contents.",
                "\u2022 Monitoring stays off until you give consent."));
        promises.setWrapText(true);

        Label locationLabel = new Label("Database location: " + dataLocation);
        locationLabel.getStyleClass().add("muted");
        locationLabel.setWrapText(true);

        VBox card = new VBox(8, heading, promises, statusLabel, locationLabel);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(20));

        TableSupport.addColumn(settingsTable, "Setting", 280, Map.Entry::getKey);
        TableSupport.addColumn(settingsTable, "Value", 200, Map.Entry::getValue);
        TableSupport.configure(settingsTable, "No settings found.");

        getChildren().addAll(card, createPanel("Stored settings", settingsTable));
    }

    @Override
    protected void load() {
        statusLabel.setText("Current status: " + settingsService.getMonitoringStatus().getDescription());
        settingsTable.setItems(FXCollections.observableArrayList(
                settingsService.getAllSettings().entrySet()));
    }
}
