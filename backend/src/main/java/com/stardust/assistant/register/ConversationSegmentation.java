package com.stardust.assistant.register;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure segmentation helpers for email (30d gap / ISO-week generic) and WhatsApp (72h gap).
 */
public final class ConversationSegmentation {

    public static final Duration EMAIL_GAP = Duration.ofDays(30);
    public static final Duration WA_GAP = Duration.ofHours(72);

    private ConversationSegmentation() {}

    public record MessagePoint(
        LocalDateTime at,
        String person,
        String summaryOrBody
    ) {}

    public record Segment(
        String convKey,
        String channel,
        String subjectNorm,
        LocalDateTime firstAt,
        LocalDateTime lastAt,
        int msgCount,
        String people,
        String digest
    ) {}

    public static List<Segment> segmentEmail(
        String subjectNorm,
        Long contactId,
        String senderEmail,
        List<MessagePoint> chronologic
    ) {
        List<MessagePoint> msgs = sorted(chronologic);
        if (msgs.isEmpty()) return List.of();

        if (SubjectNormalizer.isGeneric(subjectNorm)) {
            String contactPart = contactId != null ? "c" + contactId
                : "e" + safe(senderEmail);
            List<Segment> out = new ArrayList<>();
            WeekFields wf = WeekFields.ISO;
            List<MessagePoint> bucket = new ArrayList<>();
            Integer weekKey = null;
            for (MessagePoint m : msgs) {
                int year = m.at().get(wf.weekBasedYear());
                int week = m.at().get(wf.weekOfWeekBasedYear());
                int key = year * 100 + week;
                if (weekKey != null && key != weekKey) {
                    out.add(buildSegment("E", "E:" + contactPart + ":w" + weekKey, subjectNorm, bucket));
                    bucket = new ArrayList<>();
                }
                weekKey = key;
                bucket.add(m);
            }
            if (!bucket.isEmpty() && weekKey != null) {
                out.add(buildSegment("E", "E:" + contactPart + ":w" + weekKey, subjectNorm, bucket));
            }
            return out;
        }

        return segmentByGap("E", "E:s:" + subjectNorm, subjectNorm, msgs, EMAIL_GAP);
    }

    public static List<Segment> segmentWhatsApp(Long contactId, String phone, List<MessagePoint> chronologic) {
        List<MessagePoint> msgs = sorted(chronologic);
        if (msgs.isEmpty()) return List.of();
        String id = contactId != null ? "c" + contactId : "p" + safe(phone);
        return segmentByGap("W", "W:" + id, null, msgs, WA_GAP);
    }

    /** Group chats key off WhatsApp chat_id (stable across participants). */
    public static List<Segment> segmentWhatsAppGroup(String chatId, List<MessagePoint> chronologic) {
        List<MessagePoint> msgs = sorted(chronologic);
        if (msgs.isEmpty()) return List.of();
        String id = safe(chatId != null ? chatId : "unknown-group");
        return segmentByGap("W", "W:g:" + id, null, msgs, WA_GAP);
    }

    private static List<Segment> segmentByGap(
        String channel, String baseKey, String subjectNorm, List<MessagePoint> msgs, Duration maxGap
    ) {
        List<Segment> out = new ArrayList<>();
        List<MessagePoint> bucket = new ArrayList<>();
        LocalDateTime prev = null;
        int seg = 0;
        for (MessagePoint m : msgs) {
            if (prev != null && Duration.between(prev, m.at()).compareTo(maxGap) > 0) {
                out.add(buildSegment(channel, baseKey + ":g" + seg, subjectNorm, bucket));
                bucket = new ArrayList<>();
                seg++;
            }
            bucket.add(m);
            prev = m.at();
        }
        if (!bucket.isEmpty()) {
            out.add(buildSegment(channel, baseKey + ":g" + seg, subjectNorm, bucket));
        }
        return out;
    }

    static Segment buildSegment(String channel, String convKey, String subjectNorm, List<MessagePoint> bucket) {
        LocalDateTime first = bucket.get(0).at();
        LocalDateTime last = bucket.get(bucket.size() - 1).at();
        String people = truncate(bucket.stream()
            .map(MessagePoint::person)
            .filter(p -> p != null && !p.isBlank())
            .distinct()
            .reduce((a, b) -> a + ", " + b)
            .orElse(""), 255);
        String digest = buildDigest(bucket);
        return new Segment(truncate(convKey, 255), channel, truncate(subjectNorm, 512),
            first, last, bucket.size(), people, digest);
    }

    static String buildDigest(List<MessagePoint> bucket) {
        List<String> parts = new ArrayList<>();
        parts.add(bucket.get(0).summaryOrBody());
        int from = Math.max(1, bucket.size() - 3);
        for (int i = from; i < bucket.size(); i++) {
            if (i == 0) continue;
            parts.add(bucket.get(i).summaryOrBody());
        }
        String joined = String.join(" | ", parts.stream()
            .filter(s -> s != null && !s.isBlank())
            .toList());
        return truncate(joined, 600);
    }

    private static List<MessagePoint> sorted(List<MessagePoint> chronologic) {
        List<MessagePoint> msgs = new ArrayList<>(chronologic);
        msgs.sort(Comparator.comparing(MessagePoint::at, Comparator.nullsLast(Comparator.naturalOrder())));
        return msgs;
    }

    private static String safe(String value) {
        if (value == null || value.isBlank()) return "unknown";
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9@._+-]", "_");
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
