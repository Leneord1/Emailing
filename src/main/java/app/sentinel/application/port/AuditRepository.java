package app.sentinel.application.port;

import app.sentinel.domain.AuditEvent;

import java.util.List;

public interface AuditRepository {
    void save(AuditEvent event);

    List<AuditEvent> recent(int limit);
}
