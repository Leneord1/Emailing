package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.CheckpointRepository;
import app.sentinel.domain.SyncCheckpoint;

import java.util.Optional;

public final class JdbcCheckpointRepository implements CheckpointRepository {
    private final Database database;

    public JdbcCheckpointRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(SyncCheckpoint checkpoint) {
        JdbcSupport.execute(database, """
                INSERT INTO sync_checkpoint(account_id, history_id, page_token, last_sync)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(account_id) DO UPDATE SET
                    history_id = excluded.history_id,
                    page_token = excluded.page_token,
                    last_sync = excluded.last_sync
                """, ps -> {
            ps.setString(1, checkpoint.accountId());
            ps.setString(2, checkpoint.historyId());
            ps.setString(3, checkpoint.pageToken());
            ps.setString(4, JdbcSupport.text(checkpoint.lastSync()));
        });
    }

    @Override
    public Optional<SyncCheckpoint> findByAccountId(String accountId) {
        return JdbcSupport.query(database, "SELECT * FROM sync_checkpoint WHERE account_id = ?",
                ps -> ps.setString(1, accountId),
                rs -> rs.next()
                        ? Optional.of(new SyncCheckpoint(
                        rs.getString("account_id"),
                        rs.getString("history_id"),
                        rs.getString("page_token"),
                        JdbcSupport.instant(rs, "last_sync")))
                        : Optional.empty());
    }
}
