package app.sentinel.application;

import app.sentinel.application.event.AppEvent;
import app.sentinel.application.event.EventBus;
import app.sentinel.application.port.AccountRepository;
import app.sentinel.application.port.CheckpointRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.EmailProvider;
import app.sentinel.application.port.EmailRepository;
import app.sentinel.application.port.JobRepository;
import app.sentinel.application.port.TransactionRunner;
import app.sentinel.domain.Account;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailPage;
import app.sentinel.domain.EmailStateMachine;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.Ids;
import app.sentinel.domain.JobStatus;
import app.sentinel.domain.ProcessingJob;
import app.sentinel.domain.RawEmail;
import app.sentinel.domain.SyncCheckpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public final class SyncMailboxService {
    private static final Logger LOG = LoggerFactory.getLogger(SyncMailboxService.class);

    private final EmailProvider emailProvider;
    private final AccountRepository accountRepository;
    private final EmailRepository emailRepository;
    private final JobRepository jobRepository;
    private final CheckpointRepository checkpointRepository;
    private final TransactionRunner transactions;
    private final ClockPort clock;
    private final EventBus events;
    private final AuditService audit;
    private final int pageSize;
    private final int maxPages;

    public SyncMailboxService(
            EmailProvider emailProvider,
            AccountRepository accountRepository,
            EmailRepository emailRepository,
            JobRepository jobRepository,
            CheckpointRepository checkpointRepository,
            TransactionRunner transactions,
            ClockPort clock,
            EventBus events,
            AuditService audit,
            int pageSize,
            int maxPages
    ) {
        this.emailProvider = emailProvider;
        this.accountRepository = accountRepository;
        this.emailRepository = emailRepository;
        this.jobRepository = jobRepository;
        this.checkpointRepository = checkpointRepository;
        this.transactions = transactions;
        this.clock = clock;
        this.events = events;
        this.audit = audit;
        this.pageSize = pageSize;
        this.maxPages = maxPages;
    }

    public SyncResult synchronize() {
        if (!emailProvider.connected()) {
            throw new DomainException("Email provider is not connected");
        }
        Account account = ensureAccount();
        Optional<SyncCheckpoint> existing = checkpointRepository.findByAccountId(account.id());
        String historyId = existing.map(SyncCheckpoint::historyId).orElse(null);
        String pageToken = null;
        int ingested = 0;
        int skipped = 0;
        String latestHistory = historyId;
        boolean expired = false;

        for (int page = 0; page < maxPages; page++) {
            EmailPage result = emailProvider.fetch(expired ? null : historyId, pageToken, pageSize);
            if (result.historyExpired()) {
                expired = true;
                historyId = null;
                pageToken = null;
                continue;
            }
            for (RawEmail raw : result.emails()) {
                boolean created = ingest(account, EmailNormalizer.normalize(raw));
                if (created) {
                    ingested++;
                } else {
                    skipped++;
                }
            }
            if (result.historyId() != null && !result.historyId().isBlank()) {
                latestHistory = result.historyId();
            }
            pageToken = result.nextPageToken();
            if (pageToken == null || pageToken.isBlank()) {
                checkpointRepository.save(new SyncCheckpoint(account.id(), latestHistory, null, clock.now()));
                events.publish(AppEvent.of("SYNC_COMPLETE", "Synchronized " + ingested + " new messages"));
                audit.record(null, "SYNC_COMPLETE", "ingested=" + ingested + ", skipped=" + skipped);
                return new SyncResult(ingested, skipped, latestHistory);
            }
        }
        checkpointRepository.save(new SyncCheckpoint(account.id(), latestHistory, pageToken, clock.now()));
        events.publish(AppEvent.of("SYNC_PARTIAL", "Synchronization paused after page limit"));
        return new SyncResult(ingested, skipped, latestHistory);
    }

    private boolean ingest(Account account, RawEmail raw) {
        return transactions.inTransaction(() -> {
            Optional<Email> existing = emailRepository.findByProviderId(account.id(), raw.providerId());
            String hash = Ids.contentHash(raw.sender(), raw.subject(), raw.body());
            if (existing.isPresent()) {
                Email current = existing.get();
                if (hash.equals(current.contentHash())) {
                    return false;
                }
                Email updated = new Email(
                        current.id(),
                        current.accountId(),
                        current.providerId(),
                        raw.threadId(),
                        raw.sender(),
                        raw.recipients(),
                        raw.subject(),
                        raw.body(),
                        raw.receivedAt(),
                        hash,
                        current.status(),
                        current.classificationGeneration() + 1);
                emailRepository.update(updated);
                enqueue(updated);
                audit.record(updated.id(), "EMAIL_UPDATED", "content changed");
                return true;
            }
            Email email = new Email(
                    Ids.uuid(),
                    account.id(),
                    raw.providerId(),
                    raw.threadId(),
                    raw.sender(),
                    raw.recipients(),
                    raw.subject(),
                    raw.body(),
                    raw.receivedAt(),
                    hash,
                    EmailStatus.RECEIVED,
                    1);
            emailRepository.save(email);
            email = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.NORMALIZED));
            emailRepository.update(email);
            email = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.QUEUED));
            emailRepository.update(email);
            enqueue(email);
            audit.record(email.id(), "EMAIL_INGESTED", "queued for classification");
            return true;
        });
    }

    private void enqueue(Email email) {
        if (jobRepository.findLive(email.id(), email.classificationGeneration()).isPresent()) {
            return;
        }
        jobRepository.save(new ProcessingJob(
                Ids.uuid(),
                email.id(),
                email.classificationGeneration(),
                JobStatus.QUEUED,
                0,
                clock.now(),
                null,
                null,
                clock.now()));
        if (email.status() != EmailStatus.QUEUED && email.status() != EmailStatus.RECEIVED) {
            Email queued = email.withStatus(EmailStatus.QUEUED);
            try {
                if (email.status() == EmailStatus.CLASSIFIED) {
                    queued = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.RECLASSIFYING));
                    emailRepository.update(queued);
                    queued = queued.withStatus(EmailStateMachine.transition(queued.status(), EmailStatus.QUEUED));
                } else if (EmailStateMachine.canTransition(email.status(), EmailStatus.QUEUED)) {
                    queued = email.withStatus(EmailStateMachine.transition(email.status(), EmailStatus.QUEUED));
                }
                emailRepository.update(queued);
            } catch (DomainException ex) {
                LOG.warn("Could not queue email {}", email.id());
            }
        }
        events.publish(AppEvent.email("JOB_ENQUEUED", email.id(), "Classification job queued"));
    }

    private Account ensureAccount() {
        return accountRepository.findByEmail(emailProvider.accountEmail()).orElseGet(() -> {
            Account account = new Account(Ids.uuid(), emailProvider.providerName(), emailProvider.accountEmail(), clock.now());
            accountRepository.save(account);
            return account;
        });
    }

    public record SyncResult(int ingested, int skipped, String historyId) {
    }
}
