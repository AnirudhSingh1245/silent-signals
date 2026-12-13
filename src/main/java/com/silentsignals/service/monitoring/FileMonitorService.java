package com.silentsignals.service.monitoring;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.MonitoredFolderDao;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.util.PathUtil;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Watches user-selected folders using Java WatchService, applies ignore & exclusion rules,
 * debounces rapid bursts, and logs file metadata (never file contents).
 */
public class FileMonitorService {

    private static final long DEFAULT_DEBOUNCE_MS = 1500L;

    private static final Set<String> IGNORED_DIR_NAMES = Set.of(
            ".git", ".svn", ".hg", ".idea", ".vscode", "target", "build", "dist", "out", "node_modules", "__pycache__");

    private static final Set<String> IGNORED_EXTENSIONS = Set.of(
            ".tmp", ".temp", ".part", ".crdownload", ".swp", ".swx", ".db-wal", ".db-shm", ".db-journal", ".lock");

    private static final Set<String> IGNORED_EXACT_NAMES = Set.of(
            ".ds_store", "thumbs.db", "desktop.ini");

    private record WatchedRoot(long folderId, Path rootPath, boolean includeSubfolders) {
    }

    private final MonitoredFolderDao folderDao;
    private final ActivityLogDao activityLogDao;
    private final Runnable onActivityLogged;
    private final long debounceMs;

    private final Map<WatchKey, WatchedRoot> keys = new ConcurrentHashMap<>();
    private final Map<String, Long> recentEvents = new HashMap<>();
    private Set<Path> excludedPaths = new HashSet<>();

    private WatchService watchService;
    private Thread workerThread;
    private volatile boolean running;

    public FileMonitorService(MonitoredFolderDao folderDao,
                              ActivityLogDao activityLogDao,
                              Runnable onActivityLogged) {
        this(folderDao, activityLogDao, onActivityLogged, DEFAULT_DEBOUNCE_MS);
    }

    public FileMonitorService(MonitoredFolderDao folderDao,
                              ActivityLogDao activityLogDao,
                              Runnable onActivityLogged,
                              long debounceMs) {
        this.folderDao = folderDao;
        this.activityLogDao = activityLogDao;
        this.onActivityLogged = onActivityLogged != null ? onActivityLogged : () -> {};
        this.debounceMs = debounceMs;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        List<MonitoredFolder> monitored = folderDao.findByStatus(MonitorStatus.MONITORED);
        List<MonitoredFolder> excluded = folderDao.findByStatus(MonitorStatus.EXCLUDED);

        Set<Path> excludedSet = new HashSet<>();
        for (MonitoredFolder f : excluded) {
            excludedSet.add(Paths.get(f.folderPath()).toAbsolutePath().normalize());
        }
        this.excludedPaths = excludedSet;

        if (monitored.isEmpty()) {
            return;
        }

        try {
            watchService = FileSystems.getDefault().newWatchService();
            keys.clear();
            for (MonitoredFolder folder : monitored) {
                Path root = Paths.get(folder.folderPath()).toAbsolutePath().normalize();
                if (!Files.isDirectory(root) || isExcludedPath(root)) {
                    continue;
                }
                WatchedRoot watchedRoot = new WatchedRoot(folder.id(), root, folder.includeSubfolders());
                if (folder.includeSubfolders()) {
                    registerTree(root, watchedRoot);
                } else {
                    registerSingle(root, watchedRoot);
                }
            }
            if (keys.isEmpty()) {
                closeWatchService();
                return;
            }
            running = true;
            workerThread = new Thread(this::watchLoop, "SilentSignals-FileMonitor");
            workerThread.setDaemon(true);
            workerThread.start();
        } catch (IOException e) {
            closeWatchService();
            throw new IllegalStateException("Could not start file monitoring", e);
        }
    }

    public synchronized void reload() {
        stop();
        start();
    }

    public synchronized void stop() {
        running = false;
        closeWatchService();
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
        keys.clear();
        synchronized (recentEvents) {
            recentEvents.clear();
        }
    }

    public boolean isRunning() {
        return running;
    }

    private void closeWatchService() {
        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException ignored) {
            }
            watchService = null;
        }
    }

    private void registerSingle(Path dir, WatchedRoot root) throws IOException {
        if (isIgnoredDirectory(dir) || isExcludedPath(dir)) {
            return;
        }
        WatchKey key = dir.register(
                watchService,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE);
        keys.put(key, root);
    }

    private void registerTree(Path startDir, WatchedRoot root) throws IOException {
        Files.walkFileTree(startDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (!dir.equals(startDir) && (isIgnoredDirectory(dir) || isExcludedPath(dir))) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                registerSingle(dir, root);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void watchLoop() {
        while (running) {
            WatchKey key;
            try {
                WatchService ws = this.watchService;
                if (ws == null) {
                    break;
                }
                key = ws.take();
            } catch (InterruptedException | ClosedWatchServiceException e) {
                break;
            }

            WatchedRoot watchedRoot = keys.get(key);
            if (watchedRoot == null) {
                key.reset();
                continue;
            }

            Path watchedDir = (Path) key.watchable();
            boolean loggedAny = false;

            for (WatchEvent<?> event : key.pollEvents()) {
                WatchEvent.Kind<?> kind = event.kind();
                if (kind == StandardWatchEventKinds.OVERFLOW) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                WatchEvent<Path> pathEvent = (WatchEvent<Path>) event;
                Path resolved = watchedDir.resolve(pathEvent.context()).toAbsolutePath().normalize();

                if (kind == StandardWatchEventKinds.ENTRY_CREATE
                        && watchedRoot.includeSubfolders()
                        && Files.isDirectory(resolved)) {
                    try {
                        registerTree(resolved, watchedRoot);
                    } catch (IOException ignored) {
                    }
                    continue;
                }

                // Skip directory events (we track files, not folder metadata noise)
                if (Files.isDirectory(resolved)) {
                    continue;
                }

                ActivityType type = mapEventKind(kind);
                if (type != null && recordFileEventIfAccepted(watchedRoot.folderId(), type, resolved, System.currentTimeMillis())) {
                    loggedAny = true;
                }
            }

            if (loggedAny) {
                onActivityLogged.run();
            }

            boolean valid = key.reset();
            if (!valid) {
                keys.remove(key);
            }
        }
    }

    /**
     * Checks exclusions, ignore rules, and debounce window; logs to DB if accepted.
     * Exposed package/publicly so tests can verify filtering and debouncing directly.
     */
    public boolean recordFileEventIfAccepted(long folderId, ActivityType type, Path resolvedPath, long nowMillis) {
        if (resolvedPath == null || isExcludedPath(resolvedPath)) {
            return false;
        }
        String fileName = PathUtil.extractFileName(resolvedPath.toString());
        if (isIgnoredFileName(fileName)) {
            return false;
        }
        for (Path part : resolvedPath) {
            if (IGNORED_DIR_NAMES.contains(part.toString().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }

        String normalizedPath = resolvedPath.toAbsolutePath().normalize().toString();
        String debounceKey = folderId + "|" + type.name() + "|" + normalizedPath.toLowerCase(Locale.ROOT);
        synchronized (recentEvents) {
            Long prev = recentEvents.get(debounceKey);
            if (prev != null && (nowMillis - prev) < debounceMs) {
                return false;
            }
            recentEvents.put(debounceKey, nowMillis);
            if (recentEvents.size() > 500) {
                recentEvents.entrySet().removeIf(e -> (nowMillis - e.getValue()) > debounceMs * 4);
            }
        }

        activityLogDao.logFileEvent(type, nowMillis, folderId, fileName, normalizedPath);
        return true;
    }

    public boolean isExcludedPath(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        for (Path excluded : excludedPaths) {
            if (normalized.startsWith(excluded)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isIgnoredDirectory(Path dir) {
        Path name = dir.getFileName();
        if (name == null) {
            return false;
        }
        return IGNORED_DIR_NAMES.contains(name.toString().toLowerCase(Locale.ROOT));
    }

    public static boolean isIgnoredFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return true;
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (IGNORED_EXACT_NAMES.contains(lower)) {
            return true;
        }
        if (lower.startsWith("~$") || lower.startsWith(".") || lower.endsWith("~")) {
            return true;
        }
        for (String ext : IGNORED_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    private static ActivityType mapEventKind(WatchEvent.Kind<?> kind) {
        if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
            return ActivityType.FILE_CREATED;
        }
        if (kind == StandardWatchEventKinds.ENTRY_MODIFY) {
            return ActivityType.FILE_MODIFIED;
        }
        if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
            return ActivityType.FILE_DELETED;
        }
        return null;
    }
}
