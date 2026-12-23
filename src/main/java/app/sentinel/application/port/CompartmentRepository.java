package app.sentinel.application.port;

import app.sentinel.domain.Compartment;

import java.util.List;
import java.util.Optional;

public interface CompartmentRepository {
    void save(Compartment compartment);

    void update(Compartment compartment);

    void delete(String id);

    Optional<Compartment> findById(String id);

    Optional<Compartment> findByName(String name);

    List<Compartment> findAll();
}
