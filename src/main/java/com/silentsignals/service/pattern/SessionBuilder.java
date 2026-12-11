package com.silentsignals.service.pattern;

import com.silentsignals.model.ActivityType;
import com.silentsignals.model.RawActivityEvent;
import com.silentsignals.util.PathUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Converts raw activity events into chronologically ordered sessions of normalized tokens,
 * splitting whenever the gap exceeds sessionGapMinutes and collapsing consecutive identical tokens.
 */
public final class SessionBuilder {

    private SessionBuilder() {
    }

    public static List<List<TokenizedEvent>> buildSessions(List<RawActivityEvent> rawEvents, int sessionGapMinutes) {
        if (rawEvents == null || rawEvents.isEmpty()) {
            return List.of();
        }
        long gapMillis = Math.max(1, sessionGapMinutes) * 60_000L;

        List<RawActivityEvent> sorted = rawEvents.stream()
                .sorted(Comparator.comparingLong(RawActivityEvent::occurredAt).thenComparingLong(RawActivityEvent::id))
                .toList();

        List<List<TokenizedEvent>> sessions = new ArrayList<>();
        List<TokenizedEvent> currentSession = new ArrayList<>();
        long lastTimestamp = Long.MIN_VALUE;

        for (RawActivityEvent raw : sorted) {
            TokenizedEvent token = tokenize(raw);
            if (token == null) {
                continue;
            }
            if (!currentSession.isEmpty() && (raw.occurredAt() - lastTimestamp) > gapMillis) {
                sessions.add(List.copyOf(currentSession));
                currentSession = new ArrayList<>();
            }
            if (currentSession.isEmpty()
                    || !currentSession.get(currentSession.size() - 1).eventKey().equals(token.eventKey())) {
                currentSession.add(token);
            }
            lastTimestamp = raw.occurredAt();
        }

        if (!currentSession.isEmpty()) {
            sessions.add(List.copyOf(currentSession));
        }
        return sessions;
    }

    public static TokenizedEvent tokenize(RawActivityEvent raw) {
        if (raw == null || raw.activityType() == null) {
            return null;
        }
        if (raw.activityType() == ActivityType.APP_LAUNCH) {
            String exe = raw.executableName() != null ? raw.executableName().toLowerCase(Locale.ROOT) : "unknown";
            if (exe.endsWith(".exe")) {
                exe = exe.substring(0, exe.length() - 4);
            }
            String display = (raw.appDisplayName() != null && !raw.appDisplayName().isBlank())
                    ? raw.appDisplayName()
                    : exe;
            return new TokenizedEvent(
                    ActivityType.APP_LAUNCH,
                    "APP:" + exe,
                    raw.applicationId(),
                    null,
                    null,
                    display,
                    raw.occurredAt());
        }

        long folderId = raw.folderId() != null ? raw.folderId() : 0L;
        String ext = PathUtil.extractExtension(raw.fileName());
        String folderName = PathUtil.extractFileName(raw.folderPath());
        if (folderName.isBlank()) {
            folderName = "folder " + folderId;
        }
        String verb = switch (raw.activityType()) {
            case FILE_CREATED -> "Created";
            case FILE_MODIFIED -> "Modified";
            case FILE_DELETED -> "Deleted";
            default -> raw.activityType().name();
        };
        String label = verb + " " + ext + " in " + folderName;
        String key = raw.activityType().name() + ":folder" + folderId + ":" + ext;

        return new TokenizedEvent(
                raw.activityType(),
                key,
                null,
                raw.folderId(),
                ext,
                label,
                raw.occurredAt());
    }
}
