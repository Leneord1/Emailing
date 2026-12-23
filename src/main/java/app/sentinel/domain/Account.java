package app.sentinel.domain;

import java.time.Instant;

public record Account(
        String id,
        String provider,
        String emailAddress,
        Instant createdAt
) {
}
