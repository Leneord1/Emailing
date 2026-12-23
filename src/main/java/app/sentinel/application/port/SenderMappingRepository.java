package app.sentinel.application.port;

import app.sentinel.domain.SenderMapping;

import java.util.List;
import java.util.Optional;

public interface SenderMappingRepository {
    void save(SenderMapping mapping);

    Optional<SenderMapping> findBySender(String sender);

    List<SenderMapping> findAll();

    void deleteByCompartment(String compartmentId);
}
