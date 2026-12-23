package app.sentinel.domain;

import java.time.Instant;

public record SenderMapping(
        String sender,
        String compartmentId,
        String source,
        Instant updatedAt
) {
}
