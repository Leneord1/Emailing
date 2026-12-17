# Database entity relationship diagram

Proposed logical schema. UUIDs are represented as text in SQLite; timestamps and uniqueness constraints must be finalized in migrations.

```mermaid
erDiagram
    ACCOUNT ||--o{ EMAIL : contains
    ACCOUNT ||--o| SYNC_CHECKPOINT : maintains
    EMAIL ||--o{ CLASSIFICATION : receives
    COMPARTMENT ||--o{ CLASSIFICATION : groups
    COMPARTMENT ||--o{ RULE : defines
    EMAIL ||--o{ PROCESSING_JOB : requires
    CLASSIFICATION ||--o{ FEEDBACK : receives
    EMAIL ||--o{ AUDIT_EVENT : generates
    ACCOUNT {
        string id PK
        string provider
        string email_address
    }
    EMAIL {
        string id PK
        string account_id FK
        string provider_id
        string sender
        string subject
        string body
        datetime received_at
        string content_hash
    }
    COMPARTMENT {
        string id PK
        string name
        string description
    }
    CLASSIFICATION {
        string id PK
        string email_id FK
        string compartment_id FK
        float confidence
        string method
        boolean active
    }
    RULE {
        string id PK
        string compartment_id FK
        string condition
        int priority
    }
    PROCESSING_JOB {
        string id PK
        string email_id FK
        string status
        int retry_count
        datetime next_attempt
    }
    FEEDBACK {
        string id PK
        string classification_id FK
        string correction
    }
    AUDIT_EVENT {
        string id PK
        string email_id FK
        string event_type
        datetime timestamp
    }
    SYNC_CHECKPOINT {
        string account_id PK
        string history_id
        datetime last_sync
    }
```

## Integrity requirements

- Unique email identity: account_id and provider_id.
- At most one active classification per email; retain history for audit.
- At most one live processing job per email and classification generation.
- Insert email and job atomically; commit checkpoint only after durable ingestion.
- Enable SQLite foreign keys; use transactions for corrections and job completion.
- Cache entries may use a separate table or repository initially; key by content identity and rule/model/compartment configuration versions.
- OAuth credentials are not stored in these tables; use protected credential storage.

Schema and retention rules remain proposed.

[Documentation index](../../README.md)
