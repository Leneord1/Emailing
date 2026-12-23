package app.sentinel.application;

import app.sentinel.domain.RawEmail;

import java.time.Instant;

public final class EmailNormalizer {
    private EmailNormalizer() {
    }

    public static RawEmail normalize(RawEmail raw) {
        String sender = trimToEmpty(raw.sender());
        String recipients = trimToEmpty(raw.recipients());
        String subject = trimToEmpty(raw.subject());
        if (subject.isBlank()) {
            subject = "(no subject)";
        }
        String body = HtmlSanitizer.toPlainText(raw.body());
        Instant received = raw.receivedAt() == null ? Instant.EPOCH : raw.receivedAt();
        return new RawEmail(raw.providerId(), raw.threadId(), sender, recipients, subject, body, received, raw.historyId());
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
