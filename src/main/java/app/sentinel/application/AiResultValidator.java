package app.sentinel.application;

import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Compartment;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

public final class AiResultValidator {
    private final ObjectMapper mapper = new ObjectMapper();

    public Optional<ClassificationCandidate> validate(String rawJson, List<Compartment> compartments, ClassificationMethod method) {
        if (rawJson == null || rawJson.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode root = mapper.readTree(extractJson(rawJson));
            if (!root.isObject()) {
                return Optional.empty();
            }
            if (root.has("action") || root.has("command") || root.has("tool")) {
                return Optional.empty();
            }
            String name = text(root, "compartment");
            if (name.isBlank()) {
                return Optional.empty();
            }
            Optional<Compartment> match = compartments.stream()
                    .filter(c -> c.name().equalsIgnoreCase(name.trim()))
                    .findFirst();
            if (match.isEmpty()) {
                return Optional.empty();
            }
            double confidence = root.path("confidence").asDouble(-1);
            if (confidence < 0 || confidence > 1) {
                return Optional.empty();
            }
            String explanation = text(root, "explanation");
            if (explanation.length() > 500) {
                explanation = explanation.substring(0, 500);
            }
            return Optional.of(new ClassificationCandidate(match.get().id(), confidence, method, explanation));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String extractJson(String raw) {
        String trimmed = raw.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        return node == null || node.isNull() ? "" : node.asText("").trim();
    }
}
