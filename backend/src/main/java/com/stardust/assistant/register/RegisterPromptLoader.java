package com.stardust.assistant.register;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class RegisterPromptLoader {

    private volatile String labelSystem;
    private volatile String consolidateSystem;

    public String labelSystemPrompt() {
        if (labelSystem == null) {
            labelSystem = loadSection("Project label");
        }
        return labelSystem;
    }

    public String consolidateSystemPrompt() {
        if (consolidateSystem == null) {
            consolidateSystem = loadSection("Register consolidation");
        }
        return consolidateSystem;
    }

    private String loadSection(String headingPart) {
        try {
            ClassPathResource res = new ClassPathResource("register/project-register-prompts.md");
            String md = new String(res.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return parseCodeFenceAfter(md, headingPart);
        } catch (Exception e) {
            return defaultPrompt(headingPart);
        }
    }

    static String parseCodeFenceAfter(String md, String headingPart) {
        int idx = md.toLowerCase().indexOf(headingPart.toLowerCase());
        if (idx < 0) return defaultPrompt(headingPart);
        int fence = md.indexOf("```", idx);
        if (fence < 0) return defaultPrompt(headingPart);
        int start = fence + 3;
        while (start < md.length() && (md.charAt(start) == '\r' || md.charAt(start) == '\n')) {
            start++;
        }
        int end = md.indexOf("```", start);
        if (end < 0) return defaultPrompt(headingPart);
        return md.substring(start, end).trim();
    }

    private static String defaultPrompt(String headingPart) {
        if (headingPart.toLowerCase().contains("label")) {
            return "You assign each conversation to exactly one project label. Output cid|label|conf.";
        }
        return "Return a JSON array of project register objects.";
    }
}
