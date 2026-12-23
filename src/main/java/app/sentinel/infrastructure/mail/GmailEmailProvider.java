package app.sentinel.infrastructure.mail;

import app.sentinel.application.HtmlSanitizer;
import app.sentinel.application.TransientProcessingException;
import app.sentinel.application.port.EmailProvider;
import app.sentinel.domain.DomainException;
import app.sentinel.domain.EmailPage;
import app.sentinel.domain.RawEmail;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class GmailEmailProvider implements EmailProvider {
    private final GmailOAuthService oauth;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public GmailEmailProvider(GmailOAuthService oauth) {
        this.oauth = oauth;
    }

    @Override
    public String providerName() {
        return "gmail";
    }

    @Override
    public String accountEmail() {
        return oauth.accountEmail();
    }

    @Override
    public boolean connected() {
        return oauth.connected();
    }

    @Override
    public EmailPage fetch(String historyId, String pageToken, int maxResults) {
        try {
            if (historyId != null && !historyId.isBlank()) {
                return fetchHistory(historyId, pageToken, maxResults);
            }
            return fetchList(pageToken, maxResults);
        } catch (TransientProcessingException | DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new TransientProcessingException("Gmail request failed", ex);
        }
    }

    private EmailPage fetchHistory(String historyId, String pageToken, int maxResults) throws Exception {
        String url = "https://gmail.googleapis.com/gmail/v1/users/me/history?startHistoryId="
                + enc(historyId) + "&historyTypes=messageAdded&maxResults=" + maxResults;
        if (pageToken != null && !pageToken.isBlank()) {
            url += "&pageToken=" + enc(pageToken);
        }
        HttpResponse<String> response = get(url);
        if (response.statusCode() == 404) {
            return new EmailPage(List.of(), null, historyId, true);
        }
        requireOk(response);
        JsonNode root = mapper.readTree(response.body());
        List<RawEmail> emails = new ArrayList<>();
        for (JsonNode history : root.path("history")) {
            for (JsonNode added : history.path("messagesAdded")) {
                String id = added.path("message").path("id").asText();
                if (!id.isBlank()) {
                    emails.add(fetchMessage(id, root.path("historyId").asText(historyId)));
                }
            }
        }
        String next = textOrNull(root, "nextPageToken");
        return new EmailPage(emails, next, root.path("historyId").asText(historyId), false);
    }

    private EmailPage fetchList(String pageToken, int maxResults) throws Exception {
        StringBuilder url = new StringBuilder("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=")
                .append(maxResults);
        if (pageToken != null && !pageToken.isBlank()) {
            url.append("&pageToken=").append(enc(pageToken));
        }
        HttpResponse<String> response = get(url.toString());
        requireOk(response);
        JsonNode root = mapper.readTree(response.body());
        String profileHistory = profileHistoryId();
        List<RawEmail> emails = new ArrayList<>();
        for (JsonNode message : root.path("messages")) {
            emails.add(fetchMessage(message.path("id").asText(), profileHistory));
        }
        return new EmailPage(emails, textOrNull(root, "nextPageToken"), profileHistory, false);
    }

    private RawEmail fetchMessage(String id, String historyId) throws Exception {
        HttpResponse<String> response = get("https://gmail.googleapis.com/gmail/v1/users/me/messages/" + enc(id) + "?format=full");
        requireOk(response);
        JsonNode root = mapper.readTree(response.body());
        JsonNode headers = root.path("payload").path("headers");
        String sender = header(headers, "From");
        String recipients = header(headers, "To");
        String subject = header(headers, "Subject");
        String body = extractBody(root.path("payload"));
        Instant received = Instant.ofEpochMilli(root.path("internalDate").asLong(0));
        return new RawEmail(id, root.path("threadId").asText(), sender, recipients, subject, body, received, historyId);
    }

    private String profileHistoryId() throws Exception {
        HttpResponse<String> response = get("https://gmail.googleapis.com/gmail/v1/users/me/profile");
        requireOk(response);
        return mapper.readTree(response.body()).path("historyId").asText();
    }

    private String extractBody(JsonNode payload) {
        String plain = findPart(payload, "text/plain");
        if (plain != null) {
            return plain;
        }
        String html = findPart(payload, "text/html");
        return HtmlSanitizer.toPlainText(html == null ? "" : html);
    }

    private String findPart(JsonNode payload, String mime) {
        if (mime.equalsIgnoreCase(payload.path("mimeType").asText()) && payload.path("body").has("data")) {
            return decode(payload.path("body").path("data").asText());
        }
        for (JsonNode part : payload.path("parts")) {
            String found = findPart(part, mime);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private String decode(String data) {
        if (data == null || data.isBlank()) {
            return "";
        }
        return new String(Base64.getUrlDecoder().decode(data), StandardCharsets.UTF_8);
    }

    private String header(JsonNode headers, String name) {
        for (JsonNode header : headers) {
            if (name.equalsIgnoreCase(header.path("name").asText())) {
                return header.path("value").asText("");
            }
        }
        return "";
    }

    private HttpResponse<String> get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Authorization", "Bearer " + oauth.accessToken())
                .GET()
                .timeout(Duration.ofSeconds(30))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 429 || response.statusCode() >= 500) {
            throw new TransientProcessingException("Gmail temporary error " + response.statusCode());
        }
        if (response.statusCode() == 401) {
            throw new DomainException("Gmail authentication expired; reconnect the account");
        }
        return response;
    }

    private void requireOk(HttpResponse<String> response) {
        if (response.statusCode() >= 400) {
            throw new DomainException("Gmail request failed with status " + response.statusCode());
        }
    }

    private String textOrNull(JsonNode node, String field) {
        String value = node.path(field).asText(null);
        return value == null || value.isBlank() ? null : value;
    }

    private String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
