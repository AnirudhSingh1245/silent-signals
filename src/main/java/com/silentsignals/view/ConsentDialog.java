package com.silentsignals.view;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/** First-run privacy and consent dialog. Monitoring starts only if the user explicitly agrees. */
public final class ConsentDialog {

    private ConsentDialog() {
    }

    /**
     * Shows the consent prompt.
     *
     * @return true if the user consented (and optionally enabled monitoring immediately), false if declined.
     */
    public static Optional<Boolean> show(Window owner) {
        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Privacy & Monitoring Consent");
        dialog.setHeaderText("You are in complete control of what Silent Signals observes");

        Label intro = new Label("Silent Signals helps you discover repeated desktop routines and turn them "
                + "into safe, manual one-click workflows.");
        intro.setWrapText(true);

        Label promises = new Label(String.join("\n",
                "\u2022 100% local & offline: zero network code, nothing is ever uploaded.",
                "\u2022 Never records keystrokes, screenshots, clipboard data, or file contents.",
                "\u2022 Watches ONLY the specific applications and folders you explicitly choose.",
                "\u2022 Workflows only open apps or files, and always ask for confirmation first.",
                "\u2022 You can pause, exclude items, or delete all data at any time."));
        promises.setWrapText(true);
        promises.getStyleClass().add("muted");

        CheckBox startImmediately = new CheckBox("Start monitoring right away (you can add apps and folders next)");
        startImmediately.setSelected(true);

        VBox content = new VBox(12, intro, promises, startImmediately);
        content.setPadding(new Insets(12, 6, 6, 6));
        content.setPrefWidth(500);

        ButtonType agreeBtn = new ButtonType("I Agree", ButtonBar.ButtonData.OK_DONE);
        ButtonType declineBtn = new ButtonType("Keep Monitoring Off", ButtonBar.ButtonData.CANCEL_CLOSE);

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().setAll(agreeBtn, declineBtn);
        Dialogs.applyTheme(dialog, owner);

        dialog.setResultConverter(button -> {
            if (button == agreeBtn) {
                return startImmediately.isSelected();
            }
            return null;
        });

        return dialog.showAndWait();
    }
}
