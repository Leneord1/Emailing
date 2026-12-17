# Email compartmentalization workflow

End-to-end processing uses local compartments; the original email remains unchanged.

```mermaid
flowchart TD
    A["Retrieve emails"] --> B["Normalize email data"]
    B --> C{"Already processed for current configuration?"}
    C -->|Yes| D["Skip duplicate"]
    C -->|No| E["Durably enqueue"]
    E --> F["Tiered classification pipeline"]
    F --> G{"Valid and confident?"}
    G -->|No| H["Human review queue"]
    G -->|Yes| I["Assign compartment"]
    H -->|Approve or correct| I
    I --> J["Persist classification"]
    J --> K["Update user interface"]
    K --> L["Collect optional feedback"]
    L --> M["Update classification context"]
    M -.-> F
```

## Rules

- Duplicate ingestion must not generate duplicate active classifications.
- User corrections supersede automated results.
- Low-confidence or invalid results require review; transient service failures are retried separately.
- Configuration changes invalidate affected cached classifications; reclassification is explicit or scheduled, never an endless feedback loop.

See [classification pipeline](classification-pipeline.md) and [background processing](background-processing.md).

[Documentation index](../../README.md)
