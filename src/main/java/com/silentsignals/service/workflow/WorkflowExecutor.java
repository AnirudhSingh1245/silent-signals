package com.silentsignals.service.workflow;

import com.silentsignals.model.WorkflowAction;
import com.silentsignals.model.WorkflowActionType;
import com.silentsignals.model.WorkflowDetail;
import com.silentsignals.service.WorkflowService;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Safely executes saved workflows after explicit user confirmation.
 * Only two action types are permitted: OPEN_APPLICATION and OPEN_FILE.
 * Never constructs or invokes shell commands.
 */
public class WorkflowExecutor {

    /** Abstraction for launching an app or file (makes execution unit-testable). */
    public interface LaunchBackend {
        void launchApplication(Path executablePath) throws IOException;

        void openFile(Path filePath) throws IOException;
    }

    public record ExecutionResult(int succeededCount, int totalCount, List<String> errors) {
        public boolean allSucceeded() {
            return errors.isEmpty();
        }
    }

    private final WorkflowService workflowService;
    private final LaunchBackend backend;

    public WorkflowExecutor(WorkflowService workflowService) {
        this(workflowService, new DesktopLaunchBackend());
    }

    public WorkflowExecutor(WorkflowService workflowService, LaunchBackend backend) {
        this.workflowService = workflowService;
        this.backend = backend;
    }

    public ExecutionResult execute(WorkflowDetail workflow) {
        if (workflow == null || workflow.actions().isEmpty()) {
            return new ExecutionResult(0, 0, List.of("Workflow has no actions."));
        }

        int succeeded = 0;
        List<String> errors = new ArrayList<>();

        for (WorkflowAction action : workflow.actions()) {
            try {
                if (action.actionType() == WorkflowActionType.OPEN_APPLICATION) {
                    if (action.appExecutablePath() == null || action.appExecutablePath().isBlank()) {
                        throw new IOException("Application executable path is missing.");
                    }
                    Path exe = Paths.get(action.appExecutablePath());
                    if (!Files.isRegularFile(exe)) {
                        throw new IOException("Executable not found: " + exe);
                    }
                    backend.launchApplication(exe);
                } else if (action.actionType() == WorkflowActionType.OPEN_FILE) {
                    if (action.filePath() == null || action.filePath().isBlank()) {
                        throw new IOException("File path is missing.");
                    }
                    Path file = Paths.get(action.filePath());
                    if (!Files.exists(file)) {
                        throw new IOException("File not found: " + file);
                    }
                    backend.openFile(file);
                }
                succeeded++;
            } catch (Exception e) {
                errors.add("Step " + action.position() + " (" + action.targetLabel() + "): " + e.getMessage());
            }
        }

        if (succeeded > 0) {
            workflowService.markExecuted(workflow.id());
        }
        return new ExecutionResult(succeeded, workflow.actions().size(), List.copyOf(errors));
    }

    private static final class DesktopLaunchBackend implements LaunchBackend {
        @Override
        public void launchApplication(Path executablePath) throws IOException {
            ProcessBuilder builder = new ProcessBuilder(executablePath.toAbsolutePath().toString());
            Path parent = executablePath.getParent();
            if (parent != null && Files.isDirectory(parent)) {
                builder.directory(parent.toFile());
            }
            builder.start();
        }

        @Override
        public void openFile(Path filePath) throws IOException {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(filePath.toFile());
                return;
            }
            // Fallback for headless/unsupported Desktop environments on Windows
            new ProcessBuilder("explorer.exe", filePath.toAbsolutePath().toString()).start();
        }
    }
}
