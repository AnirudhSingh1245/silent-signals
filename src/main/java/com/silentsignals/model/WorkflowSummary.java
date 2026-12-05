package com.silentsignals.model;

/** A saved workflow plus the number of actions it contains. */
public record WorkflowSummary(
        long id,
        String name,
        String description,
        int actionCount,
        long createdAt,
        Long lastExecutedAt) {
}
