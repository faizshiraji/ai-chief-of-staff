package com.stardust.assistant.register;

import java.util.regex.Pattern;

/** Cleans message bodies for digest fallback when summary is missing. */
public final class DigestBodyCleaner {

    private static final Pattern HTML = Pattern.compile("<[^>]+>");
    private static final Pattern QUOTE = Pattern.compile("(?m)^>.*$");
    private static final Pattern SIGNATURE = Pattern.compile(
        "(?im)^(thanks|regards|best|sincerely|cheers|sent from my)[,\\s].*$");

    private DigestBodyCleaner() {}

    public static String clean(String body, int maxLen) {
        if (body == null || body.isBlank()) return "";
        String s = HTML.matcher(body).replaceAll(" ");
        s = QUOTE.matcher(s).replaceAll("");
        var sig = SIGNATURE.matcher(s);
        if (sig.find()) {
            s = s.substring(0, sig.start());
        }
        s = s.replaceAll("\\s+", " ").trim();
        int cap = Math.max(1, maxLen);
        return s.length() <= cap ? s : s.substring(0, cap);
    }
}
