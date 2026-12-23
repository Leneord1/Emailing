package app.sentinel.infrastructure.mail;

import app.sentinel.application.port.CredentialStore;
import app.sentinel.domain.DomainException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class GmailOAuthService {
    private static final String SCOPE = "https://www.googleapis.com/auth/gmail.readonly";
    private static final String TOKEN_KEY = "gmail-tokens";

    private final Path clientSecretFile;
    private final CredentialStore credentialStore;
    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile String accessToken;
    private volatile Instant accessExpiry = Instant.EPOCH;
    private volatile String accountEmail;

    public GmailOAuthService(Path clientSecretFile, CredentialStore credentialStore) {
        this.clientSecretFile = clientSecretFile;
        this.credentialStore = credentialStore;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
        restore();
    }

    public boolean hasClientSecret() {
        return Files.exists(clientSecretFile);
    }

    public boolean connected() {
        return credentialStore.load(TOKEN_KEY).isPresent();
    }

    public String accountEmail() {
        return accountEmail;
    }

    public synchronized String accessToken() {
        if (accessToken != null && Instant.now().isBefore(accessExpiry.minusSeconds(30))) {
            return accessToken;
        }
        refresh();
        return accessToken;
    }

    public void connectInteractive() {
        ClientSecret secret = loadClientSecret();
        try {
            String verifier = randomUrl(64);
            String challenge = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            int port = server.getAddress().getPort();
            String redirect = "http://127.0.0.1:" + port + "/callback";
            CompletableFuture<String> codeFuture = new CompletableFuture<>();
            server.createContext("/callback", exchange -> {
                String query = exchange.getRequestURI().getQuery();
                String code = queryParam(query, "code");
                String body = code == null ? "Authorization failed. You can close this window."
                        : "Sentinel is connected. You can close this window.";
                exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
                exchange.sendResponseHeaders(200, body.getBytes(StandardCharsets.UTF_8).length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
                if (code != null) {
                    codeFuture.complete(code);
                } else {
                    codeFuture.completeExceptionally(new DomainException("OAuth callback missing code"));
                }
            });
            server.start();
            String authUrl = "https://accounts.google.com/o/oauth2/v2/auth"
                    + "?client_id=" + enc(secret.clientId())
                    + "&redirect_uri=" + enc(redirect)
                    + "&response_type=code"
                    + "&scope=" + enc(SCOPE)
                    + "&access_type=offline"
                    + "&prompt=consent"
                    + "&code_challenge=" + enc(challenge)
                    + "&code_challenge_method=S256";
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(authUrl));
            } else {
                throw new DomainException("Desktop browser support is required for Gmail authorization");
            }
            String code = codeFuture.get(3, TimeUnit.MINUTES);
            server.stop(0);
            exchangeCode(secret, code, redirect, verifier);
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DomainException("Gmail authorization failed", ex);
        }
    }

    public void disconnect() {
        credentialStore.delete(TOKEN_KEY);
        accessToken = null;
        accountEmail = null;
        accessExpiry = Instant.EPOCH;
    }

    private void restore() {
        Optional<String> stored = credentialStore.load(TOKEN_KEY);
        if (stored.isEmpty()) {
            return;
        }
        try {
            JsonNode node = mapper.readTree(stored.get());
            accountEmail = node.path("email").asText(null);
        } catch (Exception ignored) {
        }
    }

    private void refresh() {
        String stored = credentialStore.load(TOKEN_KEY)
                .orElseThrow(() -> new DomainException("Gmail is not connected"));
        try {
            JsonNode node = mapper.readTree(stored);
            String refreshToken = node.path("refresh_token").asText();
            ClientSecret secret = loadClientSecret();
            String body = "client_id=" + enc(secret.clientId())
                    + "&client_secret=" + enc(secret.clientSecret())
                    + "&refresh_token=" + enc(refreshToken)
                    + "&grant_type=refresh_token";
            JsonNode token = postForm("https://oauth2.googleapis.com/token", body);
            this.accessToken = token.path("access_token").asText();
            this.accessExpiry = Instant.now().plusSeconds(token.path("expires_in").asLong(3600));
            if (accountEmail == null) {
                accountEmail = fetchEmail(accessToken);
                persist(refreshToken, accountEmail);
            }
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DomainException("Unable to refresh Gmail access", ex);
        }
    }

    private void exchangeCode(ClientSecret secret, String code, String redirect, String verifier) throws Exception {
        String body = "client_id=" + enc(secret.clientId())
                + "&client_secret=" + enc(secret.clientSecret())
                + "&code=" + enc(code)
                + "&code_verifier=" + enc(verifier)
                + "&redirect_uri=" + enc(redirect)
                + "&grant_type=authorization_code";
        JsonNode token = postForm("https://oauth2.googleapis.com/token", body);
        String refresh = token.path("refresh_token").asText(null);
        if (refresh == null || refresh.isBlank()) {
            throw new DomainException("Google did not return a refresh token");
        }
        this.accessToken = token.path("access_token").asText();
        this.accessExpiry = Instant.now().plusSeconds(token.path("expires_in").asLong(3600));
        this.accountEmail = fetchEmail(accessToken);
        persist(refresh, accountEmail);
    }

    private void persist(String refreshToken, String email) throws Exception {
        credentialStore.save(TOKEN_KEY, mapper.writeValueAsString(mapper.createObjectNode()
                .put("refresh_token", refreshToken)
                .put("email", email)));
    }

    private String fetchEmail(String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://gmail.googleapis.com/gmail/v1/users/me/profile"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new DomainException("Unable to read Gmail profile");
        }
        return mapper.readTree(response.body()).path("emailAddress").asText();
    }

    private JsonNode postForm(String url, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new DomainException("OAuth token request failed");
        }
        return mapper.readTree(response.body());
    }

    private ClientSecret loadClientSecret() {
        if (!Files.exists(clientSecretFile)) {
            throw new DomainException("Place Google desktop client_secret.json in the Sentinel credentials folder");
        }
        try {
            JsonNode root = mapper.readTree(Files.readString(clientSecretFile));
            JsonNode installed = root.has("installed") ? root.get("installed") : root.get("web");
            if (installed == null) {
                throw new DomainException("client_secret.json is missing installed credentials");
            }
            return new ClientSecret(installed.path("client_id").asText(), installed.path("client_secret").asText());
        } catch (IOException ex) {
            throw new DomainException("Unable to read client_secret.json", ex);
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String randomUrl(int bytes) {
        byte[] raw = new byte[bytes];
        new SecureRandom().nextBytes(raw);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    private static String queryParam(String query, String name) {
        if (query == null) {
            return null;
        }
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) {
                return java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private record ClientSecret(String clientId, String clientSecret) {
    }
}
