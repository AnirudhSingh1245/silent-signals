package com.silentsignals.service;

import com.silentsignals.dao.WorkflowDao;
import com.silentsignals.model.WorkflowSummary;

import java.util.List;

/** Business logic around saved workflows. */
public class WorkflowService {

    private final WorkflowDao workflowDao;

    public WorkflowService(WorkflowDao workflowDao) {
        this.workflowDao = workflowDao;
    }

    public int countAll() {
        return workflowDao.countAll();
    }

    public List<WorkflowSummary> getAll() {
        return workflowDao.findAll();
    }
}
