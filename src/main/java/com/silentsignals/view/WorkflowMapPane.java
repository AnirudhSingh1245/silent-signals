package com.silentsignals.view;

import com.silentsignals.model.ActivityType;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternSummary;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;

/** The "Workflow map" panel: draws a detected workflow as a flow diagram, or an empty-state outline. */
public class WorkflowMapPane extends Pane {

    private static final double NODE_W = 128;
    private static final double NODE_H = 62;

    private final Canvas canvas = new Canvas();
    private PatternSummary activePattern;
    private List<PatternEvent> activeSteps = List.of();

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

    public void setFlow(PatternSummary pattern, List<PatternEvent> steps) {
        this.activePattern = pattern;
        this.activeSteps = steps != null ? List.copyOf(steps) : List.of();
        redraw();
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

        if (activePattern == null || activeSteps.isEmpty()) {
            drawPlaceholder(gc, w, h);
            return;
        }

        drawRealFlow(gc, w, h);
    }

    private void drawRealFlow(GraphicsContext gc, double w, double h) {
        int count = activeSteps.size();
        double marginX = 32;
        double availableW = Math.max(200, w - marginX * 2);
        double nodeW = Math.min(NODE_W, Math.max(78, (availableW - (count - 1) * 28.0) / count));
        double gap = count > 1 ? Math.min(48, Math.max(14, (availableW - count * nodeW) / (count - 1))) : 0;
        double totalW = count * nodeW + (count - 1) * gap;
        double startX = (w - totalW) / 2;
        double centerY = h / 2 - 6;

        for (int i = 0; i < count; i++) {
            PatternEvent step = activeSteps.get(i);
            double x = startX + i * (nodeW + gap);
            double yOffset = (count >= 4 && i % 2 == 1) ? -14 : (count >= 4 && i % 2 == 0 ? 14 : 0);
            double y = centerY - NODE_H / 2 + yOffset;

            if (i > 0) {
                double prevX = startX + (i - 1) * (nodeW + gap) + nodeW;
                double prevOffset = (count >= 4 && (i - 1) % 2 == 1) ? -14 : (count >= 4 && (i - 1) % 2 == 0 ? 14 : 0);
                double prevY = centerY + prevOffset;
                double nextY = y + NODE_H / 2;
                drawSolidConnector(gc, prevX, prevY, x, nextY);
            }

            String colorHex = step.eventType() == ActivityType.APP_LAUNCH
                    ? (i == 0 ? "#2dd4a0" : "#4b8bff")
                    : "#8b6cff";
            String kindTag = step.eventType() == ActivityType.APP_LAUNCH ? "App launch" : "File signal";
            drawSolidNode(gc, x, y, nodeW, step.displayLabel(), kindTag, colorHex);
        }

        gc.setFill(Color.web("#b4c6f5"));
        gc.setFont(Font.font("Segoe UI", 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        String caption = activePattern.name()
                + "  \u00B7  Score " + activePattern.recurrenceScore()
                + "  \u00B7  Seen " + activePattern.occurrenceCount() + " times";
        gc.fillText(caption, w / 2, h - 20);
    }

    private void drawPlaceholder(GraphicsContext gc, double w, double h) {
        if (w >= 760 && h >= 250) {
            double ox = Math.max(24, (w - 690) / 2);
            double oy = Math.max(48, (h - 190) / 2 - 20);
            drawDashedConnectors(gc, ox, oy);
            drawDashedNode(gc, ox, oy + 60, 120, "App launch", "#2dd4a0");
            drawDashedNode(gc, ox + 190, oy + 60, 120, "App launch", "#4b8bff");
            drawDashedNode(gc, ox + 370, oy, 120, "File opened", "#8b6cff");
            drawDashedNode(gc, ox + 370, oy + 130, 120, "Folder event", "#8b6cff");
            drawDashedNode(gc, ox + 580, oy + 60, 110, "Workflow", "#2dd4a0");
        }

        gc.setFill(Color.web("#8b9bc4"));
        gc.setFont(Font.font("Segoe UI", 13));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText("Your first detected workflow will be drawn here as a flow.", w / 2, h - 22);
    }

    private void drawSolidConnector(GraphicsContext gc, double x1, double y1, double x2, double y2) {
        gc.setStroke(Color.web("#4b8bff", 0.85));
        gc.setLineWidth(2);
        gc.setLineDashes((double[]) null);
        double midX = (x1 + x2) / 2;
        gc.beginPath();
        gc.moveTo(x1, y1);
        gc.bezierCurveTo(midX, y1, midX, y2, x2, y2);
        gc.stroke();

        // Small arrowhead
        gc.setFill(Color.web("#4b8bff"));
        gc.fillPolygon(
                new double[]{x2 - 6, x2, x2 - 6},
                new double[]{y2 - 4, y2, y2 + 4},
                3);
    }

    private void drawSolidNode(GraphicsContext gc, double x, double y, double width,
                               String label, String sublabel, String colorHex) {
        gc.setFill(Color.web(colorHex, 0.16));
        gc.fillRoundRect(x, y, width, NODE_H, 12, 12);
        gc.setStroke(Color.web(colorHex, 0.9));
        gc.setLineWidth(1.6);
        gc.setLineDashes((double[]) null);
        gc.strokeRoundRect(x, y, width, NODE_H, 12, 12);

        String trimmed = label.length() > 16 ? label.substring(0, 14) + "\u2026" : label;
        gc.setFill(Color.web("#f0f4ff"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(trimmed, x + width / 2, y + NODE_H / 2 - 8);

        gc.setFill(Color.web("#9fb0d9"));
        gc.setFont(Font.font("Segoe UI", 10));
        gc.fillText(sublabel, x + width / 2, y + NODE_H / 2 + 10);
    }

    private void drawDashedConnectors(GraphicsContext gc, double ox, double oy) {
        gc.setStroke(Color.web("#3a4f8a"));
        gc.setLineWidth(1.5);
        gc.setLineDashes(4, 5);
        gc.strokeLine(ox + 120, oy + 90, ox + 190, oy + 90);
        dashedCurve(gc, ox + 310, oy + 90, ox + 370, oy + 30);
        dashedCurve(gc, ox + 310, oy + 90, ox + 370, oy + 160);
        dashedCurve(gc, ox + 490, oy + 30, ox + 580, oy + 90);
        dashedCurve(gc, ox + 490, oy + 160, ox + 580, oy + 90);
    }

    private void dashedCurve(GraphicsContext gc, double x1, double y1, double x2, double y2) {
        double midX = (x1 + x2) / 2;
        gc.beginPath();
        gc.moveTo(x1, y1);
        gc.bezierCurveTo(midX, y1, midX, y2, x2, y2);
        gc.stroke();
    }

    private void drawDashedNode(GraphicsContext gc, double x, double y, double width,
                                String label, String colorHex) {
        gc.setFill(Color.web(colorHex, 0.08));
        gc.fillRoundRect(x, y, width, 60, 12, 12);
        gc.setStroke(Color.web(colorHex, 0.55));
        gc.setLineWidth(1.5);
        gc.setLineDashes(5, 4);
        gc.strokeRoundRect(x, y, width, 60, 12, 12);

        gc.setLineDashes((double[]) null);
        gc.setFill(Color.web("#9fb0d9"));
        gc.setFont(Font.font("Segoe UI", 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(label, x + width / 2, y + 30);
    }
}
