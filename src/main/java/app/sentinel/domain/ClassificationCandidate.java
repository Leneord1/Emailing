package app.sentinel.domain;

public record ClassificationCandidate(
        String compartmentId,
        double confidence,
        ClassificationMethod method,
        String explanation
) {
}
