package com.silentsignals.service;

import com.silentsignals.dao.DetectedPatternDao;
import com.silentsignals.model.PatternSummary;

import java.util.List;

/** Business logic around detected patterns. */
public class PatternService {

    private final DetectedPatternDao patternDao;

    public PatternService(DetectedPatternDao patternDao) {
        this.patternDao = patternDao;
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
}
