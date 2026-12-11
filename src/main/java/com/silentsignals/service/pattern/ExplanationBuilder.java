package com.silentsignals.service.pattern;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Builds readable pattern names and plain-language explanations. */
public final class ExplanationBuilder {

    private static final DateTimeFormatter SHORT_DATE =
            DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private ExplanationBuilder() {
    }

    public static String buildPatternName(List<TokenizedEvent> steps) {
        if (steps == null || steps.isEmpty()) {
            return "Workflow";
        }
        List<String> labels = steps.stream()
                .map(TokenizedEvent::displayLabel)
                .toList();
        String joined = String.join(" \u2192 ", labels);
        if (joined.length() <= 80) {
            return joined;
        }
        return labels.get(0) + " \u2192 \u2026 \u2192 " + labels.get(labels.size() - 1)
                + " (" + labels.size() + " steps)";
    }

    public static String buildExplanation(int occurrenceCount,
                                          int startStepSessionCount,
                                          String firstStepLabel,
                                          long firstSeenAt,
                                          long lastSeenAt,
                                          double frequencyPerWeek) {
        String start = SHORT_DATE.format(Instant.ofEpochMilli(firstSeenAt).atZone(ZoneId.systemDefault()));
        String end = SHORT_DATE.format(Instant.ofEpochMilli(lastSeenAt).atZone(ZoneId.systemDefault()));
        String dateRange = start.equals(end) ? "on " + start : "between " + start + " and " + end;

        return String.format(Locale.ENGLISH,
                "Seen in %d of %d sessions starting with %s %s, about %.1f times per week.",
                occurrenceCount,
                Math.max(occurrenceCount, startStepSessionCount),
                firstStepLabel,
                dateRange,
                frequencyPerWeek);
    }
}
