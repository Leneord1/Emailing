package app.sentinel.application.port;

import app.sentinel.domain.Rule;

import java.util.List;
import java.util.Optional;

public interface RuleRepository {
    void save(Rule rule);

    void delete(String id);

    Optional<Rule> findById(String id);

    List<Rule> findAll();

    List<Rule> findEnabled();
}
