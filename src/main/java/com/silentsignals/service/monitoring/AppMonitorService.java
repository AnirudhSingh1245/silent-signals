package com.silentsignals.service.monitoring;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.util.PathUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Periodically checks running OS processes using ProcessHandle and logs launches
 * of user-selected monitored applications.
 */
public class AppMonitorService {

    /** Minimal snapshot of one running process (allows unit testing without spawning OS processes). */
    public record ProcessSnapshot(long pid, String commandPath) {
    }

    private static final long POLL_INTERVAL_MS = 2500L;
    private static final long LAUNCH_COOLDOWN_MS = 5000L;

    private final ApplicationDao applicationDao;
    private final ActivityLogDao activityLogDao;
    private final Runnable onActivityLogged;
    private final long cooldownMs;

    private final Set<Long> knownPids = new HashSet<>();
    private final Map<Long, Long> lastLoggedAtByAppId = new HashMap<>();
    private ScheduledExecutorService executor;
    private volatile boolean running;

    public AppMonitorService(ApplicationDao applicationDao,
                             ActivityLogDao activityLogDao,
                             Runnable onActivityLogged) {
        this(applicationDao, activityLogDao, onActivityLogged, LAUNCH_COOLDOWN_MS);
    }

    public AppMonitorService(ApplicationDao applicationDao,
                             ActivityLogDao activityLogDao,
                             Runnable onActivityLogged,
                             long cooldownMs) {
        this.applicationDao = applicationDao;
        this.activityLogDao = activityLogDao;
        this.onActivityLogged = onActivityLogged != null ? onActivityLogged : () -> {};
        this.cooldownMs = cooldownMs;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        knownPids.clear();
        for (ProcessSnapshot p : captureProcesses()) {
            knownPids.add(p.pid());
        }
        running = true;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "SilentSignals-AppMonitor");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::pollSafely, POLL_INTERVAL_MS, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        running = false;
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        knownPids.clear();
    }

    public boolean isRunning() {
        return running;
    }

    private void pollSafely() {
        if (!running) {
            return;
        }
        try {
            pollOnce(captureProcesses(), System.currentTimeMillis());
        } catch (RuntimeException e) {
            e.printStackTrace();
        }
    }

    /** Seeds known PIDs without logging (useful in tests or initial baseline). */
    public synchronized void seedKnownProcesses(List<ProcessSnapshot> snapshots) {
        knownPids.clear();
        for (ProcessSnapshot s : snapshots) {
            knownPids.add(s.pid());
        }
    }

    /**
     * Compares current processes against previously seen PIDs and logs any newly started
     * process that matches a MONITORED application.
     *
     * @return number of app launches logged in this cycle.
     */
    public synchronized int pollOnce(List<ProcessSnapshot> currentProcesses, long nowMillis) {
        List<MonitoredApp> monitoredApps = applicationDao.findByStatus(MonitorStatus.MONITORED);
        if (monitoredApps.isEmpty()) {
            updateKnownPids(currentProcesses);
            return 0;
        }

        Map<String, MonitoredApp> byExactPath = new HashMap<>();
        Map<String, MonitoredApp> byExeName = new HashMap<>();
        for (MonitoredApp app : monitoredApps) {
            byExactPath.put(PathUtil.normalizePath(app.executablePath()).toLowerCase(Locale.ROOT), app);
            byExeName.putIfAbsent(app.executableName().toLowerCase(Locale.ROOT), app);
        }

        Set<Long> nextPids = new HashSet<>();
        int logged = 0;

        for (ProcessSnapshot proc : currentProcesses) {
            nextPids.add(proc.pid());
            if (knownPids.contains(proc.pid())) {
                continue;
            }
            if (proc.commandPath() == null || proc.commandPath().isBlank()) {
                continue;
            }
            String normalizedPath = PathUtil.normalizePath(proc.commandPath()).toLowerCase(Locale.ROOT);
            String exeName = PathUtil.extractExecutableName(normalizedPath);

            MonitoredApp matched = byExactPath.get(normalizedPath);
            if (matched == null && !exeName.isBlank()) {
                matched = byExeName.get(exeName);
            }
            if (matched == null) {
                continue;
            }

            Long prevLogged = lastLoggedAtByAppId.get(matched.id());
            if (prevLogged != null && (nowMillis - prevLogged) < cooldownMs) {
                continue;
            }

            activityLogDao.logAppLaunch(matched.id(), nowMillis);
            lastLoggedAtByAppId.put(matched.id(), nowMillis);
            logged++;
        }

        knownPids.clear();
        knownPids.addAll(nextPids);

        if (logged > 0) {
            onActivityLogged.run();
        }
        return logged;
    }

    private void updateKnownPids(List<ProcessSnapshot> currentProcesses) {
        knownPids.clear();
        for (ProcessSnapshot proc : currentProcesses) {
            knownPids.add(proc.pid());
        }
    }

    private static List<ProcessSnapshot> captureProcesses() {
        List<ProcessSnapshot> list = new ArrayList<>();
        ProcessHandle.allProcesses().forEach(handle -> {
            Optional<String> cmd = handle.info().command();
            list.add(new ProcessSnapshot(handle.pid(), cmd.orElse(null)));
        });
        return list;
    }
}
