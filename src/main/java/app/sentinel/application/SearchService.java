package app.sentinel.application;

import app.sentinel.application.port.EmailRepository;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.EmailSummary;

import java.util.List;
import java.util.Optional;

public final class SearchService {
    private final EmailRepository emailRepository;

    public SearchService(EmailRepository emailRepository) {
        this.emailRepository = emailRepository;
    }

    public List<EmailSummary> search(String query, String compartmentId, EmailStatus status) {
        return emailRepository.search(query, compartmentId, status);
    }

    public Optional<Email> find(String emailId) {
        return emailRepository.findById(emailId);
    }
}
