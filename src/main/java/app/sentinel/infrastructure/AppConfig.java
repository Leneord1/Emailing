package app.sentinel.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {
    private final Properties properties = new Properties();

    public AppConfig() {
        try (InputStream in = AppConfig.class.getResourceAsStream("/sentinel-defaults.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to load default configuration", ex);
        }
    }

    public int pageSize() {
        return integer("sync.page-size", 50);
    }

    public int maxPages() {
        return integer("sync.max-pages", 10);
    }

    public int workerCount() {
        return integer("jobs.workers", 4);
    }

    public int maxRetries() {
        return integer("jobs.max-retries", 5);
    }

    public int leaseSeconds() {
        return integer("jobs.lease-seconds", 120);
    }

    public double confidenceThreshold() {
        return decimal("classification.confidence-threshold", 0.75);
    }

    public boolean embeddingsEnabled() {
        return Boolean.parseBoolean(properties.getProperty("classification.embeddings-enabled", "false"));
    }

    public String aiBaseUrl() {
        return properties.getProperty("ai.base-url", "https://api.openai.com/v1");
    }

    public String aiModel() {
        return properties.getProperty("ai.model", "gpt-4o-mini");
    }

    private int integer(String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private double decimal(String key, double fallback) {
        try {
            return Double.parseDouble(properties.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
