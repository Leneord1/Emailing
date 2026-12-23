package app.sentinel.application.port;

import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.EmailSummary;

import java.util.List;
import java.util.Optional;

public interface EmailRepository {
    void save(Email email);

    void update(Email email);

    Optional<Email> findById(String id);

    Optional<Email> findByProviderId(String accountId, String providerId);

    List<Email> findByStatus(EmailStatus status);

    List<EmailSummary> search(String query, String compartmentId, EmailStatus status);

    long countByStatus(EmailStatus status);
}
