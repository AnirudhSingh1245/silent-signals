package com.silentsignals.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Knows where Silent Signals keeps its files on the user's computer.
 * Windows: C:\Users\<name>\AppData\Local\SilentSignals
 * Other systems: <home>/.silentsignals
 */
public final class AppPaths {

    private static final String DATABASE_FILE_NAME = "silentsignals.db";

    // Utility class: nobody should create an instance of it.
    private AppPaths() {
    }

    /** Returns the application data folder, creating it if it does not exist. */
    public static Path getAppDataDirectory() throws IOException {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path directory;
        if (localAppData != null && !localAppData.isBlank()) {
            directory = Paths.get(localAppData, "SilentSignals");
        } else {
            directory = Paths.get(System.getProperty("user.home"), ".silentsignals");
        }
        Files.createDirectories(directory);
        return directory;
    }

    /** Returns the full path of the SQLite database file. */
    public static Path getDatabasePath() throws IOException {
        return getAppDataDirectory().resolve(DATABASE_FILE_NAME);
    }
}
