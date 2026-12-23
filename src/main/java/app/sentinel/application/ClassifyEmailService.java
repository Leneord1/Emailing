package app.sentinel.application;

import app.sentinel.application.event.AppEvent;
import app.sentinel.application.event.EventBus;
import app.sentinel.application.port.CacheRepository;
import app.sentinel.application.port.ClassificationRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.EmailRepository;
import app.sentinel.application.port.JobRepository;
import app.sentinel.application.port.SettingsRepository;
import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.CacheEntry;
import app.sentinel.domain.Classification;
import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStateMachine;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.Ids;
import app.sentinel.domain.JobStatus;
import app.sentinel.domain.ProcessingJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class ClassifyEmailService {
    private static final Logger LOG = LoggerFactory.getLogger(ClassifyEmailService.class);

    private final EmailRepository emailRepository;
    private final ClassificationRepository classificationRepository;
    private final JobRepository jobRepository;
    private final CacheRepository cacheRepository;
    private final SettingsRepository settingsRepository;
    private final ClassificationPipeline pipeline;
    private final ConfidencePolicy confidencePolicy;
    private final TransactionRunner transactions;
    private final ClockPort clock;
    private final EventBus events;
    private final AuditService audit;
    private final int maxRetries;
    private final String modelId;

    public ClassifyEmailService(
            EmailRepository emailRepository,
            ClassificationRepository classificationRepository,
            JobRepository jobRepository,
            CacheRepository cacheRepository,
            SettingsRepository settingsRepository,
            ClassificationPipeline pipeline,
            ConfidencePolicy confidencePolicy,
            TransactionRunner transactions,
            ClockPort clock,
            EventBus events,
            AuditService audit,
            int maxRetries,
            String modelId
    ) {
        this.emailRepository = emailRepository;
        this.classificationRepository = classificationRepository;
        this.jobRepository = jobRepository;
        this.cacheRepository = cacheRepository;
        this.settingsRepository = settingsRepository;
        this.pipeline = pipeline;
        this.confidencePolicy = confidencePolicy;
        this.transactions = transactions;
        this.clock = clock;
        this.events = events;
        this.audit = audit;
        this.maxRetries = maxRetries;
        this.modelId = modelId;
    }

    public void process(ProcessingJob job) {
        Email email = emailRepository.findById(job.emailId())
                .orElseThrow(() -> new DomainException("Email not found for job " + job.id()));
        if (email.classificationGeneration() != job.generation()) {
            complete(job, JobStatus.COMPLETED, null);
            return;
        }
        markClassifying(email);
        try {
            Optional<ClassificationCandidate> candidate = pipeline.classify(email);
            persistOutcome(email, job, candidate);
        } catch (TransientProcessingException ex) {
            retryOrFail(email, job, ex.getMessage(), true);
        } catch (RuntimeException ex) {
            LOG.warn("Classification failed for email {}: {}", email.id(), ex.toString(), ex);
            retryOrFail(email, job, "Classification failed", false);
        }
    }

    private void persistOutcome(Email email, ProcessingJob job, Optional<ClassificationCandidate> candidate) {
        transactions.inTransaction(() -> {
            Email current = emailRepository.findById(email.id()).orElseThrow();
            if (candidate.isPresent() && confidencePolicy.confident(candidate.get().method(), candidate.get().confidence())) {
                Classification classification = activate(current, candidate.get());
                Email classified = current.withStatus(EmailStateMachine.transition(current.status(), EmailStatus.CLASSIFIED));
                emailRepository.update(classified);
                cacheRepository.save(new CacheEntry(
                        Ids.cacheKey(current.contentHash(), settingsRepository.configVersion(), modelId),
                        classification.compartmentId(),
                        classification.confidence(),
                        classification.method(),
                        classification.explanation(),
                        clock.now()));
                complete(job, JobStatus.COMPLETED, null);
                audit.record(current.id(), "CLASSIFIED", classification.method().name());
                events.publish(AppEvent.email("CLASSIFIED", current.id(), "Email classified"));
            } else {
                if (candidate.isPresent()) {
                    activate(current, candidate.get());
                }
                Email review = current.withStatus(EmailStateMachine.transition(current.status(), EmailStatus.REVIEW_REQUIRED));
                emailRepository.update(review);
                complete(job, JobStatus.COMPLETED, null);
                audit.record(current.id(), "REVIEW_REQUIRED", candidate.map(ClassificationCandidate::explanation).orElse("no candidate"));
                events.publish(AppEvent.email("REVIEW_REQUIRED", current.id(), "Human review required"));
            }
        });
    }

    private Classification activate(Email email, ClassificationCandidate candidate) {
        classificationRepository.deactivateActive(email.id());
        Classification classification = new Classification(
                Ids.uuid(),
                email.id(),
                candidate.compartmentId(),
                candidate.confidence(),
                candidate.method(),
                candidate.explanation(),
                email.classificationGeneration(),
                true,
                clock.now());
        classificationRepository.save(classification);
        return classification;
    }

    private void markClassifying(Email email) {
        transactions.inTransaction(() -> {
            Email current = emailRepository.findById(email.id()).orElseThrow();
            if (current.status() == EmailStatus.QUEUED || current.status() == EmailStatus.RETRY_PENDING) {
                EmailStatus next = current.status() == EmailStatus.RETRY_PENDING
                        ? EmailStateMachine.transition(current.status(), EmailStatus.QUEUED)
                        : current.status();
                Email queued = current.withStatus(next);
                if (current.status() == EmailStatus.RETRY_PENDING) {
                    emailRepository.update(queued);
                }
                Email classifying = queued.withStatus(EmailStateMachine.transition(queued.status(), EmailStatus.CLASSIFYING));
                emailRepository.update(classifying);
            } else if (current.status() != EmailStatus.CLASSIFYING) {
                throw new DomainException("Email is not ready for classification: " + current.status());
            }
        });
    }

    private void retryOrFail(Email email, ProcessingJob job, String error, boolean transientFailure) {
        transactions.inTransaction(() -> {
            Email current = emailRepository.findById(email.id()).orElseThrow();
            int retries = job.retryCount() + 1;
            boolean exhausted = !transientFailure || retries > maxRetries;
            if (exhausted) {
                if (current.status() == EmailStatus.CLASSIFYING) {
                    emailRepository.update(current.withStatus(EmailStateMachine.transition(current.status(), EmailStatus.FAILED)));
                }
                jobRepository.update(new ProcessingJob(job.id(), job.emailId(), job.generation(), JobStatus.FAILED,
                        retries, null, null, error, job.createdAt()));
                audit.record(email.id(), "FAILED", error);
                events.publish(AppEvent.email("FAILED", email.id(), "Classification failed"));
            } else {
                if (current.status() == EmailStatus.CLASSIFYING) {
                    emailRepository.update(current.withStatus(EmailStateMachine.transition(current.status(), EmailStatus.RETRY_PENDING)));
                }
                jobRepository.update(new ProcessingJob(job.id(), job.emailId(), job.generation(), JobStatus.RETRY_PENDING,
                        retries, clock.now().plus(backoff(retries)), null, error, job.createdAt()));
                audit.record(email.id(), "RETRY_PENDING", error);
                events.publish(AppEvent.email("RETRY_PENDING", email.id(), "Retry scheduled"));
            }
        });
    }

    private void complete(ProcessingJob job, JobStatus status, String error) {
        jobRepository.update(new ProcessingJob(job.id(), job.emailId(), job.generation(), status,
                job.retryCount(), null, null, error, job.createdAt()));
    }

    private Duration backoff(int retryCount) {
        long base = Math.min(60_000L, (1L << Math.min(retryCount, 6)) * 500L);
        long jitter = ThreadLocalRandom.current().nextLong(0, 250);
        return Duration.ofMillis(base + jitter);
    }
}
