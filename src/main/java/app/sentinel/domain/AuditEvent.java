package app.sentinel.domain;

import java.time.Instant;

public record AuditEvent(
        String id,
        String emailId,
        String eventType,
        String detail,
        Instant timestamp
) {
}
