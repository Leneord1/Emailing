package app.sentinel.application.port;

import app.sentinel.domain.CacheEntry;

import java.util.Optional;

public interface CacheRepository {
    void save(CacheEntry entry);

    Optional<CacheEntry> find(String cacheKey);

    void deleteByCompartment(String compartmentId);

    void clear();
}
