package app.sentinel.application.port;

import app.sentinel.domain.Classification;

import java.util.List;
import java.util.Optional;

public interface ClassificationRepository {
    void save(Classification classification);

    void deactivateActive(String emailId);

    Optional<Classification> findById(String id);

    Optional<Classification> findActiveByEmailId(String emailId);

    List<Classification> findHistory(String emailId);
}
