package com.silentsignals.model;

/** An ordered action inside a saved workflow (maps to workflow_actions + joined app info). */
public record WorkflowAction(
        long id,
        long workflowId,
        int position,
        WorkflowActionType actionType,
        Long applicationId,
        String appDisplayName,
        String appExecutablePath,
        String filePath) {

    public String typeLabel() {
        return actionType == WorkflowActionType.OPEN_APPLICATION ? "Open Application" : "Open File";
    }

    public String targetLabel() {
        if (actionType == WorkflowActionType.OPEN_APPLICATION) {
            String name = appDisplayName != null ? appDisplayName : "(unknown app)";
            String path = appExecutablePath != null ? appExecutablePath : "";
            return path.isBlank() ? name : name + " (" + path + ")";
        }
        return filePath != null ? filePath : "";
    }
}
