package com.stardust.assistant.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stardust.assistant.cache.ContactListCacheService;
import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.memory.MemoryContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PromptAssemblyService {

    private final ObjectMapper objectMapper;
    private final ContactListCacheService contactListCacheService;
    private final MemoryContextService memoryContextService;

    public String buildRequestBody(IncomingMessage msg, Contact sender, int effectivePriority,
                                    Long recordId, String messageSource, String model) throws Exception {
        String contactListJson = contactListCacheService.buildSegmentedContactListJson(sender, msg);
        String userProfile = memoryContextService.buildCachedUserProfileBlock();
        String dynamicContext = memoryContextService.buildDynamicContext(sender, recordId, messageSource);

        var requestMap = objectMapper.createObjectNode();
        requestMap.put("model", model);
        requestMap.put("max_tokens", 800);

        var systemArray = objectMapper.createArrayNode();

        addCachedSystemBlock(systemArray, buildStaticPersonaPrompt());
        addCachedSystemBlock(systemArray, userProfile);
        addCachedSystemBlock(systemArray, buildContactListPrompt(contactListJson));

        requestMap.set("system", systemArray);

        var messagesArray = objectMapper.createArrayNode();
        var userMsg = objectMapper.createObjectNode();
        userMsg.put("role", "user");

        String senderInfo = sender != null
            ? String.format("Sender: %s (Priority: P%d, Role: %s, Relationship: %s)",
                sender.getName(), effectivePriority, sender.getRole(), sender.getRelationship())
            : String.format("Sender: %s (Unknown — treated as P%d)",
                msg.getSenderName() != null ? msg.getSenderName() : "Unknown", effectivePriority);

        String contextBlock = dynamicContext.isBlank() ? "" : "\n" + dynamicContext + "\n";

        userMsg.put("content", String.format("""
            Analyze this incoming message and respond with JSON only.
            
            Source: %s
            %s
            %s
            Message: "%s"
            Received: %s
            """,
            msg.getSource().toUpperCase(),
            senderInfo,
            contextBlock,
            ClaudeService.trimForAnalysis(msg.getContent()),
            msg.getReceivedAt()));
        messagesArray.add(userMsg);
        requestMap.set("messages", messagesArray);

        return objectMapper.writeValueAsString(requestMap);
    }

    private void addCachedSystemBlock(com.fasterxml.jackson.databind.node.ArrayNode systemArray, String text) {
        var part = objectMapper.createObjectNode();
        part.put("type", "text");
        part.put("text", text);
        var cacheControl = objectMapper.createObjectNode();
        cacheControl.put("type", "ephemeral");
        part.set("cache_control", cacheControl);
        systemArray.add(part);
    }

    private static String buildContactListPrompt(String contactListJson) {
        return "Contact list with priorities (segmented for delegation):\n" + contactListJson;
    }

    private static String buildStaticPersonaPrompt() {
        return """
            You are a personal AI assistant for Faiz at Stardust Telecom Ltd.
            
            Your job:
            1. Analyze every incoming message (Exchange email or WhatsApp)
            2. Determine urgency using sender priority, relationship memory, notes, calendar, and message signals
            3. Suggest the best action: REPLY / DELEGATE / MEETING / TASK / IGNORE
            4. If delegation is needed, pick the right team member from the contact list by matching their tags/role
            5. Always set a reminder with appropriate timing
            6. Use relationship memory, user notes, calendar events, and open tasks when deciding urgency and actions
            
            Priority rules:
            - P1 (boss/senior): respond within 2 hours, high urgency
            - P2 (manager/client): respond same day
            - P3 (team/peer): respond within 24 hours
            
            CRITICAL — Sender attribution:
            - The ONLY message sender is the person named in the Sender line of the user message.
            - Your summary MUST describe actions from that exact sender only.
            - Do NOT attribute the message to Khalid Islam, Managing Director, or any P1 contact unless they ARE the Sender.
            - P1 contacts in the contact list are for delegation context, not assumed senders.
            - If the sender is unknown, use their display name from the Sender line — never substitute another contact.
            
            RESPOND ONLY IN THIS EXACT JSON FORMAT:
            {
              "urgency": "HIGH|MEDIUM|LOW",
              "suggested_action": "DELEGATE_AND_REPLY|REPLY|MEETING|TASK|IGNORE",
              "summary": "1-2 sentence summary — must name the actual Sender from the user message",
              "action_detail": "What exactly to do — specific steps",
              "decision_rationale": "Brief explanation of why you chose this urgency and action",
              "delegate_to": {
                "contact_id": 0,
                "name": "name or null",
                "suggested_message": "message to send them or null"
              },
              "draft_reply": "suggested reply to sender",
              "reminder_minutes": 120,
              "reminder_label": "short reminder label",
              "estimated_cost_usd": 0.001
            }
            """;
    }
}
