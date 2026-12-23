package app.sentinel.application.port;

import app.sentinel.domain.ProcessingJob;

import java.time.Instant;
import java.util.Optional;

public interface JobRepository {
    void save(ProcessingJob job);

    void update(ProcessingJob job);

    Optional<ProcessingJob> findById(String id);

    Optional<ProcessingJob> findLive(String emailId, int generation);

    Optional<ProcessingJob> claimNext(Instant now, Instant leaseUntil);
}
