package app.sentinel.application;

import app.sentinel.application.port.AiClassifier;
import app.sentinel.application.port.CacheRepository;
import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.application.port.RuleRepository;
import app.sentinel.application.port.SenderMappingRepository;
import app.sentinel.application.port.SettingsRepository;
import app.sentinel.domain.AiClassificationRequest;
import app.sentinel.domain.AiClassificationResponse;
import app.sentinel.domain.CacheEntry;
import app.sentinel.domain.ClassificationCandidate;
import app.sentinel.domain.ClassificationMethod;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.Email;
import app.sentinel.domain.Ids;
import app.sentinel.domain.SenderMapping;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ClassificationPipeline {
    private final CacheRepository cacheRepository;
    private final SenderMappingRepository senderMappingRepository;
    private final RuleRepository ruleRepository;
    private final CompartmentRepository compartmentRepository;
    private final SettingsRepository settingsRepository;
    private final AiClassifier aiClassifier;
    private final RuleEngine ruleEngine;
    private final AiResultValidator validator;
    private final boolean embeddingsEnabled;

    public ClassificationPipeline(
            CacheRepository cacheRepository,
            SenderMappingRepository senderMappingRepository,
            RuleRepository ruleRepository,
            CompartmentRepository compartmentRepository,
            SettingsRepository settingsRepository,
            AiClassifier aiClassifier,
            RuleEngine ruleEngine,
            AiResultValidator validator,
            boolean embeddingsEnabled
    ) {
        this.cacheRepository = cacheRepository;
        this.senderMappingRepository = senderMappingRepository;
        this.ruleRepository = ruleRepository;
        this.compartmentRepository = compartmentRepository;
        this.settingsRepository = settingsRepository;
        this.aiClassifier = aiClassifier;
        this.ruleEngine = ruleEngine;
        this.validator = validator;
        this.embeddingsEnabled = embeddingsEnabled;
    }

    public Optional<ClassificationCandidate> classify(Email email) {
        List<Compartment> compartments = compartmentRepository.findAll();
        Optional<ClassificationCandidate> cacheHit = fromCache(email, compartments);
        if (cacheHit.isPresent()) {
            return cacheHit;
        }
        Optional<ClassificationCandidate> senderHit = fromSender(email, compartments);
        if (senderHit.isPresent()) {
            return senderHit;
        }
        Optional<ClassificationCandidate> ruleHit = ruleEngine.evaluate(email, ruleRepository.findEnabled());
        if (ruleHit.isPresent() && authorized(ruleHit.get(), compartments)) {
            return ruleHit;
        }
        if (embeddingsEnabled) {
            // L3 embeddings remain a stretch goal and are skipped when disabled.
        }
        return fromAi(email, compartments);
    }

    private Optional<ClassificationCandidate> fromCache(Email email, List<Compartment> compartments) {
        String key = Ids.cacheKey(email.contentHash(), settingsRepository.configVersion(), aiClassifier.modelId());
        Optional<CacheEntry> cached = cacheRepository.find(key);
        if (cached.isEmpty()) {
            return Optional.empty();
        }
        ClassificationCandidate candidate = new ClassificationCandidate(
                cached.get().compartmentId(),
                cached.get().confidence(),
                ClassificationMethod.CACHE,
                cached.get().explanation());
        return authorized(candidate, compartments) ? Optional.of(candidate) : Optional.empty();
    }

    private Optional<ClassificationCandidate> fromSender(Email email, List<Compartment> compartments) {
        Optional<SenderMapping> mapping = senderMappingRepository.findBySender(normalizeSender(email.sender()));
        if (mapping.isEmpty()) {
            return Optional.empty();
        }
        ClassificationCandidate candidate = new ClassificationCandidate(
                mapping.get().compartmentId(),
                0.93,
                ClassificationMethod.SENDER_MAPPING,
                "Sender mapping from " + mapping.get().source());
        return authorized(candidate, compartments) ? Optional.of(candidate) : Optional.empty();
    }

    private Optional<ClassificationCandidate> fromAi(Email email, List<Compartment> compartments) {
        if (!aiClassifier.available() || compartments.isEmpty()) {
            return Optional.empty();
        }
        boolean redact = Boolean.parseBoolean(settingsRepository.get("ai.redact").orElse("true"));
        String body = email.body();
        if (body.length() > 4000) {
            body = body.substring(0, 4000);
        }
        if (redact) {
            body = SensitiveDataRedactor.redact(body);
        }
        AiClassificationRequest request = new AiClassificationRequest(
                email.sender(),
                email.subject(),
                body,
                compartments.stream().map(Compartment::name).toList());
        AiClassificationResponse response = aiClassifier.classify(request);
        return validator.validate(response.rawJson(), compartments, aiClassifier.method());
    }

    private boolean authorized(ClassificationCandidate candidate, List<Compartment> compartments) {
        return compartments.stream().anyMatch(c -> c.id().equals(candidate.compartmentId()));
    }

    public static String normalizeSender(String sender) {
        return sender == null ? "" : sender.trim().toLowerCase(Locale.ROOT);
    }
}
