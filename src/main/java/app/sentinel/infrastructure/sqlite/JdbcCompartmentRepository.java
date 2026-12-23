package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.CompartmentRepository;
import app.sentinel.domain.Compartment;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcCompartmentRepository implements CompartmentRepository {
    private final Database database;

    public JdbcCompartmentRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Compartment compartment) {
        JdbcSupport.execute(database, "INSERT INTO compartment(id, name, description, created_at) VALUES (?, ?, ?, ?)",
                ps -> {
                    ps.setString(1, compartment.id());
                    ps.setString(2, compartment.name());
                    ps.setString(3, compartment.description());
                    ps.setString(4, JdbcSupport.text(compartment.createdAt()));
                });
    }

    @Override
    public void update(Compartment compartment) {
        JdbcSupport.execute(database, "UPDATE compartment SET name=?, description=? WHERE id=?",
                ps -> {
                    ps.setString(1, compartment.name());
                    ps.setString(2, compartment.description());
                    ps.setString(3, compartment.id());
                });
    }

    @Override
    public void delete(String id) {
        JdbcSupport.execute(database, "DELETE FROM rule WHERE compartment_id = ?", ps -> ps.setString(1, id));
        JdbcSupport.execute(database, "DELETE FROM compartment WHERE id = ?", ps -> ps.setString(1, id));
    }

    @Override
    public Optional<Compartment> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM compartment WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public Optional<Compartment> findByName(String name) {
        return JdbcSupport.query(database, "SELECT * FROM compartment WHERE lower(name) = lower(?)",
                ps -> ps.setString(1, name),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public List<Compartment> findAll() {
        return JdbcSupport.query(database, "SELECT * FROM compartment ORDER BY name",
                ps -> {
                },
                rs -> {
                    List<Compartment> compartments = new ArrayList<>();
                    while (rs.next()) {
                        compartments.add(map(rs));
                    }
                    return compartments;
                });
    }

    private Compartment map(ResultSet rs) throws SQLException {
        return new Compartment(rs.getString("id"), rs.getString("name"), rs.getString("description"),
                JdbcSupport.instant(rs, "created_at"));
    }
}
