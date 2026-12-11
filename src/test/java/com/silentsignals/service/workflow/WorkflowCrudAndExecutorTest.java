package com.silentsignals.service.workflow;

import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.dao.WorkflowActionDao;
import com.silentsignals.dao.WorkflowDao;
import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.WorkflowActionDraft;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.service.WorkflowService;
import com.silentsignals.service.workflow.WorkflowExecutor.ExecutionResult;
import com.silentsignals.service.workflow.WorkflowExecutor.LaunchBackend;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowCrudAndExecutorTest {

    @TempDir
    Path tempDir;

    private ApplicationDao applicationDao;
    private WorkflowService workflowService;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager dm = new DatabaseManager(tempDir.resolve("workflow-test.db"));
        new SchemaInitializer(dm).initialize();
        applicationDao = new ApplicationDao(dm);
        workflowService = new WorkflowService(
                new WorkflowDao(dm),
                new WorkflowActionDao(dm),
                applicationDao);
    }

    @Test
    void createReorderUpdateAndDeleteWorkflow() throws Exception {
        Path fakeExe = Files.writeString(tempDir.resolve("idea64.exe"), "stub");
        Path docFile = Files.writeString(tempDir.resolve("notes.md"), "hello");
        MonitoredApp app = applicationDao.insert("IntelliJ", "idea64.exe", fakeExe.toString(), MonitorStatus.MONITORED);

        long id = workflowService.createWorkflow("Dev Routine", "Open IDE and notes", null, List.of(
                WorkflowActionDraft.openApplication(app.id(), app.displayName(), app.executablePath()),
                WorkflowActionDraft.openFile(docFile.toString())));

        assertThrows(IllegalArgumentException.class,
                () -> workflowService.createWorkflow("", "desc", null, List.of(WorkflowActionDraft.openFile(docFile.toString()))));

        WorkflowDetail detail = workflowService.getDetail(id).orElseThrow();
        assertEquals(2, detail.actions().size());
        assertEquals(1, detail.actions().get(0).position());
        assertEquals(app.id(), detail.actions().get(0).applicationId());
        assertEquals(docFile.toString(), detail.actions().get(1).filePath());

        // Reorder: file first, app second
        workflowService.updateWorkflow(id, "Dev Routine v2", "Swapped", List.of(
                WorkflowActionDraft.openFile(docFile.toString()),
                WorkflowActionDraft.openApplication(app.id(), app.displayName(), app.executablePath())));

        WorkflowDetail updated = workflowService.getDetail(id).orElseThrow();
        assertEquals("Dev Routine v2", updated.name());
        assertEquals(docFile.toString(), updated.actions().get(0).filePath());
        assertEquals(app.id(), updated.actions().get(1).applicationId());

        workflowService.delete(id);
        assertEquals(0, workflowService.countAll());
        assertTrue(applicationDao.findById(app.id()).isPresent());
    }

    @Test
    void draftsFromPatternKeepOnlyExistingApplications() {
        MonitoredApp app = applicationDao.insert("Chrome", "chrome.exe", "C:/chrome.exe", MonitorStatus.MONITORED);
        List<PatternEvent> steps = List.of(
                new PatternEvent(1, 1, 1, ActivityType.APP_LAUNCH, "APP:chrome", app.id(), null, null, "Chrome"),
                new PatternEvent(2, 1, 2, ActivityType.FILE_MODIFIED, "FILE_MODIFIED:folder1:.java", null, 1L, ".java", "Modified .java"));

        List<WorkflowActionDraft> drafts = workflowService.draftFromPatternSteps(steps);
        assertEquals(1, drafts.size());
        assertEquals(app.id(), drafts.get(0).applicationId());
    }

    @Test
    void executorRunsValidActionsInOrderAndReportsMissingTargets() throws Exception {
        Path fakeExe = Files.writeString(tempDir.resolve("editor.exe"), "stub");
        Path docFile = Files.writeString(tempDir.resolve("plan.txt"), "hi");
        MonitoredApp app = applicationDao.insert("Editor", "editor.exe", fakeExe.toString(), MonitorStatus.MONITORED);

        long id = workflowService.createWorkflow("Launch Pack", null, null, List.of(
                WorkflowActionDraft.openApplication(app.id(), app.displayName(), app.executablePath()),
                WorkflowActionDraft.openFile(docFile.toString()),
                WorkflowActionDraft.openFile(tempDir.resolve("missing.txt").toString())));

        List<String> launched = new ArrayList<>();
        WorkflowExecutor executor = new WorkflowExecutor(workflowService, new LaunchBackend() {
            @Override
            public void launchApplication(Path executablePath) {
                launched.add("APP:" + executablePath.getFileName());
            }

            @Override
            public void openFile(Path filePath) {
                launched.add("FILE:" + filePath.getFileName());
            }
        });

        WorkflowDetail detail = workflowService.getDetail(id).orElseThrow();
        ExecutionResult result = executor.execute(detail);

        assertEquals(2, result.succeededCount());
        assertEquals(3, result.totalCount());
        assertFalse(result.allSucceeded());
        assertEquals(1, result.errors().size());
        assertEquals(List.of("APP:editor.exe", "FILE:plan.txt"), launched);
        assertNotNull(workflowService.getDetail(id).orElseThrow().lastExecutedAt());
    }
}
