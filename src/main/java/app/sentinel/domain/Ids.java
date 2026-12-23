package app.sentinel.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

public final class Ids {
    private Ids() {
    }

    public static String uuid() {
        return UUID.randomUUID().toString();
    }

    public static String contentHash(String sender, String subject, String body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String payload = nullToEmpty(sender) + "\n" + nullToEmpty(subject) + "\n" + nullToEmpty(body);
            return HexFormat.of().formatHex(digest.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new DomainException("SHA-256 unavailable", ex);
        }
    }

    public static String cacheKey(String contentHash, int configVersion, String modelId) {
        return contentHash + ":" + configVersion + ":" + modelId;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
