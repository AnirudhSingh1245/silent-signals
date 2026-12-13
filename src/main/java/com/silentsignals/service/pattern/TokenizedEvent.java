package com.silentsignals.service.pattern;

import com.silentsignals.model.ActivityType;

/** Normalized activity token used by sessionization and pattern mining (no timestamp or exact file name). */
public record TokenizedEvent(
        ActivityType eventType,
        String eventKey,
        Long applicationId,
        Long folderId,
        String fileExtension,
        String displayLabel,
        long occurredAt) {
}
