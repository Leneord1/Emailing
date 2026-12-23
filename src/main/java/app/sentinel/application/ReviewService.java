package app.sentinel.application;

import app.sentinel.application.event.AppEvent;
import app.sentinel.application.event.EventBus;
import app.sentinel.application.port.CacheRepository;
import app.sentinel.application.port.ClassificationRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.application.port.EmailRepository;
import app.sentinel.application.port.FeedbackRepository;
import app.sentinel.application.port.RuleRepository;
import app.sentinel.application.port.SenderMappingRepository;
import app.sentinel.application.port.SettingsRepository;
import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.Classification;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStateMachine;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.Feedback;
import app.sentinel.domain.FeedbackAction;
import app.sentinel.domain.Ids;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;
import app.sentinel.domain.SenderMapping;

public final class ReviewService {
    private final EmailRepository emailRepository;
    private final ClassificationRepository classificationRepository;
    private final CompartmentRepository compartmentRepository;
    private final FeedbackRepository feedbackRepository;
    private final CacheRepository cacheRepository;
    private final SenderMappingRepository senderMappingRepository;
    private final RuleRepository ruleRepository;
    private final SettingsRepository settingsRepository;
    private final TransactionRunner transactions;
    private final ClockPort clock;
    private final EventBus events;
    private final AuditService audit;

    public ReviewService(
            EmailRepository emailRepository,
            ClassificationRepository classificationRepository,
            CompartmentRepository compartmentRepository,
            FeedbackRepository feedbackRepository,
            CacheRepository cacheRepository,
            SenderMappingRepository senderMappingRepository,
            RuleRepository ruleRepository,
            SettingsRepository settingsRepository,
            TransactionRunner transactions,
            ClockPort clock,
            EventBus events,
            AuditService audit
    ) {
        this.emailRepository = emailRepository;
        this.classificationRepository = classificationRepository;
        this.compartmentRepository = compartmentRepository;
        this.feedbackRepository = feedbackRepository;
        this.cacheRepository = cacheRepository;
        this.senderMappingRepository = senderMappingRepository;
        this.ruleRepository = ruleRepository;
        this.settingsRepository = settingsRepository;
        this.transactions = transactions;
        this.clock = clock;
        this.events = events;
        this.audit = audit;
    }

    public void approve(String emailId) {
        transactions.inTransaction(() -> {
            Email email = requireEmail(emailId);
            Classification current = classificationRepository.findActiveByEmailId(emailId)
                    .orElseThrow(() -> new DomainException("No active classification to approve"));
            Classification approved = replace(email, current.compartmentId(), 1.0, ClassificationMethod.HUMAN, "Approved by user");
            feedbackRepository.save(new Feedback(Ids.uuid(), approved.id(), FeedbackAction.APPROVE, current.compartmentId(), false, clock.now()));
            markClassified(email);
            senderMappingRepository.save(new SenderMapping(
                    ClassificationPipeline.normalizeSender(email.sender()),
                    approved.compartmentId(),
                    "review-approve",
                    clock.now()));
            audit.record(emailId, "REVIEW_APPROVED", current.compartmentId());
            events.publish(AppEvent.email("REVIEW_APPROVED", emailId, "Classification approved"));
        });
    }

    public void correct(String emailId, String compartmentId, boolean createRule) {
        transactions.inTransaction(() -> {
            Email email = requireEmail(emailId);
            Compartment compartment = compartmentRepository.findById(compartmentId)
                    .orElseThrow(() -> new DomainException("Unknown compartment"));
            Classification previous = classificationRepository.findActiveByEmailId(emailId).orElse(null);
            Classification corrected = replace(email, compartment.id(), 1.0, ClassificationMethod.HUMAN, "Corrected by user");
            feedbackRepository.save(new Feedback(
                    Ids.uuid(),
                    corrected.id(),
                    FeedbackAction.CORRECT,
                    compartment.id(),
                    createRule,
                    clock.now()));
            cacheRepository.deleteByCompartment(previous == null ? compartment.id() : previous.compartmentId());
            cacheRepository.deleteByCompartment(compartment.id());
            senderMappingRepository.save(new SenderMapping(
                    ClassificationPipeline.normalizeSender(email.sender()),
                    compartment.id(),
                    "review-correct",
                    clock.now()));
            if (createRule) {
                ruleRepository.save(new Rule(
                        Ids.uuid(),
                        compartment.id(),
                        "Sender equals " + email.sender(),
                        RuleField.SENDER,
                        RuleOperator.EQUALS,
                        email.sender(),
                        100,
                        true));
                settingsRepository.bumpConfigVersion();
                cacheRepository.clear();
            }
            markClassified(email);
            audit.record(emailId, "REVIEW_CORRECTED", compartment.name());
            events.publish(AppEvent.email("REVIEW_CORRECTED", emailId, "Classification corrected"));
        });
    }

    private Classification replace(Email email, String compartmentId, double confidence, ClassificationMethod method, String explanation) {
        classificationRepository.deactivateActive(email.id());
        Classification classification = new Classification(
                Ids.uuid(),
                email.id(),
                compartmentId,
                confidence,
                method,
                explanation,
                email.classificationGeneration(),
                true,
                clock.now());
        classificationRepository.save(classification);
        return classification;
    }

    private void markClassified(Email email) {
        if (email.status() == EmailStatus.REVIEW_REQUIRED) {
            emailRepository.update(email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.CLASSIFIED)));
        } else if (email.status() != EmailStatus.CLASSIFIED) {
            throw new DomainException("Email cannot be reviewed from status " + email.status());
        }
    }

    private Email requireEmail(String emailId) {
        return emailRepository.findById(emailId).orElseThrow(() -> new DomainException("Email not found"));
    }
}
