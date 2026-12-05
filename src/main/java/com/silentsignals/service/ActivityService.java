package com.silentsignals.service;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.model.ActivityRecord;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Business logic around recorded activities. */
public class ActivityService {

    private final ActivityLogDao activityLogDao;

    public ActivityService(ActivityLogDao activityLogDao) {
        this.activityLogDao = activityLogDao;
    }

    public int countAll() {
        return activityLogDao.countAll();
    }

    public int countAppLaunches() {
        return activityLogDao.countAppLaunches();
    }

    public int countFileEvents() {
        return activityLogDao.countFileEvents();
    }

    public List<ActivityRecord> getRecent(int limit) {
        return activityLogDao.findRecent(limit);
    }

    /** One number per day for the last 'days' days, oldest first, zeros for quiet days. */
    public List<Integer> getDailyCounts(int days) {
        Map<LocalDate, Integer> byDay = activityLogDao.countPerDay(days);
        LocalDate today = LocalDate.now();
        List<Integer> counts = new ArrayList<>();
        for (int offset = days - 1; offset >= 0; offset--) {
            counts.add(byDay.getOrDefault(today.minusDays(offset), 0));
        }
        return counts;
    }
}
