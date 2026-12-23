package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.RuleRepository;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcRuleRepository implements RuleRepository {
    private final Database database;

    public JdbcRuleRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Rule rule) {
        JdbcSupport.execute(database, """
                INSERT INTO rule(id, compartment_id, name, field, operator, value, priority, enabled)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, ps -> {
            ps.setString(1, rule.id());
            ps.setString(2, rule.compartmentId());
            ps.setString(3, rule.name());
            ps.setString(4, rule.field().name());
            ps.setString(5, rule.operator().name());
            ps.setString(6, rule.value());
            ps.setInt(7, rule.priority());
            ps.setInt(8, rule.enabled() ? 1 : 0);
        });
    }

    @Override
    public void delete(String id) {
        JdbcSupport.execute(database, "DELETE FROM rule WHERE id = ?", ps -> ps.setString(1, id));
    }

    @Override
    public Optional<Rule> findById(String id) {
        return JdbcSupport.query(database, "SELECT * FROM rule WHERE id = ?",
                ps -> ps.setString(1, id),
                rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public List<Rule> findAll() {
        return list("SELECT * FROM rule ORDER BY priority DESC, name");
    }

    @Override
    public List<Rule> findEnabled() {
        return list("SELECT * FROM rule WHERE enabled = 1 ORDER BY priority DESC, name");
    }

    private List<Rule> list(String sql) {
        return JdbcSupport.query(database, sql, ps -> {
        }, rs -> {
            List<Rule> rules = new ArrayList<>();
            while (rs.next()) {
                rules.add(map(rs));
            }
            return rules;
        });
    }

    private Rule map(ResultSet rs) throws SQLException {
        return new Rule(
                rs.getString("id"),
                rs.getString("compartment_id"),
                rs.getString("name"),
                RuleField.valueOf(rs.getString("field")),
                RuleOperator.valueOf(rs.getString("operator")),
                rs.getString("value"),
                rs.getInt("priority"),
                rs.getInt("enabled") == 1);
    }
}
