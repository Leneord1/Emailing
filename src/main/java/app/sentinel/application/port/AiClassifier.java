package app.sentinel.application.port;

import app.sentinel.domain.AiClassificationRequest;
import app.sentinel.domain.AiClassificationResponse;
import app.sentinel.domain.ClassificationMethod;

public interface AiClassifier {
    String modelId();

    ClassificationMethod method();

    boolean available();

    AiClassificationResponse classify(AiClassificationRequest request);
}
