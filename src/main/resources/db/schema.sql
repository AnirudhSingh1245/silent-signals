-- Silent Signals database schema (execution order matters because of foreign keys)

-- 1. Applications the user has added to the monitor/exclude list
CREATE TABLE IF NOT EXISTS applications (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    display_name    TEXT    NOT NULL,
    executable_name TEXT    NOT NULL,
    executable_path TEXT    NOT NULL UNIQUE,
    monitor_status  TEXT    NOT NULL DEFAULT 'MONITORED'
                    CHECK (monitor_status IN ('MONITORED', 'EXCLUDED')),
    created_at      INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000)
);

CREATE INDEX IF NOT EXISTS idx_applications_exe_name ON applications(executable_name);

-- 2. Folders the user wants watched (or explicitly excluded)
CREATE TABLE IF NOT EXISTS monitored_folders (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    folder_path        TEXT    NOT NULL UNIQUE,
    monitor_status     TEXT    NOT NULL DEFAULT 'MONITORED'
                       CHECK (monitor_status IN ('MONITORED', 'EXCLUDED')),
    include_subfolders INTEGER NOT NULL DEFAULT 1 CHECK (include_subfolders IN (0, 1)),
    created_at         INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000)
);

-- 3. Raw activity record (app launches and file events)
CREATE TABLE IF NOT EXISTS activity_logs (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    activity_type  TEXT    NOT NULL
                   CHECK (activity_type IN ('APP_LAUNCH','FILE_CREATED','FILE_MODIFIED','FILE_DELETED')),
    occurred_at    INTEGER NOT NULL,
    application_id INTEGER REFERENCES applications(id)      ON DELETE CASCADE,
    folder_id      INTEGER REFERENCES monitored_folders(id) ON DELETE CASCADE,
    file_name      TEXT,
    file_path      TEXT,
    CHECK (
        (activity_type = 'APP_LAUNCH'
            AND application_id IS NOT NULL AND folder_id IS NULL AND file_name IS NULL)
        OR
        (activity_type <> 'APP_LAUNCH'
            AND folder_id IS NOT NULL AND file_name IS NOT NULL AND application_id IS NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_activity_occurred_at ON activity_logs(occurred_at);
CREATE INDEX IF NOT EXISTS idx_activity_app_time    ON activity_logs(application_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_activity_folder      ON activity_logs(folder_id);
CREATE INDEX IF NOT EXISTS idx_activity_type        ON activity_logs(activity_type);

-- 4. Detected patterns (one row per unique fingerprint)
CREATE TABLE IF NOT EXISTS detected_patterns (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    fingerprint        TEXT    NOT NULL UNIQUE,
    name               TEXT    NOT NULL,
    sequence_length    INTEGER NOT NULL CHECK (sequence_length >= 2),
    occurrence_count   INTEGER NOT NULL CHECK (occurrence_count >= 1),
    confidence         REAL    NOT NULL CHECK (confidence BETWEEN 0 AND 1),
    frequency_per_week REAL    NOT NULL CHECK (frequency_per_week >= 0),
    recurrence_score   INTEGER NOT NULL CHECK (recurrence_score BETWEEN 0 AND 100),
    first_seen_at      INTEGER NOT NULL,
    last_seen_at       INTEGER NOT NULL,
    explanation        TEXT    NOT NULL,
    status             TEXT    NOT NULL DEFAULT 'SUGGESTED'
                       CHECK (status IN ('SUGGESTED','ACCEPTED','DISMISSED')),
    created_at         INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000),
    updated_at         INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000)
);

CREATE INDEX IF NOT EXISTS idx_patterns_status    ON detected_patterns(status);
CREATE INDEX IF NOT EXISTS idx_patterns_last_seen ON detected_patterns(last_seen_at);

-- 5. Ordered steps that make up each pattern
CREATE TABLE IF NOT EXISTS pattern_events (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    pattern_id     INTEGER NOT NULL REFERENCES detected_patterns(id) ON DELETE CASCADE,
    position       INTEGER NOT NULL CHECK (position >= 1),
    event_type     TEXT    NOT NULL
                   CHECK (event_type IN ('APP_LAUNCH','FILE_CREATED','FILE_MODIFIED','FILE_DELETED')),
    event_key      TEXT    NOT NULL,
    application_id INTEGER REFERENCES applications(id)      ON DELETE SET NULL,
    folder_id      INTEGER REFERENCES monitored_folders(id) ON DELETE SET NULL,
    file_extension TEXT,
    display_label  TEXT    NOT NULL,
    UNIQUE (pattern_id, position)
);

CREATE INDEX IF NOT EXISTS idx_pattern_events_pattern ON pattern_events(pattern_id);

-- 6. Workflows (may point back to the pattern they came from)
CREATE TABLE IF NOT EXISTS workflows (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    name               TEXT    NOT NULL UNIQUE,
    description        TEXT,
    source_pattern_id  INTEGER REFERENCES detected_patterns(id) ON DELETE SET NULL,
    created_at         INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000),
    updated_at         INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000),
    last_executed_at   INTEGER
);

-- 7. Actions inside a workflow (only two safe types)
CREATE TABLE IF NOT EXISTS workflow_actions (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    workflow_id    INTEGER NOT NULL REFERENCES workflows(id) ON DELETE CASCADE,
    position       INTEGER NOT NULL CHECK (position >= 1),
    action_type    TEXT    NOT NULL CHECK (action_type IN ('OPEN_APPLICATION','OPEN_FILE')),
    application_id INTEGER REFERENCES applications(id) ON DELETE RESTRICT,
    file_path      TEXT,
    UNIQUE (workflow_id, position),
    CHECK (
        (action_type = 'OPEN_APPLICATION' AND application_id IS NOT NULL AND file_path IS NULL)
        OR
        (action_type = 'OPEN_FILE' AND file_path IS NOT NULL AND application_id IS NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_workflow_actions_workflow ON workflow_actions(workflow_id);

-- 8. Key/value settings
CREATE TABLE IF NOT EXISTS user_settings (
    setting_key   TEXT    PRIMARY KEY,
    setting_value TEXT    NOT NULL,
    updated_at    INTEGER NOT NULL DEFAULT (CAST(strftime('%s','now') AS INTEGER) * 1000)
);

INSERT OR IGNORE INTO user_settings (setting_key, setting_value) VALUES
    ('consent_given',            'false'),
    ('monitoring_enabled',       'false'),
    ('app_monitoring_enabled',   'true'),
    ('file_monitoring_enabled',  'true'),
    ('session_gap_minutes',      '30'),
    ('min_pattern_occurrences',  '3'),
    ('max_pattern_length',       '6'),
    ('analysis_window_days',     '30');
