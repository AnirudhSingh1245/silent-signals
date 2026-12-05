package com.silentsignals.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Creates all tables by running /db/schema.sql. Safe to run on every start-up. */
public class SchemaInitializer {

    private static final String SCHEMA_RESOURCE = "/db/schema.sql";

    private final DatabaseManager databaseManager;

    public SchemaInitializer(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    /** Runs the schema script. Because every statement uses IF NOT EXISTS, running it twice is harmless. */
    public void initialize() throws SQLException {
        List<String> statements = loadStatements();

        try (Connection connection = databaseManager.getConnection()) {
            connection.setAutoCommit(false); // start a transaction
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
                connection.commit();         // everything worked: save it
            } catch (SQLException e) {
                connection.rollback();       // something failed: undo everything
                throw e;
            }
        }
    }

    /** Returns the names of all user tables, sorted alphabetically. */
    public List<String> getExistingTables() throws SQLException {
        List<String> tables = new ArrayList<>();
        String sql = "SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name";

        try (Connection connection = databaseManager.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                String name = resultSet.getString("name");
                if (!name.startsWith("sqlite_")) { // skip SQLite's own internal tables
                    tables.add(name);
                }
            }
        }
        return tables;
    }

    /** Reads schema.sql, removes comments, and splits it into individual SQL statements. */
    private List<String> loadStatements() {
        String script;
        try (InputStream in = SchemaInitializer.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource: " + SCHEMA_RESOURCE);
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + SCHEMA_RESOURCE, e);
        }

        // 1. Remove "-- comment" text from every line.
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\\R")) {
            int commentStart = line.indexOf("--");
            if (commentStart >= 0) {
                line = line.substring(0, commentStart);
            }
            withoutComments.append(line).append('\n');
        }

        // 2. Split at semicolons and drop empty pieces.
        List<String> statements = new ArrayList<>();
        for (String piece : withoutComments.toString().split(";")) {
            String trimmed = piece.trim();
            if (!trimmed.isEmpty()) {
                statements.add(trimmed);
            }
        }
        return statements;
    }
}
