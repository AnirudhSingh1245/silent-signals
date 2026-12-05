package com.silentsignals.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.Locale;

/** Dashboard tile: icon badge, big value, caption. */
public class StatCard extends HBox {

    private final Label valueLabel = new Label("-");

    public StatCard(String caption, String iconName, String colorHex) {
        super(14);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("panel");
        setPadding(new Insets(14, 16, 14, 16));
        setMinWidth(0);
        setPrefWidth(200);
        setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(this, Priority.ALWAYS);

        Color color = Color.web(colorHex);
        StackPane badge = new StackPane(Icons.create(iconName, 22, colorHex));
        badge.setMinSize(44, 44);
        badge.setPrefSize(44, 44);
        badge.setMaxSize(44, 44);
        badge.setStyle("-fx-background-radius: 22; -fx-border-radius: 22;"
                + " -fx-background-color: " + rgba(color, 0.15) + ";"
                + " -fx-border-color: " + rgba(color, 0.4) + ";");

        valueLabel.getStyleClass().add("card-value");
        Label captionLabel = new Label(caption);
        captionLabel.getStyleClass().add("card-caption");

        getChildren().addAll(badge, new VBox(2, valueLabel, captionLabel));
    }

    public void setValue(String value) {
        valueLabel.setText(value);
    }

    private static String rgba(Color c, double alpha) {
        return String.format(Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                Math.round(c.getBlue() * 255), alpha);
    }
}
