package app.sentinel.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AppPaths {
    private final Path root;

    public AppPaths(Path root) {
        this.root = root;
    }

    public static AppPaths defaultPaths() {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path base = localAppData == null || localAppData.isBlank()
                ? Path.of(System.getProperty("user.home"), ".sentinel")
                : Path.of(localAppData, "Sentinel");
        return new AppPaths(base);
    }

    public Path root() {
        return root;
    }

    public Path databaseFile() {
        return root.resolve("sentinel.db");
    }

    public Path credentialsDir() {
        return root.resolve("credentials");
    }

    public Path clientSecretFile() {
        return credentialsDir().resolve("client_secret.json");
    }

    public Path keyFile() {
        return root.resolve("secret.key");
    }

    public void ensure() {
        try {
            Files.createDirectories(root);
            Files.createDirectories(credentialsDir());
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to create application directories", ex);
        }
    }
}
