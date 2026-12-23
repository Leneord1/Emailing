package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.SenderMappingRepository;
import app.sentinel.domain.SenderMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcSenderMappingRepository implements SenderMappingRepository {
    private final Database database;

    public JdbcSenderMappingRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(SenderMapping mapping) {
        JdbcSupport.execute(database, """
                INSERT INTO sender_mapping(sender, compartment_id, source, updated_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(sender) DO UPDATE SET
                    compartment_id = excluded.compartment_id,
                    source = excluded.source,
                    updated_at = excluded.updated_at
                """, ps -> {
            ps.setString(1, mapping.sender());
            ps.setString(2, mapping.compartmentId());
            ps.setString(3, mapping.source());
            ps.setString(4, JdbcSupport.text(mapping.updatedAt()));
        });
    }

    @Override
    public Optional<SenderMapping> findBySender(String sender) {
        return JdbcSupport.query(database, "SELECT * FROM sender_mapping WHERE sender = ?",
                ps -> ps.setString(1, sender),
                rs -> rs.next()
                        ? Optional.of(new SenderMapping(
                        rs.getString("sender"),
                        rs.getString("compartment_id"),
                        rs.getString("source"),
                        JdbcSupport.instant(rs, "updated_at")))
                        : Optional.empty());
    }

    @Override
    public List<SenderMapping> findAll() {
        return JdbcSupport.query(database, "SELECT * FROM sender_mapping ORDER BY sender",
                ps -> {
                },
                rs -> {
                    List<SenderMapping> mappings = new ArrayList<>();
                    while (rs.next()) {
                        mappings.add(new SenderMapping(
                                rs.getString("sender"),
                                rs.getString("compartment_id"),
                                rs.getString("source"),
                                JdbcSupport.instant(rs, "updated_at")));
                    }
                    return mappings;
                });
    }

    @Override
    public void deleteByCompartment(String compartmentId) {
        JdbcSupport.execute(database, "DELETE FROM sender_mapping WHERE compartment_id = ?",
                ps -> ps.setString(1, compartmentId));
    }
}
