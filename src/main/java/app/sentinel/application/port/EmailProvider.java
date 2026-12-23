package app.sentinel.application.port;

import app.sentinel.domain.EmailPage;

public interface EmailProvider {
    String providerName();

    String accountEmail();

    boolean connected();

    EmailPage fetch(String historyId, String pageToken, int maxResults);
}
