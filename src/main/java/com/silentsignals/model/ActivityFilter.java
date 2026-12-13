package com.silentsignals.model;

import java.time.LocalDate;

/** Filter criteria for querying the Activity Timeline. */
public record ActivityFilter(
        LocalDate fromDate,
        LocalDate toDate,
        ActivityType activityType,
        Long applicationId,
        String searchText) {

    public static ActivityFilter empty() {
        return new ActivityFilter(null, null, null, null, null);
    }
}
