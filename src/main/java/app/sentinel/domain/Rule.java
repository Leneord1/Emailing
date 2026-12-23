package app.sentinel.domain;

public record Rule(
        String id,
        String compartmentId,
        String name,
        RuleField field,
        RuleOperator operator,
        String value,
        int priority,
        boolean enabled
) {
}
