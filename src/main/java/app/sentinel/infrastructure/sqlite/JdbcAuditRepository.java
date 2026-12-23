package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.AuditRepository;
import app.sentinel.domain.AuditEvent;

import java.util.ArrayList;
import java.util.List;

public final class JdbcAuditRepository implements AuditRepository {
    private final Database database;

    public JdbcAuditRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(AuditEvent event) {
        JdbcSupport.execute(database, """
                INSERT INTO audit_event(id, email_id, event_type, detail, timestamp)
                VALUES (?, ?, ?, ?, ?)
                """, ps -> {
            ps.setString(1, event.id());
            ps.setString(2, event.emailId());
            ps.setString(3, event.eventType());
            ps.setString(4, event.detail());
            ps.setString(5, JdbcSupport.text(event.timestamp()));
        });
    }

    @Override
    public List<AuditEvent> recent(int limit) {
        return JdbcSupport.query(database, "SELECT * FROM audit_event ORDER BY timestamp DESC LIMIT ?",
                ps -> ps.setInt(1, limit),
                rs -> {
                    List<AuditEvent> events = new ArrayList<>();
                    while (rs.next()) {
                        events.add(new AuditEvent(
                                rs.getString("id"),
                                rs.getString("email_id"),
                                rs.getString("event_type"),
                                rs.getString("detail"),
                                JdbcSupport.instant(rs, "timestamp")));
                    }
                    return events;
                });
    }
}
