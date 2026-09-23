package com.stardust.assistant.routing;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.settings.claude.ClaudeSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RulesFilterService {

    public enum Mode { OFF, SHADOW, ON }

    public record Decision(boolean skip, String reason) {
        public static Decision keep() { return new Decision(false, null); }
        public static Decision skip(String reason) { return new Decision(true, reason); }
    }

    private final ClaudeSettingsService claudeSettingsService;

    @Value("${routing.rules.mode:OFF}")
    private String modeRaw;

    @Value("${routing.rules.ack-phrases:ok,okay,thanks,thank you,got it,hmm,acha,thik ache,dhonnobad,thik,👍,🙏}")
    private String ackPhrasesRaw;

    private static final Pattern NOREPLY = Pattern.compile(
        "(?i).*(noreply|no-reply|mailer-daemon|notifications@).*");
    private static final Pattern OTP = Pattern.compile(
        "(?i).*(otp|verification code|one[- ]time|security code|your code is).*");
    private static final Pattern NEWSLETTER = Pattern.compile(
        "(?i).*(unsubscribe|newsletter).*");
    private static final Pattern EMOJI_ONLY = Pattern.compile(
        "^[\\p{So}\\p{Sk}\\p{P}\\p{Z}\\uFE0F\\u200D]+$");

    public Mode mode() {
        try {
            return Mode.valueOf(modeRaw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return Mode.OFF;
        }
    }

    public Decision evaluate(IncomingMessage message, Contact sender, int effectivePriority) {
        if (mode() == Mode.OFF) {
            return Decision.keep();
        }
        int threshold = claudeSettingsService.getRuntimeConfig().getSonnetPriorityThreshold();
        if (effectivePriority <= threshold) {
            return Decision.keep();
        }
        if (sender != null && sender.getPriority() > 0 && sender.getPriority() <= threshold) {
            return Decision.keep();
        }

        String body = message.getContent() != null ? message.getContent().trim() : "";
        String subject = message.getSubject() != null ? message.getSubject() : "";
        String senderId = firstNonBlank(message.getSenderEmail(), message.getSenderPhone(), "");
        boolean whatsapp = isWhatsApp(message);
        boolean hasMedia = message.isHasMedia();

        if (whatsapp && hasMedia && (body.isEmpty() || body.length() <= 2)) {
            return Decision.skip("MEDIA_ONLY");
        }
        if (isEmojiOrStickerOnly(body)) {
            return Decision.skip("EMOJI_ONLY");
        }
        if (isShortAck(body)) {
            return Decision.skip("ACK_SHORT");
        }
        if (!whatsapp && NOREPLY.matcher(senderId).matches()) {
            return Decision.skip("NOREPLY_SENDER");
        }
        if (OTP.matcher(subject + " " + body).matches()) {
            return Decision.skip("OTP");
        }
        if (!whatsapp && NEWSLETTER.matcher(body).matches() && sender == null) {
            return Decision.skip("NEWSLETTER_UNKNOWN");
        }
        return Decision.keep();
    }

    /** True when mode is ON and decision says skip (caller should not call LLM). */
    public boolean shouldSkipLlm(Decision decision) {
        return mode() == Mode.ON && decision.skip();
    }

    /** True when mode is SHADOW and decision says skip (log/store reason, still call LLM). */
    public boolean isShadowSkip(Decision decision) {
        return mode() == Mode.SHADOW && decision.skip();
    }

    boolean isShortAck(String body) {
        if (body == null || body.isBlank()) return false;
        String normalized = body.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        List<String> phrases = ackPhrases();
        if (phrases.contains(normalized)) return true;
        String[] words = normalized.split(" ");
        if (words.length > 3) return false;
        for (String phrase : phrases) {
            if (normalized.equals(phrase) || normalized.startsWith(phrase + " ") || normalized.endsWith(" " + phrase)) {
                return true;
            }
        }
        return phrases.stream().anyMatch(p -> normalized.equals(p));
    }

    boolean isEmojiOrStickerOnly(String body) {
        if (body == null || body.isBlank()) return false;
        String t = body.trim();
        if (t.length() > 24) return false;
        if (t.matches(".*[A-Za-z0-9\\u0980-\\u09FF].*")) return false;
        return EMOJI_ONLY.matcher(t).matches();
    }

    private List<String> ackPhrases() {
        return Arrays.stream(ackPhrasesRaw.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(s -> s.toLowerCase(Locale.ROOT))
            .collect(Collectors.toList());
    }

    private static boolean isWhatsApp(IncomingMessage message) {
        String source = message.getSource();
        return source != null && source.toLowerCase(Locale.ROOT).contains("whatsapp");
    }

    private static String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.isBlank()) return a;
        if (b != null && !b.isBlank()) return b;
        return fallback;
    }
}
