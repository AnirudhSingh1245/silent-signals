package com.silentsignals.view;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** A small bar chart: one bar per day, with day names underneath. */
public class DayBars extends VBox {

    private static final double MAX_BAR_HEIGHT = 64;

    private final HBox barsRow = new HBox(10);
    private final HBox labelsRow = new HBox(10);

    public DayBars() {
        super(6);
        barsRow.setAlignment(Pos.BOTTOM_CENTER);
        barsRow.setFillHeight(false);
        barsRow.setMinHeight(MAX_BAR_HEIGHT + 2);
        barsRow.setPrefHeight(MAX_BAR_HEIGHT + 2);
        barsRow.setStyle("-fx-border-color: transparent transparent #1b2a52 transparent;");
        getChildren().addAll(barsRow, labelsRow);
    }

    /** counts and labels must have the same length (oldest day first). */
    public void setCounts(List<Integer> counts, List<String> labels) {
        barsRow.getChildren().clear();
        labelsRow.getChildren().clear();
        int max = Math.max(1, counts.stream().mapToInt(Integer::intValue).max().orElse(0));

        for (int i = 0; i < counts.size(); i++) {
            int count = counts.get(i);

            Region bar = new Region();
            bar.setMinWidth(0);
            bar.setPrefWidth(10);
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setPrefHeight(Math.max(2, MAX_BAR_HEIGHT * count / max));
            bar.setStyle("-fx-background-radius: 4 4 0 0; -fx-background-color: "
                    + (count == 0 ? "#1b2a52" : "#4b8bff") + ";");
            Tooltip.install(bar, new Tooltip(labels.get(i) + ": " + count));
            HBox.setHgrow(bar, Priority.ALWAYS);
            barsRow.getChildren().add(bar);

            Label label = new Label(labels.get(i));
            label.getStyleClass().add("muted");
            label.setAlignment(Pos.CENTER);
            label.setMinWidth(0);
            label.setPrefWidth(10);
            label.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(label, Priority.ALWAYS);
            labelsRow.getChildren().add(label);
        }
    }
}
