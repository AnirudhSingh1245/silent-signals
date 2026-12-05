package com.silentsignals.view;

import com.silentsignals.model.ActivityRecord;
import com.silentsignals.util.DateTimeUtil;
import javafx.scene.control.TableView;

/** A table with Time / Type / Name columns for activity records. */
public class ActivityTable extends TableView<ActivityRecord> {

    public ActivityTable(String emptyMessage) {
        TableSupport.addColumn(this, "Time", 170, r -> DateTimeUtil.formatDateTime(r.occurredAt()));
        TableSupport.addColumn(this, "Type", 130, ActivityRecord::typeLabel);
        TableSupport.addColumn(this, "Application / File", 300, ActivityRecord::subject);
        TableSupport.configure(this, emptyMessage);
    }
}
