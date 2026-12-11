package com.silentsignals.service;

import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.dao.WorkflowActionDao;
import com.silentsignals.dao.WorkflowDao;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionDraft;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.model.WorkflowSummary;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Business logic around creating, updating, deleting and preparing saved workflows. */
public class WorkflowService {

    private final WorkflowDao workflowDao;
    private final WorkflowActionDao actionDao;
    private final ApplicationDao applicationDao;

    public WorkflowService(WorkflowDao workflowDao) {
        this(workflowDao, null, null);
    }

    public WorkflowService(WorkflowDao workflowDao, WorkflowActionDao actionDao, ApplicationDao applicationDao) {
        this.workflowDao = workflowDao;
        this.actionDao = actionDao;
        this.applicationDao = applicationDao;
    }

    public int countAll() {
        return workflowDao.countAll();
    }

    public List<WorkflowSummary> getAll() {
        return workflowDao.findAll();
    }

    public Optional<WorkflowDetail> getDetail(long workflowId) {
        return workflowDao.findDetail(workflowId);
    }

    public List<WorkflowAction> getActions(long workflowId) {
        if (actionDao == null) {
            return workflowDao.findDetail(workflowId).map(WorkflowDetail::actions).orElse(List.of());
        }
        return actionDao.findByWorkflowId(workflowId);
    }

    public long createWorkflow(String name, String description, Long sourcePatternId,
                               List<WorkflowActionDraft> actions) {
        validate(name, actions);
        return workflowDao.createWorkflow(name.trim(), description, sourcePatternId, actions);
    }

    public void updateWorkflow(long workflowId, String name, String description,
                               List<WorkflowActionDraft> actions) {
        validate(name, actions);
        workflowDao.updateWorkflow(workflowId, name.trim(), description, actions);
    }

    public void delete(long workflowId) {
        workflowDao.deleteById(workflowId);
    }

    public void markExecuted(long workflowId) {
        workflowDao.markExecuted(workflowId, System.currentTimeMillis());
    }

    /**
     * Converts a detected pattern's steps into safe workflow action drafts.
     * Application launch steps become OPEN_APPLICATION actions if the application still exists.
     */
    public List<WorkflowActionDraft> draftFromPatternSteps(List<PatternEvent> steps) {
        List<WorkflowActionDraft> drafts = new ArrayList<>();
        if (steps == null) {
            return drafts;
        }
        for (PatternEvent step : steps) {
            if (step.eventType() == ActivityType.APP_LAUNCH && step.applicationId() != null && applicationDao != null) {
                Optional<MonitoredApp> app = applicationDao.findById(step.applicationId());
                if (app.isPresent()) {
                    MonitoredApp a = app.get();
                    drafts.add(WorkflowActionDraft.openApplication(a.id(), a.displayName(), a.executablePath()));
                }
            }
        }
        return drafts;
    }

    private static void validate(String name, List<WorkflowActionDraft> actions) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Workflow name cannot be empty.");
        }
        if (actions == null || actions.isEmpty()) {
            throw new IllegalArgumentException("Add at least one action to the workflow.");
        }
    }
}
