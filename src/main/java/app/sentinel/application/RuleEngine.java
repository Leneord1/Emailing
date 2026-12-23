package app.sentinel.application;

import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Email;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class RuleEngine {
    public Optional<ClassificationCandidate> evaluate(Email email, List<Rule> rules) {
        List<Rule> matches = new ArrayList<>();
        for (Rule rule : rules) {
            if (rule.enabled() && matches(email, rule)) {
                matches.add(rule);
            }
        }
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        matches.sort(Comparator.comparingInt(Rule::priority).reversed());
        int topPriority = matches.getFirst().priority();
        Set<String> topCompartments = new LinkedHashSet<>();
        for (Rule match : matches) {
            if (match.priority() == topPriority) {
                topCompartments.add(match.compartmentId());
            }
        }
        if (topCompartments.size() != 1) {
            return Optional.empty();
        }
        Rule winner = matches.getFirst();
        return Optional.of(new ClassificationCandidate(
                winner.compartmentId(),
                0.92,
                ClassificationMethod.RULE,
                "Matched rule '" + winner.name() + "'"));
    }

    public List<Rule> matching(Email email, List<Rule> rules) {
        return rules.stream().filter(rule -> rule.enabled() && matches(email, rule)).toList();
    }

    private boolean matches(Email email, Rule rule) {
        String haystack = fieldValue(email, rule.field()).toLowerCase(Locale.ROOT);
        String needle = rule.value() == null ? "" : rule.value().toLowerCase(Locale.ROOT);
        if (needle.isBlank()) {
            return false;
        }
        return switch (rule.operator()) {
            case CONTAINS -> haystack.contains(needle);
            case EQUALS -> haystack.equals(needle);
            case STARTS_WITH -> haystack.startsWith(needle);
        };
    }

    private String fieldValue(Email email, RuleField field) {
        return switch (field) {
            case SENDER -> nullToEmpty(email.sender());
            case SUBJECT -> nullToEmpty(email.subject());
            case BODY -> nullToEmpty(email.body());
            case RECIPIENTS -> nullToEmpty(email.recipients());
        };
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
