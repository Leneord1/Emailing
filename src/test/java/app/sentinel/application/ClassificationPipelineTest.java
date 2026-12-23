package app.sentinel.application;

import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.support.TestRuntime;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassificationPipelineTest {
    @Test
    void ruleTierWinsBeforeAi() throws Exception {
        try (TestRuntime runtime = new TestRuntime()) {
            ClassificationPipeline pipeline = new ClassificationPipeline(
                    runtime.root.cache,
                    runtime.root.senderMappings,
                    runtime.root.rules,
                    runtime.root.compartments,
                    runtime.root.settings,
                    runtime.root.aiClassifier,
                    new RuleEngine(),
                    new AiResultValidator(),
                    false);
            Email email = new Email(
                    "e1", "a1", "p1", "t1",
                    "payroll@company.example",
                    "demo@localhost",
                    "Your invoice INV-9 is ready",
                    "Amount due",
                    Instant.parse("2026-03-01T00:00:00Z"),
                    "hash-invoice",
                    EmailStatus.QUEUED,
                    1);
            Optional<ClassificationCandidate> result = pipeline.classify(email);
            assertTrue(result.isPresent());
            assertEquals(ClassificationMethod.RULE, result.get().method());
            String financeId = runtime.root.compartments.findByName("Finance").orElseThrow().id();
            assertEquals(financeId, result.get().compartmentId());
        }
    }
}
