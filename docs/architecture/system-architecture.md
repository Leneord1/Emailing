# System architecture

Sentinel is a proposed JavaFX modular monolith for local, read-only Gmail synchronization and AI-assisted email categorization. Dependencies point inward; infrastructure implements application ports.

```mermaid
flowchart TB
    subgraph UI["Presentation"]
        FX["JavaFX / AtlantaFX / MVVM"]
    end
    subgraph APP["Application"]
        UC["Use cases and orchestration"]
        PORTS["Repository, email and AI ports"]
    end
    subgraph DOM["Domain"]
        EM["Email management"]
        CL["Classification engine"]
        CM["Compartment manager"]
        FB["Feedback and rules"]
    end
    subgraph INF["Infrastructure"]
        GA["Gmail adapter"]
        AI["AI provider adapter"]
        DB["SQLite / JDBC repository"]
        W["Background executor"]
    end
    FX --> UC
    UC --> DOM
    UC --> PORTS
    GA -. implements .-> PORTS
    AI -. implements .-> PORTS
    DB -. implements .-> PORTS
    W --> UC
    GA --> G["Gmail API"]
    AI --> M["AI provider"]
    DB --> S[("Local SQLite database")]
```

## Proposed stack

| Layer | Technology |
|---|---|
| UI | JavaFX, AtlantaFX, CSS, MVVM |
| Application and domain | Java 25, framework-independent domain |
| Persistence | SQLite, JDBC, Flyway migrations |
| Concurrency | Java virtual threads with bounded I/O concurrency |
| Provider integration | Gmail API with read-only OAuth; replaceable AI adapter |

Email content stays local except for explicitly permitted, minimized AI requests. No Gmail write operations are included in the MVP.

**Status:** Design proposal; implementation and dependency compatibility are not yet verified.

[Documentation index](../../README.md)
