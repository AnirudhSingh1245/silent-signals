package com.silentsignals.service;

import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.util.PathUtil;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Manages applications that Silent Signals monitors or excludes. */
public class ApplicationService {

    /** Lightweight snapshot of a running desktop process for the app picker. */
    public record RunningProcessOption(String displayName, String executableName, String executablePath) {
        @Override
        public String toString() {
            return displayName + " (" + executableName + ")";
        }
    }

    private final ApplicationDao applicationDao;

    public ApplicationService(ApplicationDao applicationDao) {
        this.applicationDao = applicationDao;
    }

    public List<MonitoredApp> getAll() {
        return applicationDao.findAll();
    }

    public List<MonitoredApp> getMonitored() {
        return applicationDao.findByStatus(MonitorStatus.MONITORED);
    }

    public Optional<MonitoredApp> findById(long id) {
        return applicationDao.findById(id);
    }

    public MonitoredApp addApplication(String displayName, String rawExecutablePath, MonitorStatus status) {
        String normalizedPath = PathUtil.normalizePath(rawExecutablePath);
        if (normalizedPath.isBlank()) {
            throw new IllegalArgumentException("Executable path cannot be empty.");
        }
        String exeName = PathUtil.extractExecutableName(normalizedPath);
        if (exeName.isBlank()) {
            throw new IllegalArgumentException("Could not determine executable file name.");
        }
        String finalDisplayName = (displayName == null || displayName.isBlank())
                ? PathUtil.friendlyAppName(normalizedPath)
                : displayName.trim();

        Optional<MonitoredApp> existing = applicationDao.findByExecutablePath(normalizedPath);
        if (existing.isPresent()) {
            throw new IllegalArgumentException(
                    "This executable is already listed as \"" + existing.get().displayName() + "\".");
        }
        return applicationDao.insert(finalDisplayName, exeName, normalizedPath, status);
    }

    public MonitoredApp addApplication(String displayName, Path executablePath, MonitorStatus status) {
        if (executablePath == null) {
            throw new IllegalArgumentException("Please choose an application executable.");
        }
        return addApplication(displayName, executablePath.toString(), status);
    }

    public void setStatus(long id, MonitorStatus status) {
        applicationDao.updateStatus(id, status);
    }

    public boolean isUsedInWorkflow(long id) {
        return applicationDao.isUsedInWorkflow(id);
    }

    public void remove(long id) {
        applicationDao.deleteById(id);
    }

    /** Lists distinct running processes that expose an executable path via ProcessHandle. */
    public List<RunningProcessOption> listRunningProcesses() {
        Map<String, RunningProcessOption> byPath = new LinkedHashMap<>();
        ProcessHandle.allProcesses().forEach(handle -> {
            Optional<String> cmdOpt = handle.info().command();
            if (cmdOpt.isEmpty()) {
                return;
            }
            String normalized = PathUtil.normalizePath(cmdOpt.get());
            String exeName = PathUtil.extractExecutableName(normalized);
            if (exeName.isBlank()) {
                return;
            }
            String key = normalized.toLowerCase(Locale.ROOT);
            byPath.putIfAbsent(key, new RunningProcessOption(
                    PathUtil.friendlyAppName(normalized), exeName, normalized));
        });
        return byPath.values().stream()
                .sorted(Comparator.comparing(RunningProcessOption::displayName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
