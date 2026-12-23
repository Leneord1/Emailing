package app.sentinel;

import app.sentinel.application.SyncMailboxService;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.EmailSummary;
import app.sentinel.support.TestRuntime;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncAndClassifyIntegrationTest {
    @Test
    void demoSyncDeduplicatesAndClassifies() throws Exception {
        try (TestRuntime runtime = new TestRuntime()) {
            runtime.root.start();
            SyncMailboxService.SyncResult first = runtime.root.sync.synchronize();
            assertEquals(6, first.ingested());
            waitUntilProcessed(runtime);
            SyncMailboxService.SyncResult second = runtime.root.sync.synchronize();
            assertEquals(0, second.ingested());
            assertEquals(6, second.skipped());
            List<EmailSummary> all = runtime.root.search.search(null, null, null);
            assertEquals(6, all.size());
            assertTrue(all.stream().noneMatch(row -> row.status() == EmailStatus.QUEUED || row.status() == EmailStatus.CLASSIFYING));
            assertFalse(runtime.root.audits.recent(20).isEmpty());
        }
    }

    @Test
    void reviewCorrectionPersistsHumanClassification() throws Exception {
        try (TestRuntime runtime = new TestRuntime()) {
            runtime.root.start();
            runtime.root.sync.synchronize();
            waitUntilProcessed(runtime);
            EmailSummary review = runtime.root.search.search(null, null, EmailStatus.REVIEW_REQUIRED)
                    .stream()
                    .findFirst()
                    .orElseGet(() -> runtime.root.search.search(null, null, EmailStatus.CLASSIFIED).getFirst());
            String compartmentId = runtime.root.compartments.findByName("Personal").orElseThrow().id();
            if (review.status() == EmailStatus.REVIEW_REQUIRED) {
                runtime.root.review.correct(review.emailId(), compartmentId, true);
            } else {
                runtime.root.review.correct(review.emailId(), compartmentId, false);
            }
            EmailSummary updated = runtime.root.search.search(review.subject(), null, null).getFirst();
            assertEquals(EmailStatus.CLASSIFIED, updated.status());
            assertEquals("Personal", updated.compartmentName());
            assertEquals("HUMAN", updated.method());
        }
    }

    private void waitUntilProcessed(TestRuntime runtime) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(15));
        while (Instant.now().isBefore(deadline)) {
            long pending = runtime.root.emails.countByStatus(EmailStatus.QUEUED)
                    + runtime.root.emails.countByStatus(EmailStatus.CLASSIFYING)
                    + runtime.root.emails.countByStatus(EmailStatus.RETRY_PENDING)
                    + runtime.root.emails.countByStatus(EmailStatus.RECEIVED)
                    + runtime.root.emails.countByStatus(EmailStatus.NORMALIZED);
            if (pending == 0 && runtime.root.search.search(null, null, null).size() == 6) {
                return;
            }
            Thread.sleep(150);
        }
        throw new AssertionError("Timed out waiting for classification");
    }
}
