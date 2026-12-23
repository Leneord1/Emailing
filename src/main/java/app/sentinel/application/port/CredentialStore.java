package app.sentinel.application.port;

import java.util.Optional;

public interface CredentialStore {
    void save(String key, String secret);

    Optional<String> load(String key);

    void delete(String key);
}
