package com.silentsignals.view;

import com.silentsignals.model.ActivityType;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionType;
import com.silentsignals.model.WorkflowDetail;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;

/** Displays a real detected pattern or saved workflow as an ordered flow diagram. */
public class WorkflowMapPane extends Pane {

    private static final double NODE_W = 128;
    private static final double NODE_H = 62;

    private final Canvas canvas = new Canvas();
    private PatternSummary activePattern;
    private List<PatternEvent> activeSteps = List.of();
    private WorkflowDetail activeWorkflow;

    public WorkflowMapPane() {
        getStyleClass().add("panel");
        setMinSize(0, 180);

        canvas.setManaged(false);
        Label title = new Label("Workflow map");
        title.getStyleClass().add("section-title");
        title.setLayoutX(18);
        title.setLayoutY(14);
        getChildren().addAll(canvas, title);

        widthProperty().addListener((obs, oldValue, newValue) -> redraw());
        heightProperty().addListener((obs, oldValue, newValue) -> redraw());
    }

    /** Shows the ordered steps of a detected activity pattern. */
    public void setFlow(PatternSummary pattern, List<PatternEvent> steps) {
        activePattern = pattern;
        activeSteps = steps != null ? List.copyOf(steps) : List.of();
        activeWorkflow = null;
        redraw();
    }

    /** Shows the actual saved actions of a workflow. */
    public void setWorkflow(WorkflowDetail workflow) {
        activeWorkflow = workflow;
        activePattern = null;
        activeSteps = List.of();
        redraw();
    }

    /** Clears the diagram and displays its honest empty state. */
    public void clearFlow() {
        activePattern = null;
        activeSteps = List.of();
        activeWorkflow = null;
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

        gc.setStroke(Color.web("#162244", 0.7));
        gc.setLineWidth(1);
        for (double x = 0; x < w; x += 28) {
            gc.strokeLine(x + 0.5, 0, x + 0.5, h);
        }
        for (double y = 0; y < h; y += 28) {
            gc.strokeLine(0, y + 0.5, w, y + 0.5);
        }

        if (activeWorkflow != null && !activeWorkflow.actions().isEmpty()) {
            drawWorkflow(gc, w, h);
        } else if (activePattern != null && !activeSteps.isEmpty()) {
            drawPattern(gc, w, h);
        } else {
            drawEmptyState(gc, w, h);
        }
    }

    private void drawPattern(GraphicsContext gc, double w, double h) {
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
            double yOffset = (count >= 4 && i % 2 == 1) ? -14 : (count >= 4 ? 14 : 0);
            double y = centerY - NODE_H / 2 + yOffset;

            if (i > 0) {
                double prevX = startX + (i - 1) * (nodeW + gap) + nodeW;
                double prevOffset = (count >= 4 && (i - 1) % 2 == 1) ? -14 : (count >= 4 ? 14 : 0);
                drawConnector(gc, prevX, centerY + prevOffset, x, y + NODE_H / 2);
            }

            String colorHex = step.eventType() == ActivityType.APP_LAUNCH
                    ? (i == 0 ? "#2dd4a0" : "#4b8bff")
                    : "#8b6cff";
            String kindTag = step.eventType() == ActivityType.APP_LAUNCH ? "App launch" : "File signal";
            drawNode(gc, x, y, nodeW, step.displayLabel(), kindTag, colorHex);
        }

        drawCaption(gc, w, h, activePattern.name()
                + "  ·  " + activePattern.occurrenceCount() + " repetitions detected");
    }

    private void drawWorkflow(GraphicsContext gc, double w, double h) {
        List<WorkflowAction> actions = activeWorkflow.actions();
        int count = actions.size();
        double marginX = 32;
        double availableW = Math.max(200, w - marginX * 2);
        double nodeW = Math.min(NODE_W, Math.max(78, (availableW - (count - 1) * 20.0) / count));
        double gap = count > 1 ? Math.min(34, Math.max(10, (availableW - count * nodeW) / (count - 1))) : 0;
        double totalW = count * nodeW + (count - 1) * gap;
        double startX = (w - totalW) / 2;
        double centerY = h / 2 - 6;

        for (int i = 0; i < count; i++) {
            WorkflowAction action = actions.get(i);
            double x = startX + i * (nodeW + gap);
            double yOffset = (count >= 4 && i % 2 == 1) ? -14 : (count >= 4 ? 14 : 0);
            double y = centerY - NODE_H / 2 + yOffset;

            if (i > 0) {
                double prevX = startX + (i - 1) * (nodeW + gap) + nodeW;
                double prevOffset = (count >= 4 && (i - 1) % 2 == 1) ? -14 : (count >= 4 ? 14 : 0);
                drawConnector(gc, prevX, centerY + prevOffset, x, y + NODE_H / 2);
            }

            boolean isApp = action.actionType() == WorkflowActionType.OPEN_APPLICATION;
            String colorHex = isApp ? (i == 0 ? "#2dd4a0" : "#4b8bff") : "#8b6cff";
            String label = actionLabel(action);
            drawNode(gc, x, y, nodeW, label, isApp ? "Open application" : "Open file", colorHex);
        }

        drawCaption(gc, w, h, activeWorkflow.name() + "  ·  " + count + " ordered action(s)");
    }

    private static String actionLabel(WorkflowAction action) {
        if (action.actionType() == WorkflowActionType.OPEN_APPLICATION) {
            return action.appDisplayName() != null ? action.appDisplayName() : "Application";
        }
        String path = action.filePath();
        if (path == null || path.isBlank()) {
            return "File";
        }
        String normalized = path.replace('\\\\', '/');
        int slash = normalized.lastIndexOf('/');
        return slash >= 0 ? normalized.substring(slash + 1) : normalized;
    }

    private void drawConnector(GraphicsContext gc, double x1, double y1, double x2, double y2) {
        gc.setStroke(Color.web("#4b8bff", 0.85));
        gc.setLineWidth(2);
        gc.setLineDashes((double[]) null);
        double midX = (x1 + x2) / 2;
        gc.beginPath();
        gc.moveTo(x1, y1);
        gc.bezierCurveTo(midX, y1, midX, y2, x2, y2);
        gc.stroke();
        gc.setFill(Color.web("#4b8bff"));
        gc.fillPolygon(new double[]{x2 - 6, x2, x2 - 6},
                new double[]{y2 - 4, y2, y2 + 4}, 3);
    }

    private void drawNode(GraphicsContext gc, double x, double y, double width,
                          String label, String sublabel, String colorHex) {
        gc.setFill(Color.web(colorHex, 0.16));
        gc.fillRoundRect(x, y, width, NODE_H, 12, 12);
        gc.setStroke(Color.web(colorHex, 0.9));
        gc.setLineWidth(1.6);
        gc.setLineDashes((double[]) null);
        gc.strokeRoundRect(x, y, width, NODE_H, 12, 12);

        String trimmed = label.length() > 16 ? label.substring(0, 14) + "…" : label;
        gc.setFill(Color.web("#f0f4ff"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(trimmed, x + width / 2, y + NODE_H / 2 - 8);

        gc.setFill(Color.web("#9fb0d9"));
        gc.setFont(Font.font("Segoe UI", 10));
        gc.fillText(sublabel, x + width / 2, y + NODE_H / 2 + 10);
    }

    private void drawCaption(GraphicsContext gc, double w, double h, String caption) {
        gc.setFill(Color.web("#b4c6f5"));
        gc.setFont(Font.font("Segoe UI", 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText(caption, w / 2, h - 20);
    }

    private void drawEmptyState(GraphicsContext gc, double w, double h) {
        gc.setFill(Color.web("#b4c6f5"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 15));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.fillText("No workflow to display yet", w / 2, h / 2 - 10);

        gc.setFill(Color.web("#8b9bc4"));
        gc.setFont(Font.font("Segoe UI", 12));
        gc.fillText("Create a workflow or scan activity for recurring patterns.", w / 2, h / 2 + 18);
    }
}
