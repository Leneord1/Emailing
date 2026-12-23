package app.sentinel.domain;

import java.time.Instant;

public record EmailSummary(
        String emailId,
        String sender,
        String subject,
        Instant receivedAt,
        EmailStatus status,
        String compartmentName,
        Double confidence,
        String method,
        String classificationId
) {
}
