package app.sentinel.domain;

import java.time.Instant;

public record RawEmail(
        String providerId,
        String threadId,
        String sender,
        String recipients,
        String subject,
        String body,
        Instant receivedAt,
        String historyId
) {
}
