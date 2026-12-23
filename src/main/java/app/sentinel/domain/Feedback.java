package app.sentinel.domain;

import java.time.Instant;

public record Feedback(
        String id,
        String classificationId,
        FeedbackAction action,
        String correction,
        boolean createRule,
        Instant createdAt
) {
}
