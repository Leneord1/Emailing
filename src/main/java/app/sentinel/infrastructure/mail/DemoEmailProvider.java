package app.sentinel.infrastructure.mail;

import app.sentinel.application.port.EmailProvider;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.EmailPage;
import app.sentinel.domain.RawEmail;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class DemoEmailProvider implements EmailProvider {
    private final String accountEmail;
    private final String historyId;
    private final List<RawEmail> messages;

    public DemoEmailProvider() {
        this(DemoEmailProvider.class.getResourceAsStream("/demo/mailbox.json"));
    }

    public DemoEmailProvider(InputStream inputStream) {
        if (inputStream == null) {
            throw new DomainException("Demo mailbox resource is missing");
        }
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(inputStream);
            this.accountEmail = root.path("accountEmail").asText("demo@localhost");
            this.historyId = root.path("historyId").asText("1");
            this.messages = new ArrayList<>();
            for (JsonNode node : root.path("messages")) {
                messages.add(new RawEmail(
                        node.path("providerId").asText(),
                        node.path("threadId").asText(),
                        node.path("sender").asText(),
                        node.path("recipients").asText(),
                        node.path("subject").asText(),
                        node.path("body").asText(),
                        Instant.parse(node.path("receivedAt").asText()),
                        historyId));
            }
        } catch (Exception ex) {
            throw new DomainException("Unable to load demo mailbox", ex);
        }
    }

    @Override
    public String providerName() {
        return "demo";
    }

    @Override
    public String accountEmail() {
        return accountEmail;
    }

    @Override
    public boolean connected() {
        return true;
    }

    @Override
    public EmailPage fetch(String historyId, String pageToken, int maxResults) {
        int start = 0;
        if (pageToken != null && !pageToken.isBlank()) {
            start = Integer.parseInt(pageToken);
        }
        int end = Math.min(messages.size(), start + Math.max(1, maxResults));
        List<RawEmail> page = messages.subList(start, end);
        String next = end < messages.size() ? String.valueOf(end) : null;
        return new EmailPage(List.copyOf(page), next, this.historyId, false);
    }
}
