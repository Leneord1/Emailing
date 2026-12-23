package app.sentinel.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class EmailStateMachine {
    private static final Map<EmailStatus, Set<EmailStatus>> ALLOWED = new EnumMap<>(EmailStatus.class);

    static {
        ALLOWED.put(EmailStatus.RECEIVED, EnumSet.of(EmailStatus.NORMALIZED));
        ALLOWED.put(EmailStatus.NORMALIZED, EnumSet.of(EmailStatus.QUEUED));
        ALLOWED.put(EmailStatus.QUEUED, EnumSet.of(EmailStatus.CLASSIFYING));
        ALLOWED.put(EmailStatus.CLASSIFYING, EnumSet.of(
                EmailStatus.CLASSIFIED,
                EmailStatus.REVIEW_REQUIRED,
                EmailStatus.RETRY_PENDING,
                EmailStatus.FAILED));
        ALLOWED.put(EmailStatus.RETRY_PENDING, EnumSet.of(EmailStatus.QUEUED, EmailStatus.FAILED));
        ALLOWED.put(EmailStatus.REVIEW_REQUIRED, EnumSet.of(EmailStatus.CLASSIFIED));
        ALLOWED.put(EmailStatus.CLASSIFIED, EnumSet.of(EmailStatus.RECLASSIFYING));
        ALLOWED.put(EmailStatus.RECLASSIFYING, EnumSet.of(EmailStatus.QUEUED));
        ALLOWED.put(EmailStatus.FAILED, EnumSet.of(EmailStatus.QUEUED));
    }

    private EmailStateMachine() {
    }

    public static boolean canTransition(EmailStatus from, EmailStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static EmailStatus transition(EmailStatus from, EmailStatus to) {
        if (!canTransition(from, to)) {
            throw new DomainException("Invalid email state transition: " + from + " -> " + to);
        }
        return to;
    }
}
