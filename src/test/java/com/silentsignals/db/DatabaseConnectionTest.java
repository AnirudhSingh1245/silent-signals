package com.silentsignals.db;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConnectionTest {

    @TempDir
    Path tempDir;

    private DatabaseManager databaseManager;
    private SchemaInitializer initializer;

    @BeforeEach
    void setUp() throws SQLException {
        databaseManager = new DatabaseManager(tempDir.resolve("test.db"));
        initializer = new SchemaInitializer(databaseManager);
        initializer.initialize();
    }

    @Test
    void connectionWorks() {
        assertTrue(databaseManager.testConnection());
    }

    @Test
    void databaseFileIsCreated() {
        assertTrue(Files.exists(tempDir.resolve("test.db")));
    }

    @Test
    void allEightTablesAreCreated() throws SQLException {
        Set<String> expected = Set.of(
                "applications", "monitored_folders", "activity_logs", "detected_patterns",
                "pattern_events", "workflows", "workflow_actions", "user_settings");

        Set<String> actual = new HashSet<>(initializer.getExistingTables());

        assertEquals(expected, actual);
    }

    @Test
    void foreignKeysAreEnabled() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(resultSet.next());
            assertEquals(1, resultSet.getInt(1));
        }
    }

    @Test
    void defaultSettingsAreInserted() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {

            try (ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM user_settings")) {
                assertTrue(count.next());
                assertEquals(8, count.getInt(1));
            }

            try (ResultSet consent = statement.executeQuery(
                    "SELECT setting_value FROM user_settings WHERE setting_key = 'consent_given'")) {
                assertTrue(consent.next());
                assertEquals("false", consent.getString(1));
            }
        }
    }

    @Test
    void initializingTwiceIsSafe() {
        assertDoesNotThrow(() -> initializer.initialize());
    }

    @Test
    void invalidActivityRowIsRejected() throws SQLException {
        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement()) {
            // An APP_LAUNCH with no application_id breaks the CHECK constraint.
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO activity_logs (activity_type, occurred_at) VALUES ('APP_LAUNCH', 1000)"));
        }
    }
}
