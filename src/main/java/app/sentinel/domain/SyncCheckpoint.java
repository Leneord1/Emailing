package app.sentinel.domain;

import java.time.Instant;

public record SyncCheckpoint(
        String accountId,
        String historyId,
        String pageToken,
        Instant lastSync
) {
}
