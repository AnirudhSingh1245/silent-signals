package com.silentsignals.dao;

import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.ActivityFilter;
import com.silentsignals.model.ActivityRecord;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.service.ActivityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimelineFilterTest {

    @TempDir
    Path tempDir;

    private ActivityLogDao activityLogDao;
    private ActivityService activityService;
    private MonitoredApp intellij;
    private MonitoredApp chrome;
    private MonitoredFolder folder;

    @BeforeEach
    void setUp() throws SQLException {
        DatabaseManager dm = new DatabaseManager(tempDir.resolve("timeline-test.db"));
        new SchemaInitializer(dm).initialize();
        ApplicationDao appDao = new ApplicationDao(dm);
        MonitoredFolderDao folderDao = new MonitoredFolderDao(dm);
        activityLogDao = new ActivityLogDao(dm);
        activityService = new ActivityService(activityLogDao);

        intellij = appDao.insert("IntelliJ IDEA", "idea64.exe", "C:/idea64.exe", MonitorStatus.MONITORED);
        chrome = appDao.insert("Google Chrome", "chrome.exe", "C:/chrome.exe", MonitorStatus.MONITORED);
        folder = folderDao.insert("C:/workspace", MonitorStatus.MONITORED, true);
    }

    @Test
    void filtersByDateTypeAppAndSearchAndDeletesEntries() {
        LocalDate today = LocalDate.now();
        LocalDate threeDaysAgo = today.minusDays(3);
        long todayMs = today.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long oldMs = threeDaysAgo.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

        activityLogDao.logAppLaunch(intellij.id(), oldMs);
        activityLogDao.logAppLaunch(chrome.id(), todayMs);
        activityLogDao.logFileEvent(ActivityType.FILE_MODIFIED, todayMs + 1000, folder.id(), "Main.java", "C:/workspace/Main.java");
        activityLogDao.logFileEvent(ActivityType.FILE_CREATED, todayMs + 2000, folder.id(), "Notes.md", "C:/workspace/Notes.md");

        assertEquals(4, activityService.countMatching(ActivityFilter.empty()));

        // Date range filter (today only)
        ActivityFilter todayOnly = new ActivityFilter(today, today, null, null, null);
        assertEquals(3, activityService.countMatching(todayOnly));

        // Type filter
        ActivityFilter fileModifiedOnly = new ActivityFilter(null, null, ActivityType.FILE_MODIFIED, null, null);
        List<ActivityRecord> modified = activityService.search(fileModifiedOnly, 100);
        assertEquals(1, modified.size());
        assertEquals("Main.java", modified.get(0).subject());

        // Application filter
        ActivityFilter intellijOnly = new ActivityFilter(null, null, null, intellij.id(), null);
        assertEquals(1, activityService.countMatching(intellijOnly));

        // Search text filter
        ActivityFilter searchNotes = new ActivityFilter(null, null, null, null, "notes");
        List<ActivityRecord> notes = activityService.search(searchNotes, 100);
        assertEquals(1, notes.size());
        assertEquals("Notes.md", notes.get(0).subject());

        // Delete single row
        activityService.deleteById(notes.get(0).id());
        assertEquals(3, activityService.countAll());

        // Delete all
        assertEquals(3, activityService.clearAll());
        assertEquals(0, activityService.countAll());
    }
}
