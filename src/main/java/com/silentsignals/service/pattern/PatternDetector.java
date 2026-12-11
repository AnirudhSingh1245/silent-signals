package com.silentsignals.service.pattern;

import com.silentsignals.model.ActivityType;
import com.silentsignals.model.RawActivityEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java recurring pattern miner.
 *Pipeline: tokenize -> sessionize -> mine contiguous n-grams -> filter & subsume -> score & fingerprint.
 */
public class PatternDetector {

    private static final int MIN_LENGTH = 2;
    private static final long MILLIS_PER_DAY = 86_400_000L;

    private static final class SequenceStats {
        final List<TokenizedEvent> representativeSteps;
        int support;
        long firstSeenAt = Long.MAX_VALUE;
        long lastSeenAt = Long.MIN_VALUE;

        SequenceStats(List<TokenizedEvent> representativeSteps) {
            this.representativeSteps = representativeSteps;
        }

        void recordSessionOccurrence(long startAt, long endAt) {
            support++;
            if (startAt < firstSeenAt) {
                firstSeenAt = startAt;
            }
            if (endAt > lastSeenAt) {
                lastSeenAt = endAt;
            }
        }
    }

    public List<PatternCandidate> detect(List<RawActivityEvent> rawEvents,
                                         int sessionGapMinutes,
                                         int minOccurrences,
                                         int maxPatternLength) {
        if (rawEvents == null || rawEvents.isEmpty()) {
            return List.of();
        }
        int effectiveMinOcc = Math.max(2, minOccurrences);
        int effectiveMaxLen = Math.max(MIN_LENGTH, maxPatternLength);

        List<List<TokenizedEvent>> sessions = SessionBuilder.buildSessions(rawEvents, sessionGapMinutes);
        if (sessions.isEmpty()) {
            return List.of();
        }

        // Count how many distinct sessions contain each eventKey (for confidence denominator)
        Map<String, Integer> sessionsContainingKey = new HashMap<>();
        Map<List<String>, SequenceStats> candidatesByKeys = new LinkedHashMap<>();

        long globalMinTime = Long.MAX_VALUE;
        long globalMaxTime = Long.MIN_VALUE;

        for (List<TokenizedEvent> session : sessions) {
            Set<String> seenKeysInSession = new HashSet<>();
            for (TokenizedEvent ev : session) {
                seenKeysInSession.add(ev.eventKey());
                if (ev.occurredAt() < globalMinTime) {
                    globalMinTime = ev.occurredAt();
                }
                if (ev.occurredAt() > globalMaxTime) {
                    globalMaxTime = ev.occurredAt();
                }
            }
            for (String key : seenKeysInSession) {
                sessionsContainingKey.merge(key, 1, Integer::sum);
            }

            Set<List<String>> seenSubsequencesInSession = new HashSet<>();
            int size = session.size();
            for (int start = 0; start < size; start++) {
                int maxEnd = Math.min(size, start + effectiveMaxLen);
                for (int end = start + MIN_LENGTH; end <= maxEnd; end++) {
                    List<TokenizedEvent> slice = session.subList(start, end);
                    List<String> keys = slice.stream().map(TokenizedEvent::eventKey).toList();
                    if (!seenSubsequencesInSession.add(keys)) {
                        continue; // count each distinct sequence at most once per session
                    }
                    SequenceStats stats = candidatesByKeys.computeIfAbsent(
                            keys, k -> new SequenceStats(List.copyOf(slice)));
                    stats.recordSessionOccurrence(
                            slice.get(0).occurredAt(),
                            slice.get(slice.size() - 1).occurredAt());
                }
            }
        }

        // Filter: support >= minOccurrences and must contain at least one APP_LAUNCH
        List<Map.Entry<List<String>, SequenceStats>> eligible = candidatesByKeys.entrySet().stream()
                .filter(e -> e.getValue().support >= effectiveMinOcc)
                .filter(e -> e.getValue().representativeSteps.stream()
                        .anyMatch(step -> step.eventType() == ActivityType.APP_LAUNCH))
                .toList();

        // Subsumption: drop shorter sequence if a longer sequence contains it with the same support
        List<Map.Entry<List<String>, SequenceStats>> maximal = new ArrayList<>();
        for (var entry : eligible) {
            List<String> keys = entry.getKey();
            int support = entry.getValue().support;
            boolean subsumed = false;
            for (var other : eligible) {
                if (other == entry) {
                    continue;
                }
                List<String> otherKeys = other.getKey();
                if (otherKeys.size() > keys.size()
                        && other.getValue().support == support
                        && containsContiguous(otherKeys, keys)) {
                    subsumed = true;
                    break;
                }
            }
            if (!subsumed) {
                maximal.add(entry);
            }
        }

        double observedDays = Math.max(1.0, (double) (globalMaxTime - globalMinTime) / MILLIS_PER_DAY);

        List<PatternCandidate> results = new ArrayList<>();
        for (var entry : maximal) {
            List<String> keys = entry.getKey();
            SequenceStats stats = entry.getValue();
            List<TokenizedEvent> steps = stats.representativeSteps;

            String firstKey = keys.get(0);
            int startSessionCount = Math.max(stats.support, sessionsContainingKey.getOrDefault(firstKey, stats.support));
            double confidence = Math.min(1.0, (double) stats.support / startSessionCount);
            double frequencyPerWeek = (stats.support / observedDays) * 7.0;
            int recurrenceScore = (int) Math.min(100L, Math.max(0L,
                    Math.round(100.0 * (0.7 * confidence + 0.3 * Math.min(1.0, stats.support / 10.0)))));

            String fingerprint = Fingerprinter.fingerprint(keys);
            String name = ExplanationBuilder.buildPatternName(steps);
            String explanation = ExplanationBuilder.buildExplanation(
                    stats.support,
                    startSessionCount,
                    steps.get(0).displayLabel(),
                    stats.firstSeenAt,
                    stats.lastSeenAt,
                    frequencyPerWeek);

            results.add(new PatternCandidate(
                    fingerprint,
                    name,
                    steps,
                    stats.support,
                    confidence,
                    frequencyPerWeek,
                    recurrenceScore,
                    stats.firstSeenAt,
                    stats.lastSeenAt,
                    explanation));
        }

        results.sort(Comparator
                .comparingInt(PatternCandidate::recurrenceScore).reversed()
                .thenComparingInt(PatternCandidate::occurrenceCount).reversed()
                .thenComparingLong(PatternCandidate::lastSeenAt).reversed());

        return results;
    }

    private static boolean containsContiguous(List<String> longer, List<String> shorter) {
        int limit = longer.size() - shorter.size();
        for (int i = 0; i <= limit; i++) {
            if (longer.subList(i, i + shorter.size()).equals(shorter)) {
                return true;
            }
        }
        return false;
    }
}
