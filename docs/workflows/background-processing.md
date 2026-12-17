# Background processing workflow

A persistent SQLite job queue and bounded virtual-thread workers handle asynchronous I/O without introducing a separate messaging broker.

```mermaid
flowchart TD
    A["Email ingestion"] --> B[("Persistent job queue")]
    B --> C["Job dispatcher"]
    C --> D{"Worker capacity available?"}
    D -->|No| E["Wait for capacity"]
    E --> D
    D -->|Yes| F["Atomically claim job"]
    F --> G["Virtual thread worker"]
    G --> H{"Processing result"}
    H -->|Success or review required| I["Persist result and complete job"]
    H -->|Transient failure| J["Schedule bounded exponential backoff"]
    H -->|Permanent or exhausted| K["Failed job status"]
    J --> B
    I --> L["Publish application event"]
    K --> L
    L --> M["JavaFX application thread"]
    M --> N["Refresh UI"]
```

## Reliability requirements

- Bound concurrent provider requests and CPU-intensive work separately.
- Use atomic claims and recover abandoned jobs; operations must tolerate at-least-once execution.
- Retry with capped exponential backoff and jitter; permanent failures do not loop indefinitely.
- Respect provider rate limits; do not hold SQLite transactions open during network calls.
- Publish UI updates only after durable state changes.

Concurrency limits, lease duration and retry limits are proposed configuration decisions.

[Documentation index](../../README.md)
