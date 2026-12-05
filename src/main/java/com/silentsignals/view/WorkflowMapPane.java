package com.silentsignals.view;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/** The "Workflow map" panel: a grid with an empty-state flow outline. */
public class WorkflowMapPane extends Pane {

    private static final double NODE_W = 120;
    private static final double NODE_H = 60;

    private final Canvas canvas = new Canvas();

    public WorkflowMapPane() {
        getStyleClass().add("panel");
        setMinSize(0, 180);

        canvas.setManaged(false); // layout ignores it, so it cannot block shrinking
        Label title = new Label("Workflow map");
        title.getStyleClass().add("section-title");
        title.setLayoutX(18);
        title.setLayoutY(14);
        getChildren().addAll(canvas, title);

        Rectangle clip = new Rectangle();
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        widthProperty().addListener((obs, oldValue, newValue) -> redraw());
        heightProperty().addListener((obs, oldValue, newValue) -> redraw());
    }

    private void redraw() {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        canvas.setWidth(w);
        canvas.setHeight(h);

        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);
        gc.setLineDashes((double[]) null);

        // grid
        gc.setStroke(Color.web("#162244", 0.7));
        gc.setLineWidth(1);
        for (double x = 0; x < w; x += 28) {
            gc.strokeLine(x + 0.5, 0, x + 0.5, h);
        }
        for (double y = 0; y < h; y += 28) {
            gc.strokeLine(0, y + 0.5, w, y + 0.5);
        }

        // placeholder flow outline (only when there is room for it)
        if (w >= 760 && h >= 250) {
            double ox = Math.max(24, (w - 690) / 2);
            double oy = Math.max(48, (h - 190) / 2 - 20);
            drawConnectors(gc, ox, oy);
            drawNode(gc, ox, oy + 60, NODE_W, "App launch", "#2dd4a0");
            drawNode(gc, ox + 190, oy + 60, NODE_W, "App launch", "#4b8bff");
            drawNode(gc, ox + 370, oy, NODE_W, "File opened", "#8b6cff");
            drawNode(gc, ox + 370, oy + 130, NODE_W, "Folder event", "#8b6cff");
            drawNode(gc, ox + 580, oy + 60, 110, "Workflow", "#2dd4a0");
        }

        gc.setFill(Color.web("#8b9bc4"));
        gc.setFont(Font.font("Segoe UI", 13));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText("Your first detected workflow will be drawn here as a flow.", w / 2, h - 22);
    }

    private void drawConnectors(GraphicsContext gc, double ox, double oy) {
        gc.setStroke(Color.web("#3a4f8a"));
        gc.setLineWidth(1.5);
        gc.setLineDashes(4, 5);
        gc.strokeLine(ox + 120, oy + 90, ox + 190, oy + 90);
        curve(gc, ox + 310, oy + 90, ox + 370, oy + 30);
        curve(gc, ox + 310, oy + 90, ox + 370, oy + 160);
        curve(gc, ox + 490, oy + 30, ox + 580, oy + 90);
        curve(gc, ox + 490, oy + 160, ox + 580, oy + 90);
    }

    private void curve(GraphicsContext gc, double x1, double y1, double x2, double y2) {
        double midX = (x1 + x2) / 2;
        gc.beginPath();
        gc.moveTo(x1, y1);
        gc.bezierCurveTo(midX, y1, midX, y2, x2, y2);
        gc.stroke();
    }

    private void drawNode(GraphicsContext gc, double x, double y, double width,
                          String label, String colorHex) {
        gc.setFill(Color.web(colorHex, 0.08));
        gc.fillRoundRect(x, y, width, NODE_H, 12, 12);
        gc.setStroke(Color.web(colorHex, 0.55));
        gc.setLineWidth(1.5);
        gc.setLineDashes(5, 4);
        gc.strokeRoundRect(x, y, width, NODE_H, 12, 12);

        gc.setLineDashes((double[]) null);
        gc.setFill(Color.web("#9fb0d9"));
        gc.setFont(Font.font("Segoe UI", 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(label, x + width / 2, y + NODE_H / 2);
    }
}
