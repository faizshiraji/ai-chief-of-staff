package com.stardust.assistant.ai;

/** Cleans message text before it is sent to Anthropic. */
public final class InputHygiene {

    public static final String MEDIA_PLACEHOLDER = "(media message, no text)";

    private InputHygiene() {}

    /**
     * @return cleaned text, or null when there is nothing to send
     */
    public static String prepare(String content, boolean hasMedia, int maxChars) {
        String sanitized = sanitizeUtf16(content != null ? content : "");
        String trimmed = sanitized.trim();
        if (trimmed.isEmpty()) {
            return hasMedia ? MEDIA_PLACEHOLDER : null;
        }
        int cap = Math.max(200, maxChars);
        if (trimmed.length() <= cap) {
            return trimmed;
        }
        return trimmed.substring(0, cap);
    }

    static String sanitizeUtf16(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (i + 1 < value.length() && Character.isLowSurrogate(value.charAt(i + 1))) {
                    out.append(c);
                    out.append(value.charAt(++i));
                }
            } else if (!Character.isLowSurrogate(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }
}
