# MVP acceptance workflow

The release gate combines functional verification, classification quality, resource performance and security.

```mermaid
flowchart TD
    A["Feature implementation"] --> B["Unit tests"]
    B --> C["Integration tests"]
    C --> D["End-to-end tests"]
    D --> E["Classification evaluation"]
    E --> F["Resource benchmarks"]
    F --> G["Security validation"]
    G --> H{"Acceptance criteria met?"}
    H -->|No| I["Identify root cause"]
    I --> J["Implement fix"]
    J --> B
    H -->|Yes| K["Package application"]
    K --> L["Release MVP"]
```

## Proposed verification matrix

| Area | Positive | Negative / edge |
|---|---|---|
| Synchronization | New email and checkpoint saved | Duplicate, expired checkpoint, empty mailbox, interrupted write |
| Classification | Valid cache, rule and AI outcomes | Conflicting rules, malformed JSON, unknown category, low confidence |
| Background jobs | Successful claim and completion | Timeout, crash recovery, retry exhaustion, concurrent claim |
| Review | Approved category and correction persisted | Invalid category, stale cache, conflicting rule |
| Security | Authorized read-only sync | Prompt injection, malicious HTML, credential leakage, unexpected provider errors |
| Performance | Measure latency, throughput and memory | Burst traffic, rate limiting, slow inference |

Set measurable targets before final acceptance. No tests or benchmarks have been run because this repository currently contains documentation only.

[Documentation index](../../README.md)
