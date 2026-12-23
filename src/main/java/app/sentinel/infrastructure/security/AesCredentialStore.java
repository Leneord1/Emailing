package app.sentinel.infrastructure.security;

import app.sentinel.application.port.CredentialStore;
import app.sentinel.domain.DomainException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

public final class AesCredentialStore implements CredentialStore {
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;

    private final Path directory;
    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public AesCredentialStore(Path directory, Path keyFile) {
        this.directory = directory;
        this.key = loadOrCreateKey(keyFile);
        try {
            Files.createDirectories(directory);
        } catch (IOException ex) {
            throw new DomainException("Unable to create credential directory", ex);
        }
    }

    @Override
    public void save(String keyName, String secret) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] packed = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, packed, 0, iv.length);
            System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
            Files.writeString(file(keyName), Base64.getEncoder().encodeToString(packed));
        } catch (Exception ex) {
            throw new DomainException("Unable to store credential", ex);
        }
    }

    @Override
    public Optional<String> load(String keyName) {
        Path path = file(keyName);
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            byte[] packed = Base64.getDecoder().decode(Files.readString(path));
            byte[] iv = new byte[IV_BYTES];
            byte[] encrypted = new byte[packed.length - IV_BYTES];
            System.arraycopy(packed, 0, iv, 0, IV_BYTES);
            System.arraycopy(packed, IV_BYTES, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return Optional.of(new String(cipher.doFinal(encrypted), java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new DomainException("Unable to read credential", ex);
        }
    }

    @Override
    public void delete(String keyName) {
        try {
            Files.deleteIfExists(file(keyName));
        } catch (IOException ex) {
            throw new DomainException("Unable to delete credential", ex);
        }
    }

    private Path file(String keyName) {
        return directory.resolve(keyName.replaceAll("[^a-zA-Z0-9._-]", "_") + ".cred");
    }

    private SecretKey loadOrCreateKey(Path keyFile) {
        try {
            if (Files.exists(keyFile)) {
                byte[] raw = Base64.getDecoder().decode(Files.readString(keyFile).trim());
                return new SecretKeySpec(raw, "AES");
            }
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(256);
            SecretKey generated = generator.generateKey();
            Files.createDirectories(keyFile.getParent());
            Files.writeString(keyFile, Base64.getEncoder().encodeToString(generated.getEncoded()));
            restrict(keyFile);
            return generated;
        } catch (Exception ex) {
            throw new DomainException("Unable to initialize credential key", ex);
        }
    }

    private void restrict(Path keyFile) {
        try {
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                String user = System.getProperty("user.name");
                new ProcessBuilder("icacls", keyFile.toAbsolutePath().toString(), "/inheritance:r", "/grant:r", user + ":F")
                        .start()
                        .waitFor();
            }
        } catch (Exception ignored) {
        }
    }
}
