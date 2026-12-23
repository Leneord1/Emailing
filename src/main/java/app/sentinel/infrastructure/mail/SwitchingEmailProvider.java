package app.sentinel.infrastructure.mail;

import app.sentinel.application.port.EmailProvider;
import app.sentinel.domain.EmailPage;

public final class SwitchingEmailProvider implements EmailProvider {
    private final GmailEmailProvider gmail;
    private final DemoEmailProvider demo;

    public SwitchingEmailProvider(GmailEmailProvider gmail, DemoEmailProvider demo) {
        this.gmail = gmail;
        this.demo = demo;
    }

    private EmailProvider active() {
        return gmail.connected() ? gmail : demo;
    }

    @Override
    public String providerName() {
        return active().providerName();
    }

    @Override
    public String accountEmail() {
        return active().accountEmail();
    }

    @Override
    public boolean connected() {
        return active().connected();
    }

    @Override
    public EmailPage fetch(String historyId, String pageToken, int maxResults) {
        return active().fetch(historyId, pageToken, maxResults);
    }
}
