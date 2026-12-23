package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.JobRepository;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.JobStatus;
import app.sentinel.domain.ProcessingJob;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

public final class JdbcJobRepository implements JobRepository {
    private final Database database;

    public JdbcJobRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(ProcessingJob job) {
        JdbcSupport.execute(database, """
                INSERT INTO processing_job(id, email_id, generation, status, retry_count, next_attempt, lease_until, last_error, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, ps -> bind(ps, job));
    }

    @Override
    public void update(ProcessingJob job) {
        JdbcSupport.execute(database, """
                UPDATE processing_job SET status=?, retry_count=?, next_attempt=?, lease_until=?, last_error=? WHERE id=?
                """, ps -> {
            ps.setString(1, job.status().name());
            ps.setInt(2, job.retryCount());
            ps.setString(3, JdbcSupport.text(job.nextAttempt()));
            ps.setString(4, JdbcSupport.text(job.leaseUntil()));
            ps.setString(5, job.lastError());
            ps.setString(6, job.id());
        });
    }

    @Override
    public Optional<ProcessingJob> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM processing_job WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<ProcessingJob> findLive(String emailId, int generation) {
        return JdbcSupport.query(database, """
                SELECT * FROM processing_job
                WHERE email_id = ? AND generation = ? AND status IN ('QUEUED', 'CLASSIFYING', 'RETRY_PENDING')
                """, ps -> {
            ps.setString(1, emailId);
            ps.setInt(2, generation);
        }, rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<ProcessingJob> claimNext(Instant now, Instant leaseUntil) {
        Connection connection = database.connection();
        try {
            String select = """
                    SELECT id FROM processing_job
                    WHERE (
                        (status IN ('QUEUED', 'RETRY_PENDING') AND (next_attempt IS NULL OR next_attempt <= ?))
                        OR (status = 'CLASSIFYING' AND lease_until IS NOT NULL AND lease_until < ?)
                    )
                    ORDER BY created_at
                    LIMIT 1
                    """;
            String id;
            try (PreparedStatement statement = connection.prepareStatement(select)) {
                statement.setString(1, JdbcSupport.text(now));
                statement.setString(2, JdbcSupport.text(now));
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    id = rs.getString(1);
                }
            }
            try (PreparedStatement update = connection.prepareStatement("""
                    UPDATE processing_job
                    SET status = 'CLASSIFYING', lease_until = ?
                    WHERE id = ? AND (
                        status IN ('QUEUED', 'RETRY_PENDING')
                        OR (status = 'CLASSIFYING' AND lease_until IS NOT NULL AND lease_until < ?)
                    )
                    """)) {
                update.setString(1, JdbcSupport.text(leaseUntil));
                update.setString(2, id);
                update.setString(3, JdbcSupport.text(now));
                if (update.executeUpdate() != 1) {
                    return Optional.empty();
                }
            }
            return findById(id);
        } catch (SQLException ex) {
            throw new DomainException("Failed to claim job", ex);
        } finally {
            database.release(connection);
        }
    }

    private void bind(PreparedStatement ps, ProcessingJob job) throws SQLException {
        ps.setString(1, job.id());
        ps.setString(2, job.emailId());
        ps.setInt(3, job.generation());
        ps.setString(4, job.status().name());
        ps.setInt(5, job.retryCount());
        ps.setString(6, JdbcSupport.text(job.nextAttempt()));
        ps.setString(7, JdbcSupport.text(job.leaseUntil()));
        ps.setString(8, job.lastError());
        ps.setString(9, JdbcSupport.text(job.createdAt()));
    }

    private ProcessingJob map(ResultSet rs) throws SQLException {
        return new ProcessingJob(
                rs.getString("id"),
                rs.getString("email_id"),
                rs.getInt("generation"),
                JobStatus.valueOf(rs.getString("status")),
                rs.getInt("retry_count"),
                JdbcSupport.instant(rs, "next_attempt"),
                JdbcSupport.instant(rs, "lease_until"),
                rs.getString("last_error"),
                JdbcSupport.instant(rs, "created_at"));
    }
}
