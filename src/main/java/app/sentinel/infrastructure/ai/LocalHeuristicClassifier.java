package app.sentinel.infrastructure.ai;

import app.sentinel.application.port.AiClassifier;
import app.sentinel.domain.AiClassificationRequest;
import app.sentinel.domain.AiClassificationResponse;
import app.sentinel.domain.ClassificationMethod;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LocalHeuristicClassifier implements AiClassifier {
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public String modelId() {
        return "local-heuristic-v1";
    }

    @Override
    public ClassificationMethod method() {
        return ClassificationMethod.HEURISTIC;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public AiClassificationResponse classify(AiClassificationRequest request) {
        String haystack = (request.sender() + " " + request.subject() + " " + request.body()).toLowerCase(Locale.ROOT);
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (String name : request.compartmentNames()) {
            scores.put(name, score(name, haystack));
        }
        String best = null;
        int bestScore = 0;
        int second = 0;
        for (Map.Entry<String, Integer> entry : scores.entrySet()) {
            if (entry.getValue() > bestScore) {
                second = bestScore;
                bestScore = entry.getValue();
                best = entry.getKey();
            } else if (entry.getValue() > second) {
                second = entry.getValue();
            }
        }
        double confidence = bestScore == 0 ? 0.35 : Math.min(0.93, 0.55 + (bestScore * 0.08) - (second * 0.03));
        String explanation = bestScore == 0
                ? "No strong local keyword match"
                : "Local keyword match for " + best;
        ObjectNode json = mapper.createObjectNode();
        json.put("compartment", best == null ? request.compartmentNames().getFirst() : best);
        json.put("confidence", confidence);
        json.put("explanation", explanation);
        String raw = json.toString();
        return new AiClassificationResponse(json.path("compartment").asText(), confidence, explanation, raw);
    }

    private int score(String compartment, String haystack) {
        int score = 0;
        String name = compartment.toLowerCase(Locale.ROOT);
        if (haystack.contains(name)) {
            score += 3;
        }
        for (String keyword : keywords(name)) {
            if (haystack.contains(keyword)) {
                score += 2;
            }
        }
        return score;
    }

    private List<String> keywords(String compartment) {
        return switch (compartment) {
            case "finance" -> List.of("invoice", "payment", "receipt", "statement", "payroll", "tax");
            case "work" -> List.of("interview", "meeting", "project", "deadline", "offer", "hr@");
            case "personal" -> List.of("dinner", "family", "weekend", "birthday", "party");
            case "notifications" -> List.of("newsletter", "digest", "unsubscribe", "noreply", "no-reply");
            case "shopping" -> List.of("order", "shipped", "delivery", "package", "tracking");
            default -> List.of();
        };
    }
}
