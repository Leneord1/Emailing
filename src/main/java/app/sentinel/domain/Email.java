package app.sentinel.domain;

import java.time.Instant;

public record Email(
        String id,
        String accountId,
        String providerId,
        String threadId,
        String sender,
        String recipients,
        String subject,
        String body,
        Instant receivedAt,
        String contentHash,
        EmailStatus status,
        int classificationGeneration
) {
    public Email withStatus(EmailStatus next) {
        return new Email(id, accountId, providerId, threadId, sender, recipients, subject, body,
                receivedAt, contentHash, next, classificationGeneration);
    }

    public Email withGeneration(int generation) {
        return new Email(id, accountId, providerId, threadId, sender, recipients, subject, body,
                receivedAt, contentHash, status, generation);
    }
}
