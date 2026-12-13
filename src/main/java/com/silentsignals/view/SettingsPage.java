package com.silentsignals.view;

import com.silentsignals.dao.DataAccessException;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.model.MonitoringStatus;
import com.silentsignals.service.ActivityService;
import com.silentsignals.service.ApplicationService;
import com.silentsignals.service.ApplicationService.RunningProcessOption;
import com.silentsignals.service.FolderService;
import com.silentsignals.service.SettingsService;
import com.silentsignals.util.PathUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Interactive Settings and Privacy page: consent, pause/resume, monitored apps/folders and detection rules. */
public class SettingsPage extends BasePage {

    private final SettingsService settingsService;
    private final ApplicationService applicationService;
    private final FolderService folderService;
    private final ActivityService activityService;
    private final Runnable onConfigChanged;

    private final StatusIndicator statusIndicator = new StatusIndicator();
    private final Button consentOrToggleBtn = new Button();
    private final Button revokeConsentBtn = new Button("Revoke Consent");
    private final Button clearHistoryBtn = new Button("Clear Activity History");
    private final CheckBox appMonitorCheck = new CheckBox("Monitor selected applications");
    private final CheckBox fileMonitorCheck = new CheckBox("Monitor selected folders");

    private final TableView<MonitoredApp> appTable = new TableView<>();
    private final TableView<MonitoredFolder> folderTable = new TableView<>();
    private final TableView<Map.Entry<String, String>> settingsTable = new TableView<>();

    private final TextField sessionGapField = new TextField();
    private final TextField minOccurrencesField = new TextField();
    private final TextField maxLengthField = new TextField();
    private final TextField windowDaysField = new TextField();
    private final Label feedbackLabel = new Label();

    public SettingsPage(SettingsService settingsService,
                        ApplicationService applicationService,
                        FolderService folderService,
                        ActivityService activityService,
                        String dataLocation,
                        Runnable onConfigChanged) {
        super("Settings and Privacy",
                "All data stays offline on this computer. Choose exactly which applications and folders to observe.");
        this.settingsService = settingsService;
        this.applicationService = applicationService;
        this.folderService = folderService;
        this.activityService = activityService;
        this.onConfigChanged = onConfigChanged != null ? onConfigChanged : () -> {};

        feedbackLabel.getStyleClass().add("muted");
        feedbackLabel.setWrapText(true);

        VBox privacyCard = buildPrivacyCard(dataLocation);
        TabPane tabs = buildTabs();
        VBox.setVgrow(tabs, Priority.ALWAYS);

        getChildren().addAll(privacyCard, feedbackLabel, tabs);
    }

    private VBox buildPrivacyCard(String dataLocation) {
        Label heading = new Label("Privacy & Monitoring Control");
        heading.getStyleClass().add("section-title");

        Label promises = new Label(String.join("\n",
                "\u2022 Offline only: zero network code, nothing is uploaded or synchronized.",
                "\u2022 Never records keystrokes, screenshots, clipboard data, or file contents.",
                "\u2022 Database location: " + dataLocation));
        promises.setWrapText(true);
        promises.getStyleClass().add("muted");

        consentOrToggleBtn.getStyleClass().add("primary-button");
        consentOrToggleBtn.setOnAction(e -> handleConsentOrToggle());

        revokeConsentBtn.getStyleClass().add("danger-button");
        revokeConsentBtn.setOnAction(e -> handleRevokeConsent());

        clearHistoryBtn.getStyleClass().add("danger-button");
        clearHistoryBtn.setOnAction(e -> handleClearHistory());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox controlsRow = new HBox(10, statusIndicator, consentOrToggleBtn, spacer, revokeConsentBtn, clearHistoryBtn);
        controlsRow.setAlignment(Pos.CENTER_LEFT);

        appMonitorCheck.setOnAction(e -> {
            settingsService.setAppMonitoringEnabled(appMonitorCheck.isSelected());
            notifyConfigChanged();
        });
        fileMonitorCheck.setOnAction(e -> {
            settingsService.setFileMonitoringEnabled(fileMonitorCheck.isSelected());
            notifyConfigChanged();
        });

        HBox togglesRow = new HBox(20, appMonitorCheck, fileMonitorCheck);
        togglesRow.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(10, heading, controlsRow, togglesRow, promises);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(16, 18, 16, 18));
        return card;
    }

    private TabPane buildTabs() {
        Tab appsTab = new Tab("Applications", buildAppsTab());
        appsTab.setClosable(false);

        Tab foldersTab = new Tab("Monitored Folders", buildFoldersTab());
        foldersTab.setClosable(false);

        Tab detectionTab = new Tab("Detection & Stored Settings", buildDetectionTab());
        detectionTab.setClosable(false);

        return new TabPane(appsTab, foldersTab, detectionTab);
    }

    private VBox buildAppsTab() {
        Button addExeBtn = new Button("+ Add App (.exe)...");
        addExeBtn.getStyleClass().add("primary-button");
        addExeBtn.setOnAction(e -> handleAddAppFromFile());

        Button pickRunningBtn = new Button("+ Pick Running App...");
        pickRunningBtn.setOnAction(e -> handlePickRunningApp());

        Button toggleStatusBtn = new Button("Monitor / Exclude");
        toggleStatusBtn.setOnAction(e -> handleToggleAppStatus());

        Button removeBtn = new Button("Remove");
        removeBtn.getStyleClass().add("danger-button");
        removeBtn.setOnAction(e -> handleRemoveApp());

        HBox toolbar = new HBox(10, addExeBtn, pickRunningBtn, toggleStatusBtn, removeBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableSupport.addColumn(appTable, "Display Name", 180, MonitoredApp::displayName);
        TableSupport.addColumn(appTable, "Executable", 150, MonitoredApp::executableName);
        TableSupport.addColumn(appTable, "Status", 110, a -> a.monitorStatus().getLabel());
        TableSupport.addColumn(appTable, "Path", 460, MonitoredApp::executablePath);
        TableSupport.configure(appTable, "No applications added yet. Add an .exe or pick a running app to start.");

        VBox box = new VBox(12, toolbar, appTable);
        box.setPadding(new Insets(14, 0, 0, 0));
        VBox.setVgrow(appTable, Priority.ALWAYS);
        return box;
    }

    private VBox buildFoldersTab() {
        Button addMonitoredBtn = new Button("+ Monitor Folder...");
        addMonitoredBtn.getStyleClass().add("primary-button");
        addMonitoredBtn.setOnAction(e -> handleAddFolder(MonitorStatus.MONITORED));

        Button addExcludedBtn = new Button("+ Exclude Folder...");
        addExcludedBtn.setOnAction(e -> handleAddFolder(MonitorStatus.EXCLUDED));

        Button toggleSubfoldersBtn = new Button("Toggle Subfolders");
        toggleSubfoldersBtn.setOnAction(e -> handleToggleSubfolders());

        Button toggleStatusBtn = new Button("Monitor / Exclude");
        toggleStatusBtn.setOnAction(e -> handleToggleFolderStatus());

        Button removeBtn = new Button("Remove");
        removeBtn.getStyleClass().add("danger-button");
        removeBtn.setOnAction(e -> handleRemoveFolder());

        HBox toolbar = new HBox(10, addMonitoredBtn, addExcludedBtn, toggleSubfoldersBtn, toggleStatusBtn, removeBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableSupport.addColumn(folderTable, "Folder Path", 540, MonitoredFolder::folderPath);
        TableSupport.addColumn(folderTable, "Status", 120, f -> f.monitorStatus().getLabel());
        TableSupport.addColumn(folderTable, "Include Subfolders", 140, f -> f.includeSubfolders() ? "Yes" : "No");
        TableSupport.configure(folderTable, "No folders added yet. Add a project or documents folder to watch.");

        VBox box = new VBox(12, toolbar, folderTable);
        box.setPadding(new Insets(14, 0, 0, 0));
        VBox.setVgrow(folderTable, Priority.ALWAYS);
        return box;
    }

    private VBox buildDetectionTab() {
        GridPane form = new GridPane();
        form.setHgap(14);
        form.setVgap(10);

        sessionGapField.setPrefWidth(100);
        minOccurrencesField.setPrefWidth(100);
        maxLengthField.setPrefWidth(100);
        windowDaysField.setPrefWidth(100);

        form.add(new Label("Session gap (minutes):"), 0, 0);
        form.add(sessionGapField, 1, 0);
        form.add(new Label("Min pattern occurrences:"), 2, 0);
        form.add(minOccurrencesField, 3, 0);

        form.add(new Label("Max pattern length (steps):"), 0, 1);
        form.add(maxLengthField, 1, 1);
        form.add(new Label("Analysis window (days):"), 2, 1);
        form.add(windowDaysField, 3, 1);

        Button saveDetectionBtn = new Button("Save Detection Settings");
        saveDetectionBtn.getStyleClass().add("primary-button");
        saveDetectionBtn.setOnAction(e -> handleSaveDetectionSettings());

        VBox formCard = new VBox(12, form, saveDetectionBtn);
        formCard.getStyleClass().add("card");
        formCard.setPadding(new Insets(16));

        TableSupport.addColumn(settingsTable, "Setting Key", 280, Map.Entry::getKey);
        TableSupport.addColumn(settingsTable, "Value", 200, Map.Entry::getValue);
        TableSupport.configure(settingsTable, "No settings found.");

        VBox box = new VBox(14, formCard, createPanel("Stored settings", settingsTable));
        box.setPadding(new Insets(14, 0, 0, 0));
        VBox.setVgrow(settingsTable, Priority.ALWAYS);
        return box;
    }

    @Override
    protected void load() {
        MonitoringStatus status = settingsService.getMonitoringStatus();
        statusIndicator.update(status);

        if (status == MonitoringStatus.NO_CONSENT) {
            consentOrToggleBtn.setText("Give Consent & Enable Monitoring");
            revokeConsentBtn.setDisable(true);
        } else if (status == MonitoringStatus.ACTIVE) {
            consentOrToggleBtn.setText("Pause Monitoring");
            revokeConsentBtn.setDisable(false);
        } else {
            consentOrToggleBtn.setText("Resume Monitoring");
            revokeConsentBtn.setDisable(false);
        }

        appMonitorCheck.setSelected(settingsService.isAppMonitoringEnabled());
        fileMonitorCheck.setSelected(settingsService.isFileMonitoringEnabled());

        appTable.setItems(FXCollections.observableArrayList(applicationService.getAll()));
        folderTable.setItems(FXCollections.observableArrayList(folderService.getAll()));

        sessionGapField.setText(String.valueOf(settingsService.getSessionGapMinutes()));
        minOccurrencesField.setText(String.valueOf(settingsService.getMinPatternOccurrences()));
        maxLengthField.setText(String.valueOf(settingsService.getMaxPatternLength()));
        windowDaysField.setText(String.valueOf(settingsService.getAnalysisWindowDays()));

        settingsTable.setItems(FXCollections.observableArrayList(
                settingsService.getAllSettings().entrySet()));
    }

    private void handleConsentOrToggle() {
        MonitoringStatus status = settingsService.getMonitoringStatus();
        if (status == MonitoringStatus.NO_CONSENT) {
            Optional<Boolean> consent = ConsentDialog.show(ownerWindow());
            if (consent.isPresent()) {
                settingsService.grantConsent(consent.get());
                setFeedback(consent.get()
                        ? "Consent saved. Monitoring is now active."
                        : "Consent saved. Monitoring remains paused until you resume it.");
                notifyConfigChanged();
            }
        } else {
            boolean enable = status != MonitoringStatus.ACTIVE;
            settingsService.setMonitoringEnabled(enable);
            setFeedback(enable ? "Monitoring resumed." : "Monitoring paused.");
            notifyConfigChanged();
        }
    }

    private void handleRevokeConsent() {
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Revoke Consent",
                "Turn off monitoring and revoke consent?",
                "Background monitoring will stop immediately. Your existing recorded data will remain until you delete it.",
                "Revoke Consent");
        if (confirmed) {
            settingsService.revokeConsent();
            setFeedback("Consent revoked. Monitoring is off.");
            notifyConfigChanged();
        }
    }

    private void handleClearHistory() {
        int count = activityService.countAll();
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Clear Activity History",
                "Delete all " + count + " recorded activity entries?",
                "This permanently removes all logged app launches and file events. Saved workflows and monitored lists are kept.",
                "Delete All Activity");
        if (confirmed) {
            int deleted = activityService.clearAll();
            setFeedback("Deleted " + deleted + " activity records.");
            notifyConfigChanged();
        }
    }

    private void handleAddAppFromFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Application Executable");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Applications (*.exe)", "*.exe"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*"));
        File chosen = chooser.showOpenDialog(ownerWindow());
        if (chosen == null) {
            return;
        }
        String defaultName = PathUtil.friendlyAppName(chosen.getAbsolutePath());
        TextInputDialog nameDialog = new TextInputDialog(defaultName);
        nameDialog.setTitle("Application Display Name");
        nameDialog.setHeaderText("Name for " + chosen.getName());
        nameDialog.setContentText("Display name:");
        Dialogs.applyTheme(nameDialog, ownerWindow());

        Optional<String> nameResult = nameDialog.showAndWait();
        if (nameResult.isEmpty()) {
            return;
        }
        try {
            MonitoredApp added = applicationService.addApplication(
                    nameResult.get(), chosen.toPath(), MonitorStatus.MONITORED);
            setFeedback("Added application: " + added.displayName());
            notifyConfigChanged();
        } catch (IllegalArgumentException | DataAccessException ex) {
            Dialogs.showError(ownerWindow(), "Could Not Add Application", ex.getMessage());
        }
    }

    private void handlePickRunningApp() {
        List<RunningProcessOption> options = applicationService.listRunningProcesses();
        if (options.isEmpty()) {
            Dialogs.showInfo(ownerWindow(), "No Running Apps Found",
                    "No desktop process executable paths were exposed by the OS. Try \"Add App (.exe)...\" instead.");
            return;
        }
        ChoiceDialog<RunningProcessOption> dialog = new ChoiceDialog<>(options.get(0), options);
        dialog.setTitle("Pick Running Application");
        dialog.setHeaderText("Select a currently running application to monitor");
        dialog.setContentText("Application:");
        Dialogs.applyTheme(dialog, ownerWindow());

        Optional<RunningProcessOption> selected = dialog.showAndWait();
        if (selected.isEmpty()) {
            return;
        }
        RunningProcessOption opt = selected.get();
        try {
            MonitoredApp added = applicationService.addApplication(
                    opt.displayName(), opt.executablePath(), MonitorStatus.MONITORED);
            setFeedback("Added running application: " + added.displayName());
            notifyConfigChanged();
        } catch (IllegalArgumentException | DataAccessException ex) {
            Dialogs.showError(ownerWindow(), "Could Not Add Application", ex.getMessage());
        }
    }

    private void handleToggleAppStatus() {
        MonitoredApp selected = appTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Select an application row first.");
            return;
        }
        MonitorStatus next = selected.monitorStatus() == MonitorStatus.MONITORED
                ? MonitorStatus.EXCLUDED
                : MonitorStatus.MONITORED;
        applicationService.setStatus(selected.id(), next);
        setFeedback(selected.displayName() + " is now " + next.getLabel() + ".");
        notifyConfigChanged();
    }

    private void handleRemoveApp() {
        MonitoredApp selected = appTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Select an application row first.");
            return;
        }
        if (applicationService.isUsedInWorkflow(selected.id())) {
            Dialogs.showError(ownerWindow(), "Application In Use",
                    "\"" + selected.displayName() + "\" is used by a saved workflow and cannot be deleted.\n"
                            + "Use \"Monitor / Exclude\" to stop monitoring it without breaking your workflow.");
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Remove Application",
                "Remove \"" + selected.displayName() + "\"?",
                "Removing an application also deletes its logged launch history from Activity Timeline.",
                "Remove");
        if (confirmed) {
            try {
                applicationService.remove(selected.id());
                setFeedback("Removed application: " + selected.displayName());
                notifyConfigChanged();
            } catch (DataAccessException ex) {
                Dialogs.showError(ownerWindow(), "Could Not Remove Application", ex.getMessage());
            }
        }
    }

    private void handleAddFolder(MonitorStatus status) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(status == MonitorStatus.MONITORED ? "Select Folder to Monitor" : "Select Folder to Exclude");
        File chosen = chooser.showDialog(ownerWindow());
        if (chosen == null) {
            return;
        }
        try {
            MonitoredFolder added = folderService.addFolder(chosen.toPath(), status, true);
            setFeedback((status == MonitorStatus.MONITORED ? "Monitoring folder: " : "Excluded folder: ")
                    + added.folderPath());
            notifyConfigChanged();
        } catch (IllegalArgumentException | DataAccessException ex) {
            Dialogs.showError(ownerWindow(), "Could Not Add Folder", ex.getMessage());
        }
    }

    private void handleToggleSubfolders() {
        MonitoredFolder selected = folderTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Select a folder row first.");
            return;
        }
        boolean next = !selected.includeSubfolders();
        folderService.setIncludeSubfolders(selected.id(), next);
        setFeedback("Include subfolders for " + selected.folderPath() + " set to " + (next ? "Yes" : "No") + ".");
        notifyConfigChanged();
    }

    private void handleToggleFolderStatus() {
        MonitoredFolder selected = folderTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Select a folder row first.");
            return;
        }
        MonitorStatus next = selected.monitorStatus() == MonitorStatus.MONITORED
                ? MonitorStatus.EXCLUDED
                : MonitorStatus.MONITORED;
        folderService.setStatus(selected.id(), next);
        setFeedback(selected.folderPath() + " is now " + next.getLabel() + ".");
        notifyConfigChanged();
    }

    private void handleRemoveFolder() {
        MonitoredFolder selected = folderTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            setFeedback("Select a folder row first.");
            return;
        }
        boolean confirmed = Dialogs.confirm(
                ownerWindow(),
                "Remove Folder",
                "Remove \"" + selected.folderPath() + "\"?",
                "Removing a folder also deletes its logged file events from Activity Timeline.",
                "Remove");
        if (confirmed) {
            folderService.remove(selected.id());
            setFeedback("Removed folder: " + selected.folderPath());
            notifyConfigChanged();
        }
    }

    private void handleSaveDetectionSettings() {
        try {
            int gap = Integer.parseInt(sessionGapField.getText().trim());
            int minOcc = Integer.parseInt(minOccurrencesField.getText().trim());
            int maxLen = Integer.parseInt(maxLengthField.getText().trim());
            int windowDays = Integer.parseInt(windowDaysField.getText().trim());
            settingsService.updateDetectionSettings(gap, minOcc, maxLen, windowDays);
            setFeedback("Detection settings saved.");
            refresh();
        } catch (NumberFormatException ex) {
            Dialogs.showError(ownerWindow(), "Invalid Number", "Please enter whole numbers for all detection settings.");
        } catch (IllegalArgumentException ex) {
            Dialogs.showError(ownerWindow(), "Invalid Setting", ex.getMessage());
        }
    }

    private void notifyConfigChanged() {
        refresh();
        onConfigChanged.run();
    }

    private void setFeedback(String message) {
        feedbackLabel.setText(message);
    }

    private Window ownerWindow() {
        return getScene() != null ? getScene().getWindow() : null;
    }
}
