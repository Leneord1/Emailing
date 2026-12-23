package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.CacheRepository;
import app.sentinel.domain.CacheEntry;
import app.sentinel.domain.ClassificationMethod;

import java.util.Optional;

public final class JdbcCacheRepository implements CacheRepository {
    private final Database database;

    public JdbcCacheRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(CacheEntry entry) {
        JdbcSupport.execute(database, """
                INSERT INTO classification_cache(cache_key, compartment_id, confidence, method, explanation, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(cache_key) DO UPDATE SET
                    compartment_id = excluded.compartment_id,
                    confidence = excluded.confidence,
                    method = excluded.method,
                    explanation = excluded.explanation,
                    created_at = excluded.created_at
                """, ps -> {
            ps.setString(1, entry.cacheKey());
            ps.setString(2, entry.compartmentId());
            ps.setDouble(3, entry.confidence());
            ps.setString(4, entry.method().name());
            ps.setString(5, entry.explanation());
            ps.setString(6, JdbcSupport.text(entry.createdAt()));
        });
    }

    @Override
    public Optional<CacheEntry> find(String cacheKey) {
        return JdbcSupport.query(database, "SELECT * FROM classification_cache WHERE cache_key = ?",
                ps -> ps.setString(1, cacheKey),
                rs -> rs.next()
                        ? Optional.of(new CacheEntry(
                        rs.getString("cache_key"),
                        rs.getString("compartment_id"),
                        rs.getDouble("confidence"),
                        ClassificationMethod.valueOf(rs.getString("method")),
                        rs.getString("explanation"),
                        JdbcSupport.instant(rs, "created_at")))
                        : Optional.empty());
    }

    @Override
    public void deleteByCompartment(String compartmentId) {
        JdbcSupport.execute(database, "DELETE FROM classification_cache WHERE compartment_id = ?",
                ps -> ps.setString(1, compartmentId));
    }

    @Override
    public void clear() {
        JdbcSupport.execute(database, "DELETE FROM classification_cache", ps -> {
        });
    }
}
