package app.sentinel.infrastructure.sqlite;

import app.sentinel.application.port.SettingsRepository;

import java.util.Optional;

public final class JdbcSettingsRepository implements SettingsRepository {
    private final Database database;

    public JdbcSettingsRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<String> get(String key) {
        return JdbcSupport.query(database, "SELECT value FROM app_setting WHERE key = ?",
                ps -> ps.setString(1, key),
                rs -> rs.next() ? Optional.ofNullable(rs.getString(1)) : Optional.empty());
    }

    @Override
    public void put(String key, String value) {
        JdbcSupport.execute(database, """
                INSERT INTO app_setting(key, value) VALUES (?, ?)
                ON CONFLICT(key) DO UPDATE SET value = excluded.value
                """, ps -> {
            ps.setString(1, key);
            ps.setString(2, value);
        });
    }

    @Override
    public int configVersion() {
        return JdbcSupport.query(database, "SELECT version FROM config_version WHERE id = 1",
                ps -> {
                },
                rs -> rs.next() ? rs.getInt(1) : 1);
    }

    @Override
    public int bumpConfigVersion() {
        JdbcSupport.execute(database, "UPDATE config_version SET version = version + 1 WHERE id = 1", ps -> {
        });
        return configVersion();
    }
}
