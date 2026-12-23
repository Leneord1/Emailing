package app.sentinel.domain;

import java.time.Instant;

public record Classification(
        String id,
        String emailId,
        String compartmentId,
        double confidence,
        ClassificationMethod method,
        String explanation,
        int generation,
        boolean active,
        Instant createdAt
) {
}
