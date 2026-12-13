package com.silentsignals.service;

import com.silentsignals.dao.MonitoredFolderDao;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.util.PathUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

/** Manages folders that Silent Signals watches or excludes. */
public class FolderService {

    private final MonitoredFolderDao folderDao;

    public FolderService(MonitoredFolderDao folderDao) {
        this.folderDao = folderDao;
    }

    public List<MonitoredFolder> getAll() {
        return folderDao.findAll();
    }

    public List<MonitoredFolder> getMonitored() {
        return folderDao.findByStatus(MonitorStatus.MONITORED);
    }

    public List<MonitoredFolder> getExcluded() {
        return folderDao.findByStatus(MonitorStatus.EXCLUDED);
    }

    public MonitoredFolder addFolder(String rawFolderPath, MonitorStatus status, boolean includeSubfolders) {
        String normalized = PathUtil.normalizePath(rawFolderPath);
        if (normalized.isBlank()) {
            throw new IllegalArgumentException("Folder path cannot be empty.");
        }
        Path path = Paths.get(normalized);
        if (!Files.isDirectory(path)) {
            throw new IllegalArgumentException("Folder does not exist: " + normalized);
        }
        Optional<MonitoredFolder> existing = folderDao.findByPath(normalized);
        if (existing.isPresent()) {
            throw new IllegalArgumentException("This folder is already listed.");
        }
        return folderDao.insert(normalized, status, includeSubfolders);
    }

    public MonitoredFolder addFolder(Path folderPath, MonitorStatus status, boolean includeSubfolders) {
        if (folderPath == null) {
            throw new IllegalArgumentException("Please choose a folder.");
        }
        return addFolder(folderPath.toString(), status, includeSubfolders);
    }

    public void setStatus(long id, MonitorStatus status) {
        folderDao.updateStatus(id, status);
    }

    public void setIncludeSubfolders(long id, boolean includeSubfolders) {
        folderDao.updateIncludeSubfolders(id, includeSubfolders);
    }

    public void remove(long id) {
        folderDao.deleteById(id);
    }
}
