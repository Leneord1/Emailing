package app.sentinel.application.port;

import java.util.Optional;

public interface SettingsRepository {
    Optional<String> get(String key);

    void put(String key, String value);

    int configVersion();

    int bumpConfigVersion();
}
