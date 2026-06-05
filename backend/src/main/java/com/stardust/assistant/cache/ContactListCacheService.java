package com.stardust.assistant.cache;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContactListCacheService {

    private static final String CACHE_PREFIX = "contacts:segment:";
    private static final String VERSION_KEY = "contacts:version";

    private final ContactRepository contactRepository;
    private final AppCacheService cache;

    @Value("${claude.cache.contact-list-ttl-minutes:30}")
    private int contactListTtlMinutes;

    @Value("${claude.cache.max-contacts-in-prompt:60}")
    private int maxContactsInPrompt;

    public void invalidate() {
        cache.evictPrefix(CACHE_PREFIX);
        cache.put(VERSION_KEY, String.valueOf(System.currentTimeMillis()), Duration.ofDays(7));
    }

    public String getVersion() {
        return cache.get(VERSION_KEY).orElse("0");
    }

    /**
     * Segmented contact list for prompt — P1/P2 always, sender, tag-relevant, capped.
     * Cached per version + segment key to reduce token cost vs full 347-contact dump.
     */
    public String buildSegmentedContactListJson(Contact sender, IncomingMessage message) {
        String segmentKey = buildSegmentKey(sender, message);
        String cacheKey = CACHE_PREFIX + getVersion() + ":" + segmentKey;

        return cache.get(cacheKey).orElseGet(() -> {
            String json = buildJson(selectContacts(sender, message));
            cache.put(cacheKey, json, Duration.ofMinutes(contactListTtlMinutes));
            return json;
        });
    }

    public String buildFullContactListJson() {
        String cacheKey = CACHE_PREFIX + getVersion() + ":full";
        return cache.get(cacheKey).orElseGet(() -> {
            String json = buildJson(contactRepository.findByActiveTrue());
            cache.put(cacheKey, json, Duration.ofMinutes(contactListTtlMinutes));
            return json;
        });
    }

    private List<Contact> selectContacts(Contact sender, IncomingMessage message) {
        List<Contact> all = contactRepository.findByActiveTrue();
        LinkedHashMap<Long, Contact> selected = new LinkedHashMap<>();

        for (Contact c : all) {
            if (c.getPriority() <= 2) {
                selected.put(c.getId(), c);
            }
        }

        if (sender != null) {
            selected.put(sender.getId(), sender);
        }

        Set<String> keywords = extractKeywords(message);
        for (Contact c : all) {
            if (matchesKeywords(c, keywords)) {
                selected.put(c.getId(), c);
            }
        }

        if (selected.size() < maxContactsInPrompt) {
            all.stream()
                .sorted(Comparator.comparingInt(Contact::getPriority))
                .forEach(c -> {
                    if (selected.size() < maxContactsInPrompt) {
                        selected.putIfAbsent(c.getId(), c);
                    }
                });
        }

        return selected.values().stream()
            .sorted(Comparator.comparingInt(Contact::getPriority))
            .limit(maxContactsInPrompt)
            .collect(Collectors.toList());
    }

    private static Set<String> extractKeywords(IncomingMessage message) {
        Set<String> keywords = new HashSet<>();
        if (message == null) return keywords;
        String text = ((message.getSubject() != null ? message.getSubject() : "") + " "
            + (message.getContent() != null ? message.getContent() : "")).toLowerCase(Locale.ROOT);
        for (String token : text.split("[^a-z0-9]+")) {
            if (token.length() >= 4) keywords.add(token);
        }
        return keywords;
    }

    private static boolean matchesKeywords(Contact c, Set<String> keywords) {
        if (keywords.isEmpty() || c.getTags() == null) return false;
        for (String tag : c.getTags().split(",")) {
            String t = tag.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && keywords.contains(t)) return true;
        }
        return false;
    }

    private static String buildSegmentKey(Contact sender, IncomingMessage message) {
        String senderId = sender != null ? String.valueOf(sender.getId()) : "none";
        String kw = extractKeywords(message).stream().sorted().limit(5).collect(Collectors.joining(","));
        return senderId + ":" + kw.hashCode();
    }

    private static String buildJson(List<Contact> contacts) {
        return contacts.stream()
            .map(c -> String.format(
                "{id:%d, name:\"%s\", priority:P%d, role:\"%s\", tags:\"%s\", relationship:\"%s\"}",
                c.getId(), escape(c.getName()), c.getPriority(),
                escape(c.getRole()), escape(c.getTags()), escape(c.getRelationship())))
            .collect(Collectors.joining(",\n", "[", "]"));
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\"", "\\\"");
    }
}
