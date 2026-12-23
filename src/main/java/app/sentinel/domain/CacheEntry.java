package app.sentinel.domain;

import java.time.Instant;

public record CacheEntry(
        String cacheKey,
        String compartmentId,
        double confidence,
        ClassificationMethod method,
        String explanation,
        Instant createdAt
) {
}
