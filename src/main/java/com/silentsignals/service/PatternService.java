package com.silentsignals.service;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.DetectedPatternDao;
import com.silentsignals.dao.PatternEventDao;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternStatus;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.RawActivityEvent;
import com.silentsignals.service.pattern.PatternCandidate;
import com.silentsignals.service.pattern.PatternDetector;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Business logic around detecting, reviewing, accepting and dismissing recurring patterns. */
public class PatternService {

    private final DetectedPatternDao patternDao;
    private final PatternEventDao patternEventDao;
    private final ActivityLogDao activityLogDao;
    private final SettingsService settingsService;
    private final PatternDetector detector = new PatternDetector();

    public PatternService(DetectedPatternDao patternDao) {
        this(patternDao, null, null, null);
    }

    public PatternService(DetectedPatternDao patternDao,
                          PatternEventDao patternEventDao,
                          ActivityLogDao activityLogDao,
                          SettingsService settingsService) {
        this.patternDao = patternDao;
        this.patternEventDao = patternEventDao;
        this.activityLogDao = activityLogDao;
        this.settingsService = settingsService;
    }

    public int countActive() {
        return patternDao.countActive();
    }

    public List<PatternSummary> getActive(int limit) {
        return patternDao.findActive(limit);
    }

    public List<PatternSummary> getRecentSuggestions(int limit) {
        return patternDao.findSuggested(limit);
    }

    public List<PatternEvent> getSteps(long patternId) {
        if (patternEventDao == null) {
            return List.of();
        }
        return patternEventDao.findByPatternId(patternId);
    }

    public void acceptPattern(long patternId) {
        patternDao.updateStatus(patternId, PatternStatus.ACCEPTED);
    }

    public void dismissPattern(long patternId) {
        patternDao.updateStatus(patternId, PatternStatus.DISMISSED);
    }

    /**
     * Mines recurring patterns from recent activity logs using the user's configured thresholds,
     * persists new/updated patterns, and returns the number of candidate patterns found.
     */
    public int runDetection() {
        if (activityLogDao == null || settingsService == null) {
            throw new IllegalStateException("PatternService requires ActivityLogDao and SettingsService to run detection.");
        }
        int windowDays = settingsService.getAnalysisWindowDays();
        int sessionGapMinutes = settingsService.getSessionGapMinutes();
        int minOccurrences = settingsService.getMinPatternOccurrences();
        int maxLength = settingsService.getMaxPatternLength();

        long sinceMillis = LocalDate.now().minusDays(Math.max(0, windowDays - 1L))
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        List<RawActivityEvent> rawEvents = activityLogDao.findRawSince(sinceMillis);
        List<PatternCandidate> candidates = detector.detect(
                rawEvents, sessionGapMinutes, minOccurrences, maxLength);
        patternDao.upsertCandidates(candidates);
        return candidates.size();
    }
}
