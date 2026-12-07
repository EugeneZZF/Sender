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