# Sentinel — AI Email Compartmentalization

Local Java desktop application that synchronizes email from Gmail, categorizes messages into user-defined compartments, and escalates uncertain classifications for human review.

**Status:** MVP implementation. Architecture documents remain in `docs/`.

## Architecture

JavaFX MVVM, Java modular monolith, SQLite persistence, read-only Gmail integration, replaceable AI provider, and persistent background jobs.

## Requirements

- JDK 25
- Maven 3.9+

## Run

```bash
mvn javafx:run
```

On first launch the app uses a built-in demo mailbox so classification can be exercised without Gmail credentials.

## Gmail setup

1. Create a Google Cloud project and enable the Gmail API.
2. Create an OAuth desktop client and download `client_secret.json`.
3. Copy the file to `%LOCALAPPDATA%\Sentinel\credentials\client_secret.json`.
4. In the app, choose **Connect Gmail** and approve the read-only scope `gmail.readonly`.

OAuth tokens are stored encrypted under the local Sentinel application directory. Tokens, API keys, and mailbox contents must not be committed.

## Optional external AI

Local heuristic classification is enabled by default. To use an OpenAI-compatible provider:

1. Open **Settings**.
2. Enable **Allow external AI classification**.
3. Enter the API base URL, model, and key.
4. Leave redaction enabled unless you explicitly need raw content sent.

Email text is treated as untrusted. Model output is schema-validated; unknown compartments, malformed JSON, and action fields are rejected and sent to human review.

## Tests

```bash
mvn test
npm test
```

## Lint

```bash
mvn checkstyle:check
npm run lint
```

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

## Locked MVP defaults

- Auto-assign confidence threshold: `0.75` for heuristic/LLM, `0.80` for cache/sender/rules.
- Conflicting rules at the same top priority require review; a strictly higher priority wins.
- Job workers: `4`; lease: `120s`; retries: `5` with capped exponential backoff and jitter.
- External AI is off until the user grants consent and stores a key.

No confidential email data, credentials, or provider keys should be committed to this repository.
