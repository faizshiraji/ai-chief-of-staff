package com.stardust.assistant.ai;

import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.settings.cost.CostSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ContentExtractService {

    private static final Pattern SIGNATURE_START = Pattern.compile(
        "(?im)^(thanks|regards|best|sincerely|cheers|sent from my)[,\\s].*$");
    private static final int MAX_LEN = 500;

    private final CostSettingsService costSettingsService;

    @Value("${claude.api.max-body-chars:4000}")
    private int maxBodyChars;

    public String prepareForAnalysis(IncomingMessage message) {
        if (message == null) return "";
        String content = message.getContent() != null ? message.getContent() : "";

        String extracted;
        if (!costSettingsService.isSmartExtractEnabled()) {
            extracted = content;
        } else if (!"exchange".equalsIgnoreCase(message.getSource()) && !"email".equalsIgnoreCase(message.getSource())) {
            extracted = content;
        } else {
            extracted = smartExtract(message.getSubject(), content);
        }
        String cleaned = InputHygiene.prepare(extracted, message.isHasMedia(), maxBodyChars);
        return cleaned != null ? cleaned : "";
    }

    static String smartExtract(String subject, String body) {
        StringBuilder sb = new StringBuilder();
        if (subject != null && !subject.isBlank()) {
            sb.append("Subject: ").append(subject.trim()).append("\n\n");
        }

        String trimmedBody = stripSignature(body != null ? body : "");
        String firstBlock = firstParagraph(trimmedBody);
        if (!firstBlock.isBlank()) {
            sb.append(firstBlock);
        }

        String result = sb.toString().trim();
        if (result.length() <= MAX_LEN) return result;
        return result.substring(0, MAX_LEN) + "... [truncated]";
    }

    private static String stripSignature(String body) {
        var matcher = SIGNATURE_START.matcher(body);
        if (matcher.find()) {
            return body.substring(0, matcher.start()).trim();
        }
        return body.trim();
    }

    private static String firstParagraph(String body) {
        if (body.isBlank()) return "";
        String[] parts = body.split("\\n\\s*\\n");
        return parts[0].replaceAll("\\s+", " ").trim();
    }
}
