package app.sentinel.infrastructure.ai;

import app.sentinel.application.port.AiClassifier;
import app.sentinel.domain.AiClassificationRequest;
import app.sentinel.domain.AiClassificationResponse;
import app.sentinel.domain.ClassificationMethod;

public final class RoutingAiClassifier implements AiClassifier {
    private final OpenAiCompatibleClassifier remote;
    private final LocalHeuristicClassifier local;

    public RoutingAiClassifier(OpenAiCompatibleClassifier remote, LocalHeuristicClassifier local) {
        this.remote = remote;
        this.local = local;
    }

    @Override
    public String modelId() {
        return active().modelId();
    }

    @Override
    public ClassificationMethod method() {
        return active().method();
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public AiClassificationResponse classify(AiClassificationRequest request) {
        return active().classify(request);
    }

    private AiClassifier active() {
        return remote.available() ? remote : local;
    }
}
