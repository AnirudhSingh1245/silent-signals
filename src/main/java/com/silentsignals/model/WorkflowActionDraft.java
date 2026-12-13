package com.silentsignals.model;

/** Unsaved action item used by the Workflow Builder before persisting. */
public record WorkflowActionDraft(
        WorkflowActionType actionType,
        Long applicationId,
        String filePath,
        String displayLabel) {

    public static WorkflowActionDraft openApplication(long applicationId, String displayName, String executablePath) {
        return new WorkflowActionDraft(
                WorkflowActionType.OPEN_APPLICATION,
                applicationId,
                null,
                "Open Application: " + displayName + " (" + executablePath + ")");
    }

    public static WorkflowActionDraft openFile(String filePath) {
        return new WorkflowActionDraft(
                WorkflowActionType.OPEN_FILE,
                null,
                filePath,
                "Open File: " + filePath);
    }
}
