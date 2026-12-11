package com.silentsignals.model;

/** One ordered step inside a detected pattern (maps to pattern_events). */
public record PatternEvent(
        long id,
        long patternId,
        int position,
        ActivityType eventType,
        String eventKey,
        Long applicationId,
        Long folderId,
        String fileExtension,
        String displayLabel) {
}
