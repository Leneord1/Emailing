# Tiered classification pipeline

Evaluate inexpensive deterministic methods before paid or resource-intensive inference. Cache and sender mappings must respect current user rules and configuration versions.

```mermaid
flowchart TD
    A["Queued email"] --> B["L0: Versioned classification cache"]
    B --> C{"Valid cache hit?"}
    C -->|Yes| Z["Validate candidate"]
    C -->|No| D["L1: Sender mapping"]
    D --> E{"Unambiguous current mapping?"}
    E -->|Yes| Z
    E -->|No| F["L2: Deterministic rule engine"]
    F --> G{"Unambiguous rule match?"}
    G -->|Yes| Z
    G -->|No| H["L3: Embedding similarity (optional)"]
    H --> I{"Confident match?"}
    I -->|Yes| Z
    I -->|No or disabled| J["L4: LLM classification"]
    J --> Z
    Z --> K{"Authorized, valid and confident?"}
    K -->|Yes| L["Assign compartment"]
    K -->|No| M["Human review"]
```

| Tier | Method | Relative cost | MVP |
|---|---|---|---|
| L0 | Versioned cache | Minimal | Yes |
| L1 | Sender mapping | Minimal | Yes |
| L2 | Rules | Low | Yes |
| L3 | Embeddings | Moderate | Optional |
| L4 | LLM inference | High | Yes |

Explicit user rules and corrections take precedence over conflicting cache or sender candidates. Confidence calibration is method-specific; model-reported confidence is not assumed reliable. Thresholds, rule conflict policy, allowed AI data and rate limits must be defined and tested before release.

[Documentation index](../../README.md)
