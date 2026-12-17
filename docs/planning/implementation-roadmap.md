# Four-week implementation roadmap

The MVP combines the twelve milestone identifiers into four weekly groups. This is a proposed schedule, not a completion claim.

```mermaid
flowchart LR
    A["Week 1: M0-M2\nFoundation"] --> B["Week 2: M3-M4\nIngestion and compartments"]
    B --> C["Week 3: M5-M8\nIntelligence"]
    C --> D["Week 4: M9-M11\nFinalization"]
```

| Week | Milestones | Deliverables | Exit condition |
|---|---|---|---|
| 1 | M0–M2 | Project structure, JavaFX, domain models, SQLite migrations and ports | Application launches; schema and core domain tests run |
| 2 | M3–M4 | Gmail OAuth, synchronization, normalization, deduplication and compartment management | Read-only sync works; duplicate and restart scenarios tested |
| 3 | M5–M8 | Tiered classification, persistent jobs, AI adapter and human review | End-to-end classified and review-required paths work |
| 4 | M9–M11 | Search, feedback, security, validation, benchmarking and packaging | Acceptance criteria met and release artifact created |

## Scope management

MVP excludes Gmail writes, full model retraining, distributed brokers, and mandatory vector search. Embeddings are a stretch goal. Quantified accuracy, latency, memory and throughput targets remain open and must be established early.

[Documentation index](../../README.md)
