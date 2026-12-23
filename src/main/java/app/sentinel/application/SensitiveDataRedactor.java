package app.sentinel.application;

import java.util.regex.Pattern;

public final class SensitiveDataRedactor {
    private static final Pattern EMAIL = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE = Pattern.compile("\\b(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{3}\\)?[\\s.-]?)\\d{3}[\\s.-]?\\d{4}\\b");
    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]*?){13,19}\\b");

    private SensitiveDataRedactor() {
    }

    public static String redact(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String redacted = EMAIL.matcher(value).replaceAll("[redacted-email]");
        redacted = PHONE.matcher(redacted).replaceAll("[redacted-phone]");
        redacted = CARD.matcher(redacted).replaceAll("[redacted-number]");
        return redacted;
    }
}
