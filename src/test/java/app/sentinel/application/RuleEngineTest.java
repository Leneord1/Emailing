package app.sentinel.application;

import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleEngineTest {
    private final RuleEngine engine = new RuleEngine();

    @Test
    void matchesUnambiguousRule() {
        Email email = email("payroll@company.example", "Invoice ready", "Amount due");
        Rule rule = new Rule("r1", "finance", "Invoice", RuleField.SUBJECT, RuleOperator.CONTAINS, "invoice", 10, true);
        Optional<ClassificationCandidate> result = engine.evaluate(email, List.of(rule));
        assertTrue(result.isPresent());
        assertEquals("finance", result.get().compartmentId());
    }

    @Test
    void rejectsConflictingTopPriorityRules() {
        Email email = email("ops@company.example", "Invoice for project", "details");
        Rule finance = new Rule("r1", "finance", "Invoice", RuleField.SUBJECT, RuleOperator.CONTAINS, "invoice", 10, true);
        Rule work = new Rule("r2", "work", "Project", RuleField.SUBJECT, RuleOperator.CONTAINS, "project", 10, true);
        assertTrue(engine.evaluate(email, List.of(finance, work)).isEmpty());
    }

    @Test
    void higherPriorityWinsConflict() {
        Email email = email("ops@company.example", "Invoice for project", "details");
        Rule finance = new Rule("r1", "finance", "Invoice", RuleField.SUBJECT, RuleOperator.CONTAINS, "invoice", 20, true);
        Rule work = new Rule("r2", "work", "Project", RuleField.SUBJECT, RuleOperator.CONTAINS, "project", 10, true);
        Optional<ClassificationCandidate> result = engine.evaluate(email, List.of(finance, work));
        assertTrue(result.isPresent());
        assertEquals("finance", result.get().compartmentId());
    }

    private Email email(String sender, String subject, String body) {
        return new Email("e1", "a1", "p1", "t1", sender, "me@example", subject, body,
                Instant.parse("2026-03-01T00:00:00Z"), "hash", EmailStatus.QUEUED, 1);
    }
}
