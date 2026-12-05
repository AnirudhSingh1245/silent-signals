package com.silentsignals.view;

import javafx.scene.layout.Pane;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;

import java.util.Map;

/** Vector icons drawn from path data on a 24x24 grid. */
public final class Icons {

    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("home", "M3 11l9-8 9 8v10h-6v-6H9v6H3z"),
            Map.entry("clock", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18Z M12 7v5l3 2"),
            Map.entry("pulse", "M3 12h4l3-7 4 14 3-7h4"),
            Map.entry("plus", "M12 5v14M5 12h14"),
            Map.entry("book", "M6 3h12v18l-6-4-6 4z"),
            Map.entry("shield", "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"),
            Map.entry("flow", "M6 3.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z "
                    + "M18 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z "
                    + "M6 15.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z "
                    + "M8.5 6H13a3 3 0 0 1 3 3v.5 M8.5 18H13a3 3 0 0 0 3-3v-.5"));

    private Icons() {
    }

    /** Creates an icon of the given size. colorHex may be null to use the stylesheet color. */
    public static Pane create(String name, double size, String colorHex) {
        String data = PATHS.get(name);
        if (data == null) {
            throw new IllegalArgumentException("Unknown icon: " + name);
        }
        SVGPath path = new SVGPath();
        path.setContent(data);
        path.getStyleClass().add("icon-path");
        if (colorHex != null) {
            path.setStyle("-fx-stroke: " + colorHex + ";");
        }
        path.getTransforms().add(new Scale(size / 24.0, size / 24.0, 0, 0));

        Pane box = new Pane(path);
        box.setPrefSize(size, size);
        box.setMinSize(size, size);
        box.setMaxSize(size, size);
        box.setMouseTransparent(true); // clicks go to the button holding the icon
        return box;
    }
}
