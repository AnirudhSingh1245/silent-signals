package com.silentsignals.service.pattern;

import com.silentsignals.dao.ActivityLogDao;
import com.silentsignals.dao.ApplicationDao;
import com.silentsignals.dao.DetectedPatternDao;
import com.silentsignals.dao.MonitoredFolderDao;
import com.silentsignals.dao.PatternEventDao;
import com.silentsignals.dao.SettingsDao;
import com.silentsignals.db.DatabaseManager;
import com.silentsignals.db.SchemaInitializer;
import com.silentsignals.model.ActivityType;
import com.silentsignals.model.MonitorStatus;
import com.silentsignals.model.MonitoredApp;
import com.silentsignals.model.MonitoredFolder;
import com.silentsignals.model.PatternEvent;
import com.silentsignals.model.PatternSummary;
import com.silentsignals.model.RawActivityEvent;
import com.silentsignals.service.PatternService;
import com.silentsignals.service.SettingsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternDetectorTest {

    @TempDir
    Path tempDir;

    @Test
    void sessionBuilderSplitsOnGapAndCollapsesConsecutiveTokens() {
        long t0 = 1_700_000_000_000L;
        List<RawActivityEvent> raw = List.of(
                new RawActivityEvent(1, ActivityType.APP_LAUNCH, t0, 1L, "IntelliJ IDEA", "idea64.exe", null, null, null, null),
                new RawActivityEvent(2, ActivityType.FILE_MODIFIED, t0 + 5_000, null, null, null, 1L, "C:/src", "A.java", "C:/src/A.java"),
                new RawActivityEvent(3, ActivityType.FILE_MODIFIED, t0 + 10_000, null, null, null, 1L, "C:/src", "B.java", "C:/src/B.java"),
                // 45 minutes later -> new session
                new RawActivityEvent(4, ActivityType.APP_LAUNCH, t0 + 45 * 60_000L, 2L, "Chrome", "chrome.exe", null, null, null, null)
        );

        List<List<TokenizedEvent>> sessions = SessionBuilder.buildSessions(raw, 30);
        assertEquals(2, sessions.size());
        assertEquals(2, sessions.get(0).size()); // A.java + B.java collapsed into one FILE_MODIFIED:folder1:.java
        assertEquals("APP:idea64", sessions.get(0).get(0).eventKey());
        assertEquals("FILE_MODIFIED:folder1:.java", sessions.get(0).get(1).eventKey());
        assertEquals("APP:chrome", sessions.get(1).get(0).eventKey());
    }

    @Test
    void detectorFindsSubsumedWorkflowAndIgnoresFileOnlySequences() {
        long day = 86_400_000L;
        long base = 1_700_000_000_000L;
        List<RawActivityEvent> events = new ArrayList<>();
        long id = 1;

        for (int s = 0; s < 3; s++) {
            long start = base + s * day;
            events.add(new RawActivityEvent(id++, ActivityType.APP_LAUNCH, start, 1L, "IntelliJ IDEA", "idea64.exe", null, null, null, null));
            events.add(new RawActivityEvent(id++, ActivityType.APP_LAUNCH, start + 60_000, 2L, "MySQL Workbench", "mysqlworkbench.exe", null, null, null, null));
            events.add(new RawActivityEvent(id++, ActivityType.FILE_MODIFIED, start + 120_000, null, null, null, 7L, "C:/proj", "Main.java", "C:/proj/Main.java"));
        }

        // Extra file-only pattern in 3 separate sessions (must be ignored because no APP_LAUNCH)
        for (int s = 3; s < 6; s++) {
            long start = base + s * day;
            events.add(new RawActivityEvent(id++, ActivityType.FILE_CREATED, start, null, null, null, 7L, "C:/proj", "Doc.md", "C:/proj/Doc.md"));
            events.add(new RawActivityEvent(id++, ActivityType.FILE_MODIFIED, start + 30_000, null, null, null, 7L, "C:/proj", "Doc.md", "C:/proj/Doc.md"));
        }

        PatternDetector detector = new PatternDetector();
        List<PatternCandidate> detected = detector.detect(events, 30, 3, 6);

        // Only the full 3-step sequence should survive (subsequences of length 2 are subsumed with support 3)
        assertEquals(1, detected.size());
        PatternCandidate pattern = detected.get(0);
        assertEquals(3, pattern.steps().size());
        assertEquals(3, pattern.occurrenceCount());
        assertEquals(1.0, pattern.confidence(), 0.001);
        assertTrue(pattern.recurrenceScore() >= 70);
        assertEquals(Fingerprinter.fingerprint(pattern.eventKeys()), pattern.fingerprint());
    }

    @Test
    void sequenceSimilarityMatchesAtThreshold() {
        List<String> a = List.of("APP:a", "APP:b", "APP:c", "APP:d", "APP:e");
        List<String> similar = List.of("APP:a", "APP:b", "APP:c", "APP:d");
        List<String> different = List.of("APP:x", "APP:y", "APP:z");

        assertTrue(SequenceSimilarity.areSimilar(a, similar)); // 4/5 = 0.8
        assertFalse(SequenceSimilarity.areSimilar(a, different));
    }

    @Test
    void patternServicePersistsStepsAndPreservesDismissedStatus() throws Exception {
        DatabaseManager dm = new DatabaseManager(tempDir.resolve("pattern-service.db"));
        new SchemaInitializer(dm).initialize();

        ApplicationDao appDao = new ApplicationDao(dm);
        MonitoredFolderDao folderDao = new MonitoredFolderDao(dm);
        ActivityLogDao logDao = new ActivityLogDao(dm);
        DetectedPatternDao patternDao = new DetectedPatternDao(dm);
        PatternEventDao eventDao = new PatternEventDao(dm);
        SettingsService settingsService = new SettingsService(new SettingsDao(dm));
        PatternService patternService = new PatternService(patternDao, eventDao, logDao, settingsService);

        MonitoredApp idea = appDao.insert("IntelliJ IDEA", "idea64.exe", "C:/idea64.exe", MonitorStatus.MONITORED);
        MonitoredApp chrome = appDao.insert("Chrome", "chrome.exe", "C:/chrome.exe", MonitorStatus.MONITORED);
        MonitoredFolder proj = folderDao.insert("C:/proj", MonitorStatus.MONITORED, true);

        long now = System.currentTimeMillis();
        long hour = 3_600_000L;
        for (int i = 2; i >= 0; i--) {
            long sessionStart = now - (i * 3L * hour) - 10 * 60_000L;
            logDao.logAppLaunch(idea.id(), sessionStart);
            logDao.logAppLaunch(chrome.id(), sessionStart + 30_000L);
            logDao.logFileEvent(ActivityType.FILE_MODIFIED, sessionStart + 60_000L, proj.id(), "App.java", "C:/proj/App.java");
        }

        int found = patternService.runDetection();
        assertEquals(1, found);

        List<PatternSummary> active = patternService.getActive(10);
        assertEquals(1, active.size());
        PatternSummary p = active.get(0);
        assertEquals("SUGGESTED", p.status());
        assertEquals(3, p.sequenceLength());

        List<PatternEvent> steps = patternService.getSteps(p.id());
        assertEquals(3, steps.size());
        assertEquals("IntelliJ IDEA", steps.get(0).displayLabel());

        // Dismiss pattern and re-run detection -> status must remain DISMISSED without duplicating
        patternService.dismissPattern(p.id());
        assertEquals(0, patternService.countActive());

        patternService.runDetection();
        assertEquals(0, patternService.countActive());
    }
}
