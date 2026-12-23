package app.sentinel.infrastructure.sqlite;

import app.sentinel.domain.DomainException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

public final class JdbcSupport {
    private JdbcSupport() {
    }

    public static Instant instant(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }

    public static String text(Instant instant) {
        return instant == null ? null : instant.toString();
    }

    public static void execute(Database database, String sql, SqlBinder binder) {
        Connection connection = database.connection();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new DomainException("Database write failed", ex);
        } finally {
            database.release(connection);
        }
    }

    public static <T> T query(Database database, String sql, SqlBinder binder, SqlMapper<T> mapper) {
        Connection connection = database.connection();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rs = statement.executeQuery()) {
                return mapper.map(rs);
            }
        } catch (SQLException ex) {
            throw new DomainException("Database read failed", ex);
        } finally {
            database.release(connection);
        }
    }

    @FunctionalInterface
    public interface SqlBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }
}
