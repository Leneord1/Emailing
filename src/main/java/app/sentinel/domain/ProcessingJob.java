package app.sentinel.domain;

import java.time.Instant;

public record ProcessingJob(
        String id,
        String emailId,
        int generation,
        JobStatus status,
        int retryCount,
        Instant nextAttempt,
        Instant leaseUntil,
        String lastError,
        Instant createdAt
) {
}
