package com.silentsignals.view;

import com.silentsignals.model.MonitoringStatus;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.Locale;

/** A rounded pill with a colored dot and the monitoring state. */
public class StatusIndicator extends HBox {

    private final Circle dot = new Circle(4);
    private final Label text = new Label();

    public StatusIndicator() {
        super(8);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("status-pill");
        getChildren().addAll(dot, text);
        update(MonitoringStatus.NO_CONSENT);
    }

    public void update(MonitoringStatus status) {
        text.setText("Monitoring " + status.getShortLabel().toLowerCase(Locale.ROOT));
        dot.setFill(switch (status) {
            case ACTIVE -> Color.web("#34d399");
            case PAUSED -> Color.web("#f2b84b");
            case NO_CONSENT -> Color.web("#6b7aa3");
        });
    }
}
