# Sentinel — AI Email Compartmentalization

Documentation-first design for a local Java desktop application that synchronizes email from Gmail, categorizes messages into user-defined compartments, and escalates uncertain classifications for human review.

**Status:** Proposed four-week MVP. No application code has been implemented.

## Architecture

JavaFX MVVM, Java modular monolith, SQLite persistence, read-only Gmail integration, replaceable AI provider, and persistent background jobs. Mermaid diagrams document the intended architecture and workflows.

## Documentation

- [System architecture](docs/architecture/system-architecture.md)
- [Component architecture](docs/architecture/component-architecture.md)
- [Database ERD](docs/architecture/database-erd.md)
- [End-to-end workflow](docs/workflows/email-compartmentalization.md)
- [Tiered classification pipeline](docs/workflows/classification-pipeline.md)
- [Synchronization sequence](docs/workflows/synchronization-sequence.md)
- [Email state machine](docs/workflows/email-state-machine.md)
- [Human-in-the-loop feedback](docs/workflows/human-in-the-loop.md)
- [Background processing](docs/workflows/background-processing.md)
- [Security validation](docs/workflows/security-validation.md)
- [Four-week implementation roadmap](docs/planning/implementation-roadmap.md)
- [Acceptance workflow](docs/planning/acceptance-workflow.md)

## Scope

- Local compartment management, Gmail read-only ingestion, deduplication and checkpointing.
- Cache, sender mapping, rules and AI classification; embeddings optional.
- Human review, correction history, bounded background processing and auditability.
- No email mutation, distributed infrastructure, or model retraining in the MVP.

## Open design decisions

- Classification thresholds, conflict resolution and evaluation targets.
- Concurrency, retry and lease limits.
- Provider selection; external AI consent and redaction policies.
- Database migration details, secure credential storage and retention.

No confidential email data, credentials, or provider keys should be committed to this repository.
