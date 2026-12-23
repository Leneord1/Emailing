package app.sentinel.application;

import app.sentinel.application.port.CacheRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.application.port.RuleRepository;
import app.sentinel.application.port.SenderMappingRepository;
import app.sentinel.application.port.SettingsRepository;
import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.Ids;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;

import java.util.List;

public final class CompartmentService {
    private final CompartmentRepository compartmentRepository;
    private final RuleRepository ruleRepository;
    private final CacheRepository cacheRepository;
    private final SenderMappingRepository senderMappingRepository;
    private final SettingsRepository settingsRepository;
    private final TransactionRunner transactions;
    private final ClockPort clock;
    private final AuditService audit;

    public CompartmentService(
            CompartmentRepository compartmentRepository,
            RuleRepository ruleRepository,
            CacheRepository cacheRepository,
            SenderMappingRepository senderMappingRepository,
            SettingsRepository settingsRepository,
            TransactionRunner transactions,
            ClockPort clock,
            AuditService audit
    ) {
        this.compartmentRepository = compartmentRepository;
        this.ruleRepository = ruleRepository;
        this.cacheRepository = cacheRepository;
        this.senderMappingRepository = senderMappingRepository;
        this.settingsRepository = settingsRepository;
        this.transactions = transactions;
        this.clock = clock;
        this.audit = audit;
    }

    public List<Compartment> list() {
        return compartmentRepository.findAll();
    }

    public List<Rule> rules() {
        return ruleRepository.findAll();
    }

    public Compartment create(String name, String description) {
        if (name == null || name.isBlank()) {
            throw new DomainException("Compartment name is required");
        }
        if (compartmentRepository.findByName(name.trim()).isPresent()) {
            throw new DomainException("Compartment already exists");
        }
        Compartment compartment = new Compartment(Ids.uuid(), name.trim(), description == null ? "" : description.trim(), clock.now());
        transactions.inTransaction(() -> {
            compartmentRepository.save(compartment);
            settingsRepository.bumpConfigVersion();
            cacheRepository.clear();
            audit.record(null, "COMPARTMENT_CREATED", compartment.name());
        });
        return compartment;
    }

    public void delete(String compartmentId) {
        transactions.inTransaction(() -> {
            compartmentRepository.delete(compartmentId);
            senderMappingRepository.deleteByCompartment(compartmentId);
            cacheRepository.deleteByCompartment(compartmentId);
            settingsRepository.bumpConfigVersion();
            audit.record(null, "COMPARTMENT_DELETED", compartmentId);
        });
    }

    public Rule addRule(String compartmentId, String name, RuleField field, RuleOperator operator, String value, int priority) {
        compartmentRepository.findById(compartmentId).orElseThrow(() -> new DomainException("Unknown compartment"));
        if (value == null || value.isBlank()) {
            throw new DomainException("Rule value is required");
        }
        Rule rule = new Rule(Ids.uuid(), compartmentId, name == null || name.isBlank() ? value : name, field, operator, value.trim(), priority, true);
        transactions.inTransaction(() -> {
            ruleRepository.save(rule);
            settingsRepository.bumpConfigVersion();
            cacheRepository.clear();
            audit.record(null, "RULE_CREATED", rule.name());
        });
        return rule;
    }

    public void deleteRule(String ruleId) {
        transactions.inTransaction(() -> {
            ruleRepository.delete(ruleId);
            settingsRepository.bumpConfigVersion();
            cacheRepository.clear();
            audit.record(null, "RULE_DELETED", ruleId);
        });
    }
}
