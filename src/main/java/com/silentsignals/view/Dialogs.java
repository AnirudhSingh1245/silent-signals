package com.silentsignals.view;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import java.net.URL;
import java.util.Optional;

/** Shared styled dialogs and alerts for Silent Signals. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void applyTheme(Dialog<?> dialog, Window owner) {
        if (owner != null) {
            dialog.initOwner(owner);
        }
        URL css = Dialogs.class.getResource("/css/dark-theme.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
    }

    public static boolean confirm(Window owner, String title, String header, String body, String confirmText) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(body);
        ButtonType ok = new ButtonType(confirmText, ButtonType.OK.getButtonData());
        alert.getButtonTypes().setAll(ok, ButtonType.CANCEL);
        applyTheme(alert, owner);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ok;
    }

    public static void showInfo(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert, owner);
        alert.showAndWait();
    }

    public static void showError(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert, owner);
        alert.showAndWait();
    }
}
