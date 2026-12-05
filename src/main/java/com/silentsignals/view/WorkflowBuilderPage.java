package com.silentsignals.view;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Placeholder until the Workflow Builder step. */
public class WorkflowBuilderPage extends BasePage {

    public WorkflowBuilderPage() {
        super("Workflow Builder", "Create a workflow by hand or from a detected pattern.");

        Label heading = new Label("The builder arrives in a later step");
        heading.getStyleClass().add("section-title");

        Label body = new Label("You will be able to name a workflow, add \"open application\" and "
                + "\"open file\" actions, reorder or remove them, and save the result. "
                + "Only these two safe action types will exist: no shell commands, no file changes.");
        body.setWrapText(true);

        VBox card = new VBox(8, heading, body);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(20));

        getChildren().add(card);
    }

    @Override
    protected void load() {
        // Nothing to load yet.
    }
}
