package app.sentinel.application;

import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Compartment;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiResultValidatorTest {
    private final AiResultValidator validator = new AiResultValidator();
    private final List<Compartment> compartments = List.of(
            new Compartment("c1", "Finance", "money", Instant.parse("2026-01-01T00:00:00Z")));

    @Test
    void acceptsValidAuthorizedResult() {
        Optional<ClassificationCandidate> result = validator.validate(
                "{\"compartment\":\"Finance\",\"confidence\":0.91,\"explanation\":\"invoice\"}",
                compartments,
                ClassificationMethod.LLM);
        assertTrue(result.isPresent());
        assertEquals("c1", result.get().compartmentId());
    }

    @Test
    void rejectsUnknownCompartment() {
        assertTrue(validator.validate(
                "{\"compartment\":\"Secret\",\"confidence\":0.99,\"explanation\":\"nope\"}",
                compartments,
                ClassificationMethod.LLM).isEmpty());
    }

    @Test
    void rejectsMalformedJsonAndActions() {
        assertTrue(validator.validate("not-json", compartments, ClassificationMethod.LLM).isEmpty());
        assertTrue(validator.validate(
                "{\"compartment\":\"Finance\",\"confidence\":0.9,\"action\":\"delete\"}",
                compartments,
                ClassificationMethod.LLM).isEmpty());
    }

    @Test
    void rejectsOutOfRangeConfidence() {
        assertTrue(validator.validate(
                "{\"compartment\":\"Finance\",\"confidence\":1.4,\"explanation\":\"x\"}",
                compartments,
                ClassificationMethod.LLM).isEmpty());
    }
}
