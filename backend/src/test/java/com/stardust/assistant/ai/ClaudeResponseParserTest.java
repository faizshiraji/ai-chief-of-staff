package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.dto.AiAnalysisResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeResponseParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void parsesValidClaudeResponse() throws Exception {
        String body = """
            {
              "content": [{"type": "text", "text": "{\\"urgency\\":\\"HIGH\\",\\"suggested_action\\":\\"TASK\\",\\"summary\\":\\"Test summary\\",\\"action_detail\\":\\"Do it\\",\\"draft_reply\\":\\"OK\\",\\"reminder_minutes\\":60,\\"reminder_label\\":\\"Follow up\\"}"}],
              "usage": {"input_tokens": 100, "output_tokens": 50}
            }
            """;

        AiAnalysisResult result = ClaudeResponseParser.parse(body, "claude-haiku-4-5", objectMapper);

        assertEquals("HIGH", result.getUrgency());
        assertEquals("ANALYZED", result.getAnalysisStatus());
        assertEquals("Test summary", result.getSummary());
        assertEquals(100, result.getInputTokens());
    }

    @Test
    void parsesMarkdownWrappedJson() throws Exception {
        String text = """
            ```json
            {"urgency":"LOW","suggested_action":"IGNORE","summary":"Low priority","action_detail":"None","draft_reply":"","reminder_minutes":240,"reminder_label":"Review"}
            ```
            """;
        var data = ClaudeResponseParser.parseAnalysisJson(objectMapper, text);
        assertEquals("LOW", data.path("urgency").asText());
    }

    @Test
    void handlesApiErrorNode() {
        String body = """
            {"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}
            """;

        AiAnalysisResult result = ClaudeResponseParser.parse(body, "claude-haiku-4-5", objectMapper);

        assertEquals("API_ERROR", result.getAnalysisStatus());
        assertTrue(result.getSummary().contains("invalid"));
    }

    @Test
    void handlesHttpErrorStatus() {
        AiAnalysisResult result = ClaudeResponseParser.apiErrorResult(401, "Unauthorized", "claude-haiku-4-5");
        assertEquals("API_ERROR_401", result.getAnalysisStatus());
        assertNotNull(result.getLastError());
    }

    @Test
    void detectsMaxTokensTruncation() {
        String body = """
            {"stop_reason":"max_tokens","content":[{"type":"text","text":"{"}]}
            """;
        assertTrue(ClaudeResponseParser.isTruncated(body, objectMapper));
        assertFalse(ClaudeResponseParser.isTruncated("{\"stop_reason\":\"end_turn\"}", objectMapper));
    }
}
