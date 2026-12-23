CREATE TABLE account (
    id TEXT PRIMARY KEY,
    provider TEXT NOT NULL,
    email_address TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL
);

CREATE TABLE email (
    id TEXT PRIMARY KEY,
    account_id TEXT NOT NULL REFERENCES account(id),
    provider_id TEXT NOT NULL,
    thread_id TEXT,
    sender TEXT NOT NULL,
    recipients TEXT,
    subject TEXT NOT NULL,
    body TEXT NOT NULL,
    received_at TEXT NOT NULL,
    content_hash TEXT NOT NULL,
    status TEXT NOT NULL,
    classification_generation INTEGER NOT NULL DEFAULT 1,
    UNIQUE (account_id, provider_id)
);

CREATE TABLE compartment (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL UNIQUE,
    description TEXT,
    created_at TEXT NOT NULL
);

CREATE TABLE classification (
    id TEXT PRIMARY KEY,
    email_id TEXT NOT NULL REFERENCES email(id),
    compartment_id TEXT NOT NULL REFERENCES compartment(id),
    confidence REAL NOT NULL,
    method TEXT NOT NULL,
    explanation TEXT,
    generation INTEGER NOT NULL,
    active INTEGER NOT NULL,
    created_at TEXT NOT NULL
);

CREATE UNIQUE INDEX idx_classification_one_active
    ON classification(email_id) WHERE active = 1;

CREATE TABLE rule (
    id TEXT PRIMARY KEY,
    compartment_id TEXT NOT NULL REFERENCES compartment(id),
    name TEXT NOT NULL,
    field TEXT NOT NULL,
    operator TEXT NOT NULL,
    value TEXT NOT NULL,
    priority INTEGER NOT NULL,
    enabled INTEGER NOT NULL
);

CREATE TABLE processing_job (
    id TEXT PRIMARY KEY,
    email_id TEXT NOT NULL REFERENCES email(id),
    generation INTEGER NOT NULL,
    status TEXT NOT NULL,
    retry_count INTEGER NOT NULL,
    next_attempt TEXT,
    lease_until TEXT,
    last_error TEXT,
    created_at TEXT NOT NULL,
    UNIQUE (email_id, generation)
);

CREATE TABLE feedback (
    id TEXT PRIMARY KEY,
    classification_id TEXT NOT NULL REFERENCES classification(id),
    action TEXT NOT NULL,
    correction TEXT,
    create_rule INTEGER NOT NULL,
    created_at TEXT NOT NULL
);

CREATE TABLE audit_event (
    id TEXT PRIMARY KEY,
    email_id TEXT REFERENCES email(id),
    event_type TEXT NOT NULL,
    detail TEXT,
    timestamp TEXT NOT NULL
);

CREATE TABLE sync_checkpoint (
    account_id TEXT PRIMARY KEY REFERENCES account(id),
    history_id TEXT,
    page_token TEXT,
    last_sync TEXT
);

CREATE TABLE classification_cache (
    cache_key TEXT PRIMARY KEY,
    compartment_id TEXT NOT NULL,
    confidence REAL NOT NULL,
    method TEXT NOT NULL,
    explanation TEXT,
    created_at TEXT NOT NULL
);

CREATE TABLE sender_mapping (
    sender TEXT PRIMARY KEY,
    compartment_id TEXT NOT NULL REFERENCES compartment(id),
    source TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE app_setting (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE config_version (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    version INTEGER NOT NULL
);

INSERT INTO config_version (id, version) VALUES (1, 1);

CREATE INDEX idx_email_status ON email(status);
CREATE INDEX idx_job_status ON processing_job(status, next_attempt);
CREATE INDEX idx_email_received ON email(received_at);
