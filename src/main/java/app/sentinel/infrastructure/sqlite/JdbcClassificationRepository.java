package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.ClassificationRepository;
import app.sentinel.domain.Classification;
import app.sentinel.domain.ClassificationMethod;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcClassificationRepository implements ClassificationRepository {
    private final Database database;

    public JdbcClassificationRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Classification classification) {
        JdbcSupport.execute(database, """
                INSERT INTO classification(id, email_id, compartment_id, confidence, method, explanation, generation, active, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, ps -> {
            ps.setString(1, classification.id());
            ps.setString(2, classification.emailId());
            ps.setString(3, classification.compartmentId());
            ps.setDouble(4, classification.confidence());
            ps.setString(5, classification.method().name());
            ps.setString(6, classification.explanation());
            ps.setInt(7, classification.generation());
            ps.setInt(8, classification.active() ? 1 : 0);
            ps.setString(9, JdbcSupport.text(classification.createdAt()));
        });
    }

    @Override
    public void deactivateActive(String emailId) {
        JdbcSupport.execute(database, "UPDATE classification SET active = 0 WHERE email_id = ? AND active = 1",
                ps -> ps.setString(1, emailId));
    }

    @Override
    public Optional<Classification> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM classification WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<Classification> findActiveByEmailId(String emailId) {
        return JdbcSupport.query(database, "SELECT * FROM classification WHERE email_id = ? AND active = 1",
                ps -> ps.setString(1, emailId),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public List<Classification> findHistory(String emailId) {
        return JdbcSupport.query(database, "SELECT * FROM classification WHERE email_id = ? ORDER BY created_at DESC",
                ps -> ps.setString(1, emailId),
                rs -> {
                    List<Classification> history = new ArrayList<>();
                    while (rs.next()) {
                        history.add(map(rs));
                    }
                    return history;
                });
    }

    private Classification map(ResultSet rs) throws SQLException {
        return new Classification(
                rs.getString("id"),
                rs.getString("email_id"),
                rs.getString("compartment_id"),
                rs.getDouble("confidence"),
                ClassificationMethod.valueOf(rs.getString("method")),
                rs.getString("explanation"),
                rs.getInt("generation"),
                rs.getInt("active") == 1,
                JdbcSupport.instant(rs, "created_at"));
    }
}
