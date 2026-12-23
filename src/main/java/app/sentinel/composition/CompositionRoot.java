package app.sentinel.composition;

import app.sentinel.application.AuditService;
import app.sentinel.application.AiResultValidator;
import app.sentinel.application.ClassificationPipeline;
import app.sentinel.application.ClassifyEmailService;
import app.sentinel.application.CompartmentService;
import app.sentinel.application.ConfidencePolicy;
import app.sentinel.application.ReclassifyService;
import app.sentinel.application.ReviewService;
import app.sentinel.application.RuleEngine;
import app.sentinel.application.SearchService;
import app.sentinel.application.SyncMailboxService;
import app.sentinel.application.event.EventBus;
import app.sentinel.application.port.AccountRepository;
import app.sentinel.application.port.AiClassifier;
import app.sentinel.application.port.AuditRepository;
import app.sentinel.application.port.CacheRepository;
import app.sentinel.application.port.CheckpointRepository;
import app.sentinel.application.port.ClassificationRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.application.port.CredentialStore;
import app.sentinel.application.port.EmailProvider;
import app.sentinel.application.port.EmailRepository;
import app.sentinel.application.port.FeedbackRepository;
import app.sentinel.application.port.JobRepository;
import app.sentinel.application.port.RuleRepository;
import app.sentinel.application.port.SenderMappingRepository;
import app.sentinel.application.port.SettingsRepository;
import app.sentinel.infrastructure.AppConfig;
import app.sentinel.infrastructure.AppPaths;
import app.sentinel.infrastructure.SeedData;
import app.sentinel.infrastructure.SystemClock;
import app.sentinel.infrastructure.ai.LocalHeuristicClassifier;
import app.sentinel.infrastructure.ai.OpenAiCompatibleClassifier;
import app.sentinel.infrastructure.ai.RoutingAiClassifier;
import app.sentinel.infrastructure.jobs.JobDispatcher;
import app.sentinel.infrastructure.mail.DemoEmailProvider;
import app.sentinel.infrastructure.mail.GmailEmailProvider;
import app.sentinel.infrastructure.mail.GmailOAuthService;
import app.sentinel.infrastructure.mail.SwitchingEmailProvider;
import app.sentinel.infrastructure.security.AesCredentialStore;
import app.sentinel.infrastructure.sqlite.Database;
import app.sentinel.infrastructure.sqlite.DatabaseMigrator;
import app.sentinel.infrastructure.sqlite.JdbcAccountRepository;
import app.sentinel.infrastructure.sqlite.JdbcAuditRepository;
import app.sentinel.infrastructure.sqlite.JdbcCacheRepository;
import app.sentinel.infrastructure.sqlite.JdbcCheckpointRepository;
import app.sentinel.infrastructure.sqlite.JdbcClassificationRepository;
import app.sentinel.infrastructure.sqlite.JdbcCompartmentRepository;
import app.sentinel.infrastructure.sqlite.JdbcEmailRepository;
import app.sentinel.infrastructure.sqlite.JdbcFeedbackRepository;
import app.sentinel.infrastructure.sqlite.JdbcJobRepository;
import app.sentinel.infrastructure.sqlite.JdbcRuleRepository;
import app.sentinel.infrastructure.sqlite.JdbcSenderMappingRepository;
import app.sentinel.infrastructure.sqlite.JdbcSettingsRepository;

public final class CompositionRoot implements AutoCloseable {
    public final AppPaths paths;
    public final AppConfig config;
    public final Database database;
    public final EventBus events = new EventBus();
    public final ClockPort clock = new SystemClock();
    public final CredentialStore credentials;
    public final SettingsRepository settings;
    public final GmailOAuthService gmailOAuth;
    public final EmailProvider emailProvider;
    public final AccountRepository accounts;
    public final EmailRepository emails;
    public final CompartmentRepository compartments;
    public final RuleRepository rules;
    public final ClassificationRepository classifications;
    public final JobRepository jobs;
    public final CheckpointRepository checkpoints;
    public final CacheRepository cache;
    public final SenderMappingRepository senderMappings;
    public final FeedbackRepository feedback;
    public final AuditRepository audits;
    public final AuditService auditService;
    public final AiClassifier aiClassifier;
    public final SyncMailboxService sync;
    public final ClassifyEmailService classify;
    public final ReviewService review;
    public final CompartmentService compartmentService;
    public final SearchService search;
    public final ReclassifyService reclassify;
    public final JobDispatcher dispatcher;

    public CompositionRoot(AppPaths paths) {
        this.paths = paths;
        this.config = new AppConfig();
        paths.ensure();
        DatabaseMigrator.migrate(paths.databaseFile());
        this.database = new Database(paths.databaseFile());
        this.credentials = new AesCredentialStore(paths.credentialsDir(), paths.keyFile());
        this.settings = new JdbcSettingsRepository(database);
        this.accounts = new JdbcAccountRepository(database);
        this.emails = new JdbcEmailRepository(database);
        this.compartments = new JdbcCompartmentRepository(database);
        this.rules = new JdbcRuleRepository(database);
        this.classifications = new JdbcClassificationRepository(database);
        this.jobs = new JdbcJobRepository(database);
        this.checkpoints = new JdbcCheckpointRepository(database);
        this.cache = new JdbcCacheRepository(database);
        this.senderMappings = new JdbcSenderMappingRepository(database);
        this.feedback = new JdbcFeedbackRepository(database);
        this.audits = new JdbcAuditRepository(database);
        this.auditService = new AuditService(audits, clock);
        this.gmailOAuth = new GmailOAuthService(paths.clientSecretFile(), credentials);
        this.emailProvider = new SwitchingEmailProvider(new GmailEmailProvider(gmailOAuth), new DemoEmailProvider());
        OpenAiCompatibleClassifier remote = new OpenAiCompatibleClassifier(settings, credentials, config.aiBaseUrl(), config.aiModel());
        this.aiClassifier = new RoutingAiClassifier(remote, new LocalHeuristicClassifier());
        ClassificationPipeline pipeline = new ClassificationPipeline(
                cache, senderMappings, rules, compartments, settings, aiClassifier,
                new RuleEngine(), new AiResultValidator(), config.embeddingsEnabled());
        this.sync = new SyncMailboxService(emailProvider, accounts, emails, jobs, checkpoints, database, clock, events, auditService,
                config.pageSize(), config.maxPages());
        this.classify = new ClassifyEmailService(emails, classifications, jobs, cache, settings, pipeline,
                new ConfidencePolicy(config.confidenceThreshold()), database, clock, events, auditService,
                config.maxRetries(), aiClassifier.modelId());
        this.review = new ReviewService(emails, classifications, compartments, feedback, cache, senderMappings, rules, settings,
                database, clock, events, auditService);
        this.compartmentService = new CompartmentService(compartments, rules, cache, senderMappings, settings, database, clock, auditService);
        this.search = new SearchService(emails);
        this.reclassify = new ReclassifyService(emails, jobs, database, clock, events, auditService);
        this.dispatcher = new JobDispatcher(jobs, classify, clock, config.workerCount(), config.leaseSeconds());
        new SeedData(compartments, compartmentService).ensureDefaults();
        settings.put("ai.redact", settings.get("ai.redact").orElse("true"));
    }

    public void start() {
        dispatcher.start();
    }

    @Override
    public void close() {
        dispatcher.close();
        database.close();
    }
}
