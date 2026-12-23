package app.sentinel.presentation;

import app.sentinel.application.event.AppEvent;
import app.sentinel.composition.CompositionRoot;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.Email;
import app.sentinel.domain.EmailStatus;
import app.sentinel.domain.EmailSummary;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainViewModel {
    private final CompositionRoot root;
    private final ExecutorService background = Executors.newVirtualThreadPerTaskExecutor();
    private final ObservableList<EmailSummary> emails = FXCollections.observableArrayList();
    private final ObservableList<EmailSummary> reviewQueue = FXCollections.observableArrayList();
    private final ObservableList<Compartment> compartments = FXCollections.observableArrayList();
    private final ObservableList<Rule> rules = FXCollections.observableArrayList();
    private final StringProperty status = new SimpleStringProperty("Ready");
    private final StringProperty query = new SimpleStringProperty("");
    private final ObjectProperty<EmailSummary> selected = new SimpleObjectProperty<>();
    private final StringProperty detail = new SimpleStringProperty("Select an email");

    public MainViewModel(CompositionRoot root) {
        this.root = root;
        root.events.subscribe(this::onEvent);
        refreshAll();
    }

    public ObservableList<EmailSummary> emails() {
        return emails;
    }

    public ObservableList<EmailSummary> reviewQueue() {
        return reviewQueue;
    }

    public ObservableList<Compartment> compartments() {
        return compartments;
    }

    public ObservableList<Rule> rules() {
        return rules;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty queryProperty() {
        return query;
    }

    public ObjectProperty<EmailSummary> selectedProperty() {
        return selected;
    }

    public StringProperty detailProperty() {
        return detail;
    }

    public String providerLabel() {
        return root.emailProvider.providerName() + " · " + root.emailProvider.accountEmail();
    }

    public void synchronize() {
        status.set("Synchronizing…");
        background.submit(() -> {
            try {
                var result = root.sync.synchronize();
                Platform.runLater(() -> {
                    status.set("Synchronized " + result.ingested() + " new, " + result.skipped() + " unchanged");
                    refreshAll();
                });
            } catch (RuntimeException ex) {
                Platform.runLater(() -> status.set("Sync failed: " + safeMessage(ex)));
            }
        });
    }

    public void refreshAll() {
        List<EmailSummary> all = root.search.search(query.get(), null, null);
        List<EmailSummary> review = root.search.search(null, null, EmailStatus.REVIEW_REQUIRED);
        List<Compartment> compartmentList = root.compartmentService.list();
        List<Rule> ruleList = root.compartmentService.rules();
        emails.setAll(all);
        reviewQueue.setAll(review);
        compartments.setAll(compartmentList);
        rules.setAll(ruleList);
        EmailSummary current = selected.get();
        if (current != null) {
            showDetail(current.emailId());
        }
    }

    public void showDetail(String emailId) {
        root.search.find(emailId).ifPresent(email -> detail.set(format(email)));
    }

    public void approve(String emailId) {
        runAction(() -> root.review.approve(emailId), "Classification approved");
    }

    public void correct(String emailId, String compartmentId, boolean createRule) {
        runAction(() -> root.review.correct(emailId, compartmentId, createRule), "Classification corrected");
    }

    public void reclassify(String emailId) {
        runAction(() -> root.reclassify.reclassify(emailId), "Reclassification queued");
    }

    public void createCompartment(String name, String description) {
        runAction(() -> root.compartmentService.create(name, description), "Compartment created");
    }

    public void addRule(String compartmentId, String name, RuleField field, RuleOperator operator, String value, int priority) {
        runAction(() -> root.compartmentService.addRule(compartmentId, name, field, operator, value, priority), "Rule saved");
    }

    public void connectGmail() {
        status.set("Waiting for Gmail authorization…");
        background.submit(() -> {
            try {
                root.gmailOAuth.connectInteractive();
                Platform.runLater(() -> status.set("Gmail connected as " + root.gmailOAuth.accountEmail()));
            } catch (RuntimeException ex) {
                Platform.runLater(() -> status.set("Gmail connect failed: " + safeMessage(ex)));
            }
        });
    }

    public void saveAiSettings(boolean consent, boolean redact, String apiKey, String baseUrl, String model) {
        root.settings.put("ai.external-consent", Boolean.toString(consent));
        root.settings.put("ai.redact", Boolean.toString(redact));
        if (baseUrl != null && !baseUrl.isBlank()) {
            root.settings.put("ai.base-url", baseUrl.trim());
        }
        if (model != null && !model.isBlank()) {
            root.settings.put("ai.model", model.trim());
        }
        if (apiKey != null && !apiKey.isBlank()) {
            root.credentials.save("ai-api-key", apiKey.trim());
        }
        status.set("AI settings saved");
    }

    public boolean consentEnabled() {
        return Boolean.parseBoolean(root.settings.get("ai.external-consent").orElse("false"));
    }

    public boolean redactEnabled() {
        return Boolean.parseBoolean(root.settings.get("ai.redact").orElse("true"));
    }

    public String aiBaseUrl() {
        return root.settings.get("ai.base-url").orElse(root.config.aiBaseUrl());
    }

    public String aiModel() {
        return root.settings.get("ai.model").orElse(root.config.aiModel());
    }

    public List<app.sentinel.domain.AuditEvent> recentAudit() {
        return root.audits.recent(100);
    }

    public long reviewCount() {
        return root.emails.countByStatus(EmailStatus.REVIEW_REQUIRED);
    }

    private void runAction(Runnable action, String success) {
        background.submit(() -> {
            try {
                action.run();
                Platform.runLater(() -> {
                    status.set(success);
                    refreshAll();
                });
            } catch (RuntimeException ex) {
                Platform.runLater(() -> status.set(safeMessage(ex)));
            }
        });
    }

    private void onEvent(AppEvent event) {
        Platform.runLater(() -> {
            if (event.message() != null) {
                status.set(event.message());
            }
            refreshAll();
        });
    }

    private String format(Email email) {
        var classification = root.classifications.findActiveByEmailId(email.id());
        StringBuilder builder = new StringBuilder();
        builder.append("From: ").append(email.sender()).append('\n');
        builder.append("To: ").append(email.recipients()).append('\n');
        builder.append("Subject: ").append(email.subject()).append('\n');
        builder.append("Received: ").append(email.receivedAt()).append('\n');
        builder.append("Status: ").append(email.status()).append('\n');
        classification.ifPresent(value -> {
            String name = root.compartments.findById(value.compartmentId()).map(Compartment::name).orElse(value.compartmentId());
            builder.append("Compartment: ").append(name).append('\n');
            builder.append("Method: ").append(value.method()).append("  Confidence: ")
                    .append(String.format("%.2f", value.confidence())).append('\n');
            builder.append("Explanation: ").append(value.explanation()).append('\n');
        });
        builder.append('\n').append(email.body());
        return builder.toString();
    }

    private String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "Operation failed" : message;
    }
}
