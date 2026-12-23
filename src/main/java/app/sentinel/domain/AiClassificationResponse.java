package app.sentinel.domain;

public record AiClassificationResponse(
        String compartmentName,
        double confidence,
        String explanation,
        String rawJson
) {
}
