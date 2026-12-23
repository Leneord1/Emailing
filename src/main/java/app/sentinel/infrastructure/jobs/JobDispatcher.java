package app.sentinel.infrastructure.jobs;

import app.sentinel.application.ClassifyEmailService;
import app.sentinel.application.port.ClockPort;
import app.sentinel.application.port.JobRepository;
import app.sentinel.domain.ProcessingJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

public final class JobDispatcher implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(JobDispatcher.class);

    private final JobRepository jobRepository;
    private final ClassifyEmailService classifyEmailService;
    private final ClockPort clock;
    private final Duration lease;
    private final Semaphore capacity;
    private final ExecutorService workers;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread loop;

    public JobDispatcher(
            JobRepository jobRepository,
            ClassifyEmailService classifyEmailService,
            ClockPort clock,
            int workerCount,
            int leaseSeconds
    ) {
        this.jobRepository = jobRepository;
        this.classifyEmailService = classifyEmailService;
        this.clock = clock;
        this.lease = Duration.ofSeconds(leaseSeconds);
        this.capacity = new Semaphore(workerCount);
        this.workers = Executors.newVirtualThreadPerTaskExecutor();
    }

    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        loop = Thread.ofVirtual().name("job-dispatcher").start(this::runLoop);
    }

    public void notifyWork() {
        // Polling loop picks up persisted jobs even if a notification is missed.
    }

    private void runLoop() {
        while (running.get()) {
            try {
                if (!capacity.tryAcquire()) {
                    Thread.sleep(150);
                    continue;
                }
                Optional<ProcessingJob> claimed = jobRepository.claimNext(clock.now(), clock.now().plus(lease));
                if (claimed.isEmpty()) {
                    capacity.release();
                    Thread.sleep(250);
                    continue;
                }
                ProcessingJob job = claimed.get();
                workers.submit(() -> {
                    try {
                        classifyEmailService.process(job);
                    } catch (RuntimeException ex) {
                        LOG.warn("Job {} failed unexpectedly: {}", job.id(), ex.toString(), ex);
                    } finally {
                        capacity.release();
                    }
                });
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException ex) {
                LOG.warn("Dispatcher loop error: {}", ex.toString(), ex);
                capacity.release();
            }
        }
    }

    @Override
    public void close() {
        running.set(false);
        if (loop != null) {
            loop.interrupt();
        }
        workers.close();
    }
}
