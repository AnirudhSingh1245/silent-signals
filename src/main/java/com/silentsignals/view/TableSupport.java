package com.silentsignals.view;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.Function;

/** Small helpers that keep the table code in the pages short. */
public final class TableSupport {

    private TableSupport() {
    }

    /** Adds a text column. valueFn turns one row object into the text shown in this column. */
    public static <T> void addColumn(TableView<T> table, String title, double width,
                                     Function<T, String> valueFn) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new SimpleStringProperty(valueFn.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    /** Common table settings: resize policy, empty-state message, and growing to fill the page. */
    public static <T> void configure(TableView<T> table, String emptyMessage) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(emptyMessage));
        VBox.setVgrow(table, Priority.ALWAYS);
    }
}
