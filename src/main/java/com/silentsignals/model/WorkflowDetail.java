package com.silentsignals.model;

import java.util.List;

/** Full saved workflow with its ordered list of actions. */
public record WorkflowDetail(
        long id,
        String name,
        String description,
        Long sourcePatternId,
        long createdAt,
        Long lastExecutedAt,
        List<WorkflowAction> actions) {
}
