# Email synchronization sequence

Gmail is a read-only source. Synchronization uses an account-scoped checkpoint and durable ingestion.

```mermaid
sequenceDiagram
    actor User
    participant UI as JavaFX
    participant Sync as Sync Manager
    participant Gmail as Gmail API
    participant DB as SQLite
    participant Queue as Job Dispatcher
    User->>UI: Synchronize
    UI->>Sync: Start synchronization
    Sync->>Gmail: Use or refresh OAuth access
    Sync->>Gmail: Retrieve email changes
    Gmail-->>Sync: Page of emails and checkpoint
    loop Each email
        Sync->>Sync: Normalize email
        Sync->>DB: Check account and provider ID
        alt New or changed email
            Sync->>DB: Transactionally persist email and job
            DB-->>Sync: Commit success
            Sync->>Queue: Notify dispatcher
        else Duplicate
            Sync->>Sync: Skip
        end
    end
    Sync->>DB: Save checkpoint after durable writes
    Sync-->>UI: Synchronization complete
```

## Failure handling

- A failed page must not advance past unpersisted messages.
- Expired or invalid history checkpoints trigger a controlled resynchronization.
- Rate limits and transient errors use bounded backoff; authentication failures require reconnection.
- An empty mailbox is a valid success case.

Queue notifications are advisory; persisted jobs survive application restart.

[Documentation index](../../README.md)
