package app.sentinel.application;

import app.sentinel.domain.ClassificationMethod;

public final class ConfidencePolicy {
    private final double autoAssignThreshold;

    public ConfidencePolicy(double autoAssignThreshold) {
        this.autoAssignThreshold = autoAssignThreshold;
    }

    public boolean confident(ClassificationMethod method, double confidence) {
        double threshold = switch (method) {
            case HUMAN -> 0.0;
            case RULE, SENDER_MAPPING, CACHE -> 0.80;
            case HEURISTIC, LLM -> autoAssignThreshold;
        };
        return confidence >= threshold;
    }

    public double autoAssignThreshold() {
        return autoAssignThreshold;
    }
}
