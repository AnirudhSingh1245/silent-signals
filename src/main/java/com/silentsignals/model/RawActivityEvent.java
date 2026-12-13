package com.silentsignals.model;

/** Raw activity row enriched with application/folder metadata for pattern detection. */
public record RawActivityEvent(
        long id,
        ActivityType activityType,
        long occurredAt,
        Long applicationId,
        String appDisplayName,
        String executableName,
        Long folderId,
        String folderPath,
        String fileName,
        String filePath) {
}
