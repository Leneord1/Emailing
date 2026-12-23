package app.sentinel.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlSanitizerTest {
    @Test
    void stripsActiveHtmlAndKeepsText() {
        String html = "<html><body><script>alert(1)</script><p>Hello <b>world</b></p><img src='http://evil'></body></html>";
        String text = HtmlSanitizer.toPlainText(html);
        assertTrue(text.contains("Hello"));
        assertTrue(text.contains("world"));
        assertFalse(text.toLowerCase().contains("script"));
        assertFalse(text.contains("<"));
    }

    @Test
    void redactsSensitiveValues() {
        String redacted = SensitiveDataRedactor.redact("Contact me@example.com or 415-555-0100 card 4111 1111 1111 1111");
        assertTrue(redacted.contains("[redacted-email]"));
        assertTrue(redacted.contains("[redacted-phone]"));
        assertTrue(redacted.contains("[redacted-number]"));
    }
}
