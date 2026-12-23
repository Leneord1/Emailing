package app.sentinel.application.port;

import app.sentinel.domain.SyncCheckpoint;

import java.util.Optional;

public interface CheckpointRepository {
    void save(SyncCheckpoint checkpoint);

    Optional<SyncCheckpoint> findByAccountId(String accountId);
}
