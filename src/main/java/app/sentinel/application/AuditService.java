package app.sentinel.application;

import app.sentinel.application.port.AuditRepository;
import app.sentinel.application.port.ClockPort;
import app.sentinel.domain.AuditEvent;
import app.sentinel.domain.Ids;

public final class AuditService {
    private final AuditRepository auditRepository;
    private final ClockPort clock;

    public AuditService(AuditRepository auditRepository, ClockPort clock) {
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public void record(String emailId, String eventType, String detail) {
        String safeDetail = detail == null ? "" : detail;
        if (safeDetail.length() > 400) {
            safeDetail = safeDetail.substring(0, 400);
        }
        auditRepository.save(new AuditEvent(Ids.uuid(), emailId, eventType, safeDetail, clock.now()));
    }
}
