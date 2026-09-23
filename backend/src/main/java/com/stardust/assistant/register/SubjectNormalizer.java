package com.stardust.assistant.register;

import java.util.Locale;
import java.util.regex.Pattern;

/** Email subject normalization for conversation keys. */
public final class SubjectNormalizer {

    private static final Pattern PREFIX = Pattern.compile(
        "^(?:(?:re|fw|fwd|aw)\\s*:\\s*|\\[external\\]\\s*)+",
        Pattern.CASE_INSENSITIVE
    );

    private SubjectNormalizer() {}

    public static String normalize(String subject) {
        if (subject == null) return "";
        String s = subject.trim().toLowerCase(Locale.ROOT);
        String prev;
        do {
            prev = s;
            s = PREFIX.matcher(s).replaceFirst("").trim();
        } while (!s.equals(prev));
        return s.replaceAll("\\s+", " ");
    }

    public static boolean isGeneric(String normalized) {
        return normalized == null || normalized.isBlank()
            || "null".equals(normalized)
            || "(no subject)".equals(normalized)
            || "no subject".equals(normalized);
    }
}
