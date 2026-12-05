package com.silentsignals.view;

import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** Ring chart of app launches versus file events, with a small legend. */
public class ActivityMixChart extends HBox {

    private static final double SIZE = 110;
    private static final String APP_COLOR = "#4b8bff";
    private static final String FILE_COLOR = "#8b6cff";

    private final Canvas canvas = new Canvas(SIZE, SIZE);
    private final Label appsLabel = new Label();
    private final Label filesLabel = new Label();

    public ActivityMixChart() {
        super(18);
        setAlignment(Pos.CENTER);
        VBox legend = new VBox(8, legendRow(APP_COLOR, appsLabel), legendRow(FILE_COLOR, filesLabel));
        legend.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(canvas, legend);
        setValues(0, 0);
    }

    private HBox legendRow(String colorHex, Label label) {
        label.getStyleClass().add("muted");
        HBox row = new HBox(8, new Circle(5, Color.web(colorHex)), label);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    public void setValues(int appLaunches, int fileEvents) {
        appsLabel.setText("App launches  " + appLaunches);
        filesLabel.setText("File events  " + fileEvents);

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, SIZE, SIZE);
        double center = SIZE / 2;
        double radius = 42;

        gc.setLineWidth(12);
        gc.setStroke(Color.web("#1b2a52"));
        gc.strokeOval(center - radius, center - radius, radius * 2, radius * 2);

        int total = appLaunches + fileEvents;
        if (total > 0) {
            double angle = 90; // start at the top, then go clockwise
            angle = drawSegment(gc, center, radius, angle, appLaunches, total, APP_COLOR);
            drawSegment(gc, center, radius, angle, fileEvents, total, FILE_COLOR);
        }

        gc.setFill(Color.web("#e6ecff"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 22));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(String.valueOf(total), center, center);
    }

    /** Draws one colored arc and returns the angle where the next arc should start. */
    private double drawSegment(GraphicsContext gc, double center, double radius,
                               double startAngle, int value, int total, String colorHex) {
        if (value == 0) {
            return startAngle;
        }
        double extent = -360.0 * value / total; // negative = clockwise
        gc.setStroke(Color.web(colorHex));
        gc.strokeArc(center - radius, center - radius, radius * 2, radius * 2,
                startAngle, extent, ArcType.OPEN);
        return startAngle + extent;
    }
}
