package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.EmailRepository;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.EmailSummary;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcEmailRepository implements EmailRepository {
    private final Database database;

    public JdbcEmailRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Email email) {
        JdbcSupport.execute(database, """
                INSERT INTO email(id, account_id, provider_id, thread_id, sender, recipients, subject, body,
                    received_at, content_hash, status, classification_generation)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, ps -> bind(ps, email));
    }

    @Override
    public void update(Email email) {
        JdbcSupport.execute(database, """
                UPDATE email SET thread_id=?, sender=?, recipients=?, subject=?, body=?, received_at=?,
                    content_hash=?, status=?, classification_generation=? WHERE id=?
                """, ps -> {
            ps.setString(1, email.threadId());
            ps.setString(2, email.sender());
            ps.setString(3, email.recipients());
            ps.setString(4, email.subject());
            ps.setString(5, email.body());
            ps.setString(6, JdbcSupport.text(email.receivedAt()));
            ps.setString(7, email.contentHash());
            ps.setString(8, email.status().name());
            ps.setInt(9, email.classificationGeneration());
            ps.setString(10, email.id());
        });
    }

    @Override
    public Optional<Email> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM email WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<Email> findByProviderId(String accountId, String providerId) {
        return JdbcSupport.query(database, "SELECT * FROM email WHERE account_id = ? AND provider_id = ?",
                ps -> {
                    ps.setString(1, accountId);
                    ps.setString(2, providerId);
                },
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public List<Email> findByStatus(EmailStatus status) {
        return JdbcSupport.query(database, "SELECT * FROM email WHERE status = ? ORDER BY received_at DESC",
                ps -> ps.setString(1, status.name()),
                rs -> {
                    List<Email> emails = new ArrayList<>();
                    while (rs.next()) {
                        emails.add(map(rs));
                    }
                    return emails;
                });
    }

    @Override
    public List<EmailSummary> search(String query, String compartmentId, EmailStatus status) {
        StringBuilder sql = new StringBuilder("""
                SELECT e.id, e.sender, e.subject, e.received_at, e.status,
                       c.name AS compartment_name, cl.confidence, cl.method, cl.id AS classification_id
                FROM email e
                LEFT JOIN classification cl ON cl.email_id = e.id AND cl.active = 1
                LEFT JOIN compartment c ON c.id = cl.compartment_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            sql.append(" AND (e.subject LIKE ? OR e.sender LIKE ? OR e.body LIKE ?)");
            String like = "%" + query.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (compartmentId != null && !compartmentId.isBlank()) {
            sql.append(" AND cl.compartment_id = ?");
            params.add(compartmentId);
        }
        if (status != null) {
            sql.append(" AND e.status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY e.received_at DESC");
        return JdbcSupport.query(database, sql.toString(), ps -> {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
        }, rs -> {
            List<EmailSummary> rows = new ArrayList<>();
            while (rs.next()) {
                Double confidence = rs.getObject("confidence") == null ? null : rs.getDouble("confidence");
                rows.add(new EmailSummary(
                        rs.getString("id"),
                        rs.getString("sender"),
                        rs.getString("subject"),
                        JdbcSupport.instant(rs, "received_at"),
                        EmailStatus.valueOf(rs.getString("status")),
                        rs.getString("compartment_name"),
                        confidence,
                        rs.getString("method"),
                        rs.getString("classification_id")));
            }
            return rows;
        });
    }

    @Override
    public long countByStatus(EmailStatus status) {
        return JdbcSupport.query(database, "SELECT COUNT(*) FROM email WHERE status = ?",
                ps -> ps.setString(1, status.name()),
                rs -> rs.next() ? rs.getLong(1) : 0L);
    }

    private void bind(java.sql.PreparedStatement ps, Email email) throws SQLException {
        ps.setString(1, email.id());
        ps.setString(2, email.accountId());
        ps.setString(3, email.providerId());
        ps.setString(4, email.threadId());
        ps.setString(5, email.sender());
        ps.setString(6, email.recipients());
        ps.setString(7, email.subject());
        ps.setString(8, email.body());
        ps.setString(9, JdbcSupport.text(email.receivedAt()));
        ps.setString(10, email.contentHash());
        ps.setString(11, email.status().name());
        ps.setInt(12, email.classificationGeneration());
    }

    private Email map(ResultSet rs) throws SQLException {
        return new Email(
                rs.getString("id"),
                rs.getString("account_id"),
                rs.getString("provider_id"),
                rs.getString("thread_id"),
                rs.getString("sender"),
                rs.getString("recipients"),
                rs.getString("subject"),
                rs.getString("body"),
                JdbcSupport.instant(rs, "received_at"),
                rs.getString("content_hash"),
                EmailStatus.valueOf(rs.getString("status")),
                rs.getInt("classification_generation"));
    }
}
