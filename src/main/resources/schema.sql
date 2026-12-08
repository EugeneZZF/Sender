CREATE TABLE IF NOT EXISTS report_runs (
    id TEXT PRIMARY KEY,
    report_name TEXT NOT NULL,
    original_filename TEXT NOT NULL,
    artifact_path TEXT NOT NULL,
    data_rows INTEGER NOT NULL,
    column_count INTEGER NOT NULL,
    status TEXT NOT NULL,
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS deliveries (
    id TEXT PRIMARY KEY,
    run_id TEXT NOT NULL,
    recipient_user TEXT NOT NULL,
    channel TEXT NOT NULL,
    destination TEXT NOT NULL,
    status TEXT NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TEXT,
    last_error TEXT,
    external_reference TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (run_id) REFERENCES report_runs(id)
);

CREATE INDEX IF NOT EXISTS idx_deliveries_status_next_attempt
    ON deliveries (status, next_attempt_at);