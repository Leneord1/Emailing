package app.sentinel.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailStateMachineTest {
    @Test
    void allowsHappyPathTransitions() {
        assertEquals(EmailStatus.NORMALIZED, EmailStateMachine.transition(EmailStatus.RECEIVED, EmailStatus.NORMALIZED));
        assertEquals(EmailStatus.QUEUED, EmailStateMachine.transition(EmailStatus.NORMALIZED, EmailStatus.QUEUED));
        assertEquals(EmailStatus.CLASSIFYING, EmailStateMachine.transition(EmailStatus.QUEUED, EmailStatus.CLASSIFYING));
        assertEquals(EmailStatus.CLASSIFIED, EmailStateMachine.transition(EmailStatus.CLASSIFYING, EmailStatus.CLASSIFIED));
    }

    @Test
    void rejectsInvalidTransition() {
        assertFalse(EmailStateMachine.canTransition(EmailStatus.RECEIVED, EmailStatus.CLASSIFIED));
        assertThrows(DomainException.class, () -> EmailStateMachine.transition(EmailStatus.CLASSIFIED, EmailStatus.QUEUED));
    }

    @Test
    void allowsReviewAndRetryPaths() {
        assertTrue(EmailStateMachine.canTransition(EmailStatus.CLASSIFYING, EmailStatus.REVIEW_REQUIRED));
        assertTrue(EmailStateMachine.canTransition(EmailStatus.REVIEW_REQUIRED, EmailStatus.CLASSIFIED));
        assertTrue(EmailStateMachine.canTransition(EmailStatus.RETRY_PENDING, EmailStatus.QUEUED));
        assertTrue(EmailStateMachine.canTransition(EmailStatus.FAILED, EmailStatus.QUEUED));
    }
}
