# Human-in-the-loop feedback

User review provides authoritative correction without retraining the underlying model.

```mermaid
flowchart TD
    A["Review email or existing classification"] --> B{"Correct classification?"}
    B -->|Yes| C["Confirm classification"]
    B -->|No| D["Select correct compartment"]
    D --> E["Persist correction"]
    E --> F["Invalidate affected stale cache"]
    F --> G{"Create persistent rule?"}
    G -->|Yes| H["Validate and save rule"]
    G -->|No| I["Keep individual correction"]
    H --> J["Update classification context"]
    I --> J
    C --> K["Record feedback"]
    J --> K
    K --> L["Audit event"]
    L --> M["Refresh UI and metrics"]
```

## Review requirements

- Offer the email, candidate category, classification method and confidence explanation.
- Creating a new persistent rule requires explicit user approval; preview its scope and potential conflicts.
- A correction affects the current email immediately. Other emails change only through an explicit reclassification policy.
- Do not send raw feedback or email content to an external service unless the user has authorized the relevant data flow.

[Documentation index](../../README.md)
