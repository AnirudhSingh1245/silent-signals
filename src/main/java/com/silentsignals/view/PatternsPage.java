package com.silentsignals.view;

import com.silentsignals.model.PatternSummary;
import com.silentsignals.service.PatternService;
import com.silentsignals.util.DateTimeUtil;
import javafx.collections.FXCollections;
import javafx.scene.control.TableView;

/** Lists detected patterns. Create-workflow and dismiss buttons come after detection exists. */
public class PatternsPage extends BasePage {

    private final PatternService patternService;
    private final TableView<PatternSummary> table = new TableView<>();

    public PatternsPage(PatternService patternService) {
        super("Detected Patterns",
                "Recurring workflows that Silent Signals found in your activity. "
                        + "Nothing is ever executed without your approval.");
        this.patternService = patternService;

        TableSupport.addColumn(table, "Pattern", 240, PatternSummary::name);
        TableSupport.addColumn(table, "Steps", 70, p -> String.valueOf(p.sequenceLength()));
        TableSupport.addColumn(table, "Repetitions", 100, p -> String.valueOf(p.occurrenceCount()));
        TableSupport.addColumn(table, "Score", 70, p -> String.valueOf(p.recurrenceScore()));
        TableSupport.addColumn(table, "Last detected", 160, p -> DateTimeUtil.formatDateTime(p.lastSeenAt()));
        TableSupport.addColumn(table, "Why it was detected", 400, PatternSummary::explanation);
        TableSupport.configure(table,
                "No patterns yet. They appear after enough activity has been recorded.");

        getChildren().add(table);
    }

    @Override
    protected void load() {
        table.setItems(FXCollections.observableArrayList(patternService.getActive(500)));
    }
}
