# Component architecture

The application coordinates isolated domain components through explicit interfaces. The composition root connects adapters to ports.

```mermaid
flowchart LR
    UI["JavaFX View"] --> VM["ViewModel"]
    VM --> S["Sync use case"]
    VM --> C["Classification use case"]
    VM --> R["Review use case"]
    VM --> CM["Compartment use case"]
    S --> EP["Email provider port"]
    EP -. implemented by .-> G["Gmail adapter"]
    S --> J["Job repository port"]
    W["Job dispatcher"] --> J
    W --> C
    C --> P["Tiered classification pipeline"]
    P --> RP["Rule and classification ports"]
    P --> AP["AI provider port"]
    AP -. implemented by .-> AI["AI adapter"]
    R --> RP
    CM --> RP
    J -. implemented by .-> DB["SQLite adapter"]
    RP -. implemented by .-> DB
    S --> DBP["Email repository port"]
    DBP -. implemented by .-> DB
    C --> E["Application events"]
    R --> E
    E --> VM
```

## Responsibilities

- Sync use case: normalize, deduplicate, and durably enqueue messages.
- Classification use case: evaluate tiers and validate results.
- Review use case: persist approvals and corrections, invalidate relevant cache entries.
- Compartment use case: maintain categories and rules.
- Dispatcher: claim jobs, bound concurrency, retry transient failures.
- ViewModel: expose UI state; update JavaFX controls on the JavaFX application thread.

Do not let the domain import JavaFX, Gmail or JDBC classes.

[Documentation index](../../README.md)
