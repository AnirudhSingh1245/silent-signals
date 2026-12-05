package com.silentsignals.model;

/** The parts of a detected pattern that the pages need. */
public record PatternSummary(
        long id,
        String name,
        int sequenceLength,
        int occurrenceCount,
        int recurrenceScore,
        long lastSeenAt,
        String explanation,
        String status) {
}
