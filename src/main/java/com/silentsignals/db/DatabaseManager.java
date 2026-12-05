package com.silentsignals.db;

import com.silentsignals.util.AppPaths;
import org.sqlite.SQLiteConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Opens connections to the local SQLite database. */
public class DatabaseManager {

    private final Path databasePath;

    /** Use this constructor when you want a specific file (the tests do). */
    public DatabaseManager(Path databasePath) {
        this.databasePath = databasePath;
    }

    /** Creates a manager that uses the normal location in the user's app data folder. */
    public static DatabaseManager createDefault() throws IOException {
        return new DatabaseManager(AppPaths.getDatabasePath());
    }

    public Path getDatabasePath() {
        return databasePath;
    }

    /** Opens a new connection. The caller must close it (use try-with-resources). */
    public Connection getConnection() throws SQLException {
        try {
            Path parent = databasePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new SQLException("Could not create the database folder", e);
        }

        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);                      // PRAGMA foreign_keys = ON
        config.setJournalMode(SQLiteConfig.JournalMode.WAL);  // readers do not block the writer
        config.setBusyTimeout(5000);                          // wait up to 5 seconds if locked

        String url = "jdbc:sqlite:" + databasePath.toAbsolutePath();
        return DriverManager.getConnection(url, config.toProperties());
    }

    /** Returns true if we can open the database and run a trivial query. */
    public boolean testConnection() {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT 1")) {
            return resultSet.next() && resultSet.getInt(1) == 1;
        } catch (SQLException e) {
            return false;
        }
    }
}
