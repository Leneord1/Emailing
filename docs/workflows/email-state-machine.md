# Email lifecycle state machine

States represent processing status rather than Gmail message status. Historical classifications remain available when reclassifying.

```mermaid
stateDiagram-v2
    [*] --> RECEIVED
    RECEIVED --> NORMALIZED
    NORMALIZED --> QUEUED
    QUEUED --> CLASSIFYING
    CLASSIFYING --> CLASSIFIED: Valid confident result
    CLASSIFYING --> REVIEW_REQUIRED: Uncertain or invalid result
    CLASSIFYING --> RETRY_PENDING: Transient failure
    CLASSIFYING --> FAILED: Permanent failure
    RETRY_PENDING --> QUEUED: Retry available
    RETRY_PENDING --> FAILED: Retry limit exceeded
    REVIEW_REQUIRED --> CLASSIFIED: Approval or correction
    CLASSIFIED --> RECLASSIFYING: Reclassification requested
    RECLASSIFYING --> QUEUED: Resubmit
    FAILED --> QUEUED: Manual retry
```

## Invariants

- State transition and classification persistence must be atomic where they share a database transaction.
- Manual overrides are committed directly; unnecessary AI reprocessing is avoided.
- A job abandoned during CLASSIFYING is recovered through a proposed lease or equivalent recovery mechanism.
- Invalid state transitions are rejected and audited.

[Documentation index](../../README.md)
