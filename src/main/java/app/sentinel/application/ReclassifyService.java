package app.sentinel.application;

import app.sentinel.application.event.AppEvent;
import app.sentinel.application.event.EventBus;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.EmailRepository;
import app.sentinel.application.port.JobRepository;
import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStateMachine;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.Ids;
import app.sentinel.domain.JobStatus;
import app.sentinel.domain.ProcessingJob;

public final class ReclassifyService {
    private final EmailRepository emailRepository;
    private final JobRepository jobRepository;
    private final TransactionRunner transactions;
    private final ClockPort clock;
    private final EventBus events;
    private final AuditService audit;

    public ReclassifyService(
            EmailRepository emailRepository,
            JobRepository jobRepository,
            TransactionRunner transactions,
            ClockPort clock,
            EventBus events,
            AuditService audit
    ) {
        this.emailRepository = emailRepository;
        this.jobRepository = jobRepository;
        this.transactions = transactions;
        this.clock = clock;
        this.events = events;
        this.audit = audit;
    }

    public void reclassify(String emailId) {
        transactions.inTransaction(() -> {
            Email email = emailRepository.findById(emailId).orElseThrow(() -> new DomainException("Email not found"));
            Email next = email;
            if (email.status() == EmailStatus.CLASSIFIED) {
                next = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.RECLASSIFYING));
                emailRepository.update(next);
                next = next.withGeneration(next.classificationGeneration() + 1)
                        .withStatus(EmailStateMachine.transition(next.status(), EmailStatus.QUEUED));
            } else if (email.status() == EmailStatus.FAILED) {
                next = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.QUEUED));
            } else if (email.status() == EmailStatus.REVIEW_REQUIRED) {
                throw new DomainException("Review the email before requesting reclassification");
            }
            emailRepository.update(next);
            jobRepository.save(new ProcessingJob(
                    Ids.uuid(),
                    next.id(),
                    next.classificationGeneration(),
                    JobStatus.QUEUED,
                    0,
                    clock.now(),
                    null,
                    null,
                    clock.now()));
            audit.record(emailId, "RECLASSIFY", "generation " + next.classificationGeneration());
            events.publish(AppEvent.email("RECLASSIFY", emailId, "Reclassification queued"));
        });
    }

    public void retryFailed(String emailId) {
        reclassify(emailId);
    }
}
