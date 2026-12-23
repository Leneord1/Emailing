package app.sentinel.infrastructure.sqlite;

import org.flywaydb.core.Flyway;

import java.nio.file.Path;

public final class DatabaseMigrator {
    private DatabaseMigrator() {
    }

    public static void migrate(Path databaseFile) {
        Flyway.configure()
                .dataSource("jdbc:sqlite:" + databaseFile.toAbsolutePath(), null, null)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }
}
