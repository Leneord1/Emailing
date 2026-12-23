package app.sentinel.domain;

import java.time.Instant;

public record Compartment(
        String id,
        String name,
        String description,
        Instant createdAt
) {
}
