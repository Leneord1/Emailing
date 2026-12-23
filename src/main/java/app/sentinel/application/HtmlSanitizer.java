package app.sentinel.application;

import java.util.regex.Pattern;

public final class HtmlSanitizer {
    private static final Pattern SCRIPT = Pattern.compile("(?is)<(script|style|iframe|object|embed)[^>]*>.*?</\\1>");
    private static final Pattern TAG = Pattern.compile("(?is)<[^>]+>");
    private static final Pattern BREAK = Pattern.compile("(?is)<(br|p|div|tr|li|h[1-6])[^>]*>");
    private static final Pattern WHITESPACE = Pattern.compile("[ \\t\\x0B\\f\\r]+");
    private static final Pattern MULTI_NL = Pattern.compile("\\n{3,}");

    private HtmlSanitizer() {
    }

    public static String toPlainText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String text = raw;
        if (looksLikeHtml(text)) {
            text = SCRIPT.matcher(text).replaceAll(" ");
            text = BREAK.matcher(text).replaceAll("\n");
            text = TAG.matcher(text).replaceAll(" ");
            text = decodeEntities(text);
        }
        text = text.replace('\u00A0', ' ');
        text = WHITESPACE.matcher(text).replaceAll(" ");
        text = MULTI_NL.matcher(text).replaceAll("\n\n");
        return text.trim();
    }

    public static boolean looksLikeHtml(String value) {
        String lower = value.toLowerCase();
        return lower.contains("<html") || lower.contains("<body") || lower.contains("<div")
                || lower.contains("<p") || lower.contains("<br") || lower.contains("<table");
    }

    private static String decodeEntities(String value) {
        return value.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
    }
}
