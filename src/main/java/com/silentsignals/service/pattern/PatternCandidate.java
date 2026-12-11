package com.silentsignals.service.pattern;

import java.util.List;

/** A recurring workflow candidate produced by PatternDetector. */
public record PatternCandidate(
        String fingerprint,
        String name,
        List<TokenizedEvent> steps,
        int occurrenceCount,
        double confidence,
        double frequencyPerWeek,
        int recurrenceScore,
        long firstSeenAt,
        long lastSeenAt,
        String explanation) {

    public List<String> eventKeys() {
        return steps.stream().map(TokenizedEvent::eventKey).toList();
    }
}
