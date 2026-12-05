package com.silentsignals.view;

import com.silentsignals.dao.DataAccessException;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Base class for every page: a title, a subtitle, an error line, and a refresh() method. */
public abstract class BasePage extends VBox {

    private final Label errorLabel = new Label();

    protected BasePage(String title, String subtitle) {
        super(16);
        setPadding(new Insets(28));

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("page-title");

        Label subtitleLabel = new Label(subtitle);
        subtitleLabel.getStyleClass().add("page-subtitle");
        subtitleLabel.setWrapText(true);

        errorLabel.getStyleClass().add("error-label");
        errorLabel.setWrapText(true);
        setErrorVisible(false);

        getChildren().addAll(titleLabel, subtitleLabel, errorLabel);
    }

    /** Reloads the page's data from the database. Called every time the page is shown. */
    public final void refresh() {
        try {
            load();
            setErrorVisible(false);
        } catch (DataAccessException e) {
            String reason = e.getCause() != null ? e.getCause().getMessage() : "unknown reason";
            errorLabel.setText(e.getMessage() + ": " + reason);
            setErrorVisible(true);
            e.printStackTrace();
        }
    }

    /** Each page fills its own widgets with fresh data here. */
    protected abstract void load();

    private void setErrorVisible(boolean visible) {
        errorLabel.setVisible(visible);
        errorLabel.setManaged(visible); // when hidden, it should not take up space either
    }

    /** A heading with some content underneath. The content grows to fill the available height. */
    protected static VBox createPanel(String heading, Node content) {
        Label headingLabel = new Label(heading);
        headingLabel.getStyleClass().add("section-title");
        VBox panel = new VBox(8, headingLabel, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        return panel;
    }
}
