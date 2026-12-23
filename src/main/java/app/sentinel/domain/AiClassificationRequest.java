package app.sentinel.domain;

import java.util.List;

public record AiClassificationRequest(
        String sender,
        String subject,
        String body,
        List<String> compartmentNames
) {
}
