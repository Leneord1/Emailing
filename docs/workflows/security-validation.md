# Security and data validation workflow

Treat every email and model response as untrusted. The AI adapter receives narrowly scoped classification data and has no command or Gmail-write privileges.

```mermaid
flowchart TD
    A["Untrusted email content"] --> B["Parse and normalize"]
    B --> C["Minimize and redact sensitive data"]
    C --> D{"External AI processing allowed?"}
    D -->|No| K["Local classification or human review"]
    D -->|Yes| E["AI classification request"]
    E --> F["Validate structured result"]
    F --> G{"Valid schema?"}
    G -->|No| K
    G -->|Yes| H{"Compartment authorized?"}
    H -->|No| K
    H -->|Yes| I{"Confidence policy met?"}
    I -->|No| K
    I -->|Yes| J["Persist classification"]
    J --> L["Audit event"]
    K --> L
```

## Controls

- Request least-privilege read-only Gmail OAuth scopes; protect refresh tokens and never log secrets.
- Render email as plain text or safely sanitized HTML, with active content and remote resources disabled by default.
- Separate system instructions from untrusted email text; validation is mandatory even if prompts include safety instructions.
- Reject unknown compartments, malformed outputs, unauthorized data disclosure and model-requested actions.
- Use parameterized SQL and minimize audit payloads. Define consent, data retention, deletion and secure local storage policies.

No credentials, personal email examples or provider keys belong in this public repository.

[Documentation index](../../README.md)
