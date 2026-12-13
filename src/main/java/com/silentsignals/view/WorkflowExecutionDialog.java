package com.silentsignals.view;

import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowDetail;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pre-run confirmation dialog showing every application and file a workflow will open. */
public final class WorkflowExecutionDialog {

    private WorkflowExecutionDialog() {
    }

    public static boolean confirmRun(Window owner, WorkflowDetail workflow) {
        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Confirm Workflow Execution");
        dialog.setHeaderText("Run \"" + workflow.name() + "\"?");

        Label warning = new Label("Silent Signals will perform only these actions listed below:");
        warning.setWrapText(true);

        List<String> lines = new ArrayList<>();
        for (WorkflowAction action : workflow.actions()) {
            lines.add(action.position() + ". " + action.typeLabel() + ": " + action.targetLabel());
        }

        ListView<String> actionList = new ListView<>(FXCollections.observableArrayList(lines));
        actionList.setPrefHeight(Math.min(220, Math.max(90, lines.size() * 30 + 16)));

        VBox content = new VBox(10, warning, actionList);
        content.setPadding(new Insets(10, 4, 4, 4));
        content.setPrefWidth(540);

        ButtonType runBtn = new ButtonType("Run Workflow", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().setAll(runBtn, ButtonType.CANCEL);
        Dialogs.applyTheme(dialog, owner);

        dialog.setResultConverter(btn -> btn == runBtn);
        Optional<Boolean> result = dialog.showAndWait();
        return result.isPresent() && result.get();
    }
}
