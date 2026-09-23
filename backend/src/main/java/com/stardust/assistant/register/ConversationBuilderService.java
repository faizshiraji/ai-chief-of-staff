package com.stardust.assistant.register;

import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationBuilderService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final ConvDigestRepository convDigestRepository;
    private final RegisterRunRepository registerRunRepository;

    @Value("${project.register.backfill-days:90}")
    private int backfillDays;

    @Transactional
    public int buildIncremental() {
        LocalDateTime since = resolveSince();
        int upserted = 0;
        upserted += buildEmailSince(since);
        upserted += buildWhatsAppSince(since);
        log.info("ConversationBuilder upserted {} digests since {}", upserted, since);
        return upserted;
    }

    LocalDateTime resolveSince() {
        LocalDateTime floor = LocalDateTime.now().minusDays(Math.max(1, backfillDays));
        return registerRunRepository.findLatestRunAt("DAILY")
            .filter(at -> at.isAfter(floor))
            .orElse(floor);
    }

    private int buildEmailSince(LocalDateTime since) {
        Map<String, List<EmailMessageRecord>> groups = new LinkedHashMap<>();
        for (int page = 0; page < 40; page++) {
            List<EmailMessageRecord> batch = emailRepository
                .findByIngestedAtGreaterThanEqualOrderByIngestedAtAsc(since, PageRequest.of(page, 500));
            if (batch.isEmpty()) break;
            for (EmailMessageRecord m : batch) {
                if (!includeMessage(m.getAnalysisStatus())) continue;
                String subjectNorm = SubjectNormalizer.normalize(m.getSubject());
                String groupKey;
                if (SubjectNormalizer.isGeneric(subjectNorm)) {
                    groupKey = "generic:" + emailCounterpartKey(m);
                } else {
                    groupKey = "subj:" + subjectNorm;
                }
                groups.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(m);
            }
            if (batch.size() < 500) break;
        }

        int count = 0;
        for (List<EmailMessageRecord> group : groups.values()) {
            String subjectNorm = SubjectNormalizer.normalize(group.get(0).getSubject());
            EmailMessageRecord anchor = group.get(0);
            List<ConversationSegmentation.MessagePoint> points = group.stream()
                .map(m -> new ConversationSegmentation.MessagePoint(
                    timeOf(m.getReceivedAt(), m.getIngestedAt()),
                    emailPersonLabel(m),
                    textOf(m.getSummary(), m.getBodyText())
                ))
                .toList();
            List<ConversationSegmentation.Segment> segments = ConversationSegmentation.segmentEmail(
                subjectNorm,
                anchor.getContactId(),
                emailCounterpartEmail(anchor),
                points);
            String preferredHint = firstProjectHint(group.stream().map(EmailMessageRecord::getProjectHint).toList());
            for (ConversationSegmentation.Segment seg : segments) {
                upsert(seg, preferredHint);
                count++;
            }
        }
        return count;
    }

    /** Contact / To key for outbound; From for inbound. */
    static String emailCounterpartKey(EmailMessageRecord m) {
        if (m.getContactId() != null) return String.valueOf(m.getContactId());
        String to = MailDirection.primaryTo(m.getToEmails());
        if (MailDirection.isOutbound(m.getDirection(), m.getFolder()) && to != null) {
            return to;
        }
        return m.getSenderEmail() != null ? m.getSenderEmail() : "unknown";
    }

    static String emailCounterpartEmail(EmailMessageRecord m) {
        if (MailDirection.isOutbound(m.getDirection(), m.getFolder())) {
            String to = MailDirection.primaryTo(m.getToEmails());
            if (to != null) return to;
        }
        return m.getSenderEmail();
    }

    static String emailPersonLabel(EmailMessageRecord m) {
        if (MailDirection.isOutbound(m.getDirection(), m.getFolder())) {
            String to = MailDirection.primaryTo(m.getToEmails());
            if (to != null) return "→ " + to;
            return "→ (sent)";
        }
        return personOf(m.getSenderName(), m.getSenderEmail());
    }

    private int buildWhatsAppSince(LocalDateTime since) {
        Map<String, List<WhatsAppMessageRecord>> groups = new LinkedHashMap<>();
        for (int page = 0; page < 40; page++) {
            List<WhatsAppMessageRecord> batch = whatsAppRepository
                .findByIngestedAtGreaterThanEqualOrderByIngestedAtAsc(since, PageRequest.of(page, 500));
            if (batch.isEmpty()) break;
            for (WhatsAppMessageRecord m : batch) {
                if (!includeMessage(m.getAnalysisStatus())) continue;
                String key;
                if (Boolean.TRUE.equals(m.getIsGroup()) && m.getChatId() != null && !m.getChatId().isBlank()) {
                    key = "g:" + m.getChatId();
                } else {
                    key = m.getContactId() != null ? "c" + m.getContactId() : "p" + m.getSenderPhone();
                }
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
            }
            if (batch.size() < 500) break;
        }

        int count = 0;
        for (List<WhatsAppMessageRecord> group : groups.values()) {
            WhatsAppMessageRecord first = group.get(0);
            List<ConversationSegmentation.MessagePoint> points = group.stream()
                .map(m -> new ConversationSegmentation.MessagePoint(
                    timeOf(m.getReceivedAt(), m.getIngestedAt()),
                    personOf(m.getSenderName(), m.getSenderPhone()),
                    textOf(m.getSummary(), m.getBodyText())
                ))
                .toList();
            List<ConversationSegmentation.Segment> segments;
            if (Boolean.TRUE.equals(first.getIsGroup()) && first.getChatId() != null && !first.getChatId().isBlank()) {
                segments = ConversationSegmentation.segmentWhatsAppGroup(first.getChatId(), points);
            } else {
                segments = ConversationSegmentation.segmentWhatsApp(
                    first.getContactId(), first.getSenderPhone(), points);
            }
            String preferredHint = firstProjectHint(group.stream().map(WhatsAppMessageRecord::getProjectHint).toList());
            for (ConversationSegmentation.Segment seg : segments) {
                upsert(seg, preferredHint);
                count++;
            }
        }
        return count;
    }

    private void upsert(ConversationSegmentation.Segment seg, String preferredHint) {
        ConvDigest row = convDigestRepository.findByConvKey(seg.convKey()).orElseGet(ConvDigest::new);
        row.setConvKey(seg.convKey());
        row.setChannel(seg.channel());
        row.setSubjectNorm(seg.subjectNorm());
        row.setFirstAt(seg.firstAt());
        row.setLastAt(seg.lastAt());
        row.setMsgCount(seg.msgCount());
        row.setPeople(seg.people());
        row.setDigest(seg.digest());
        row.setUpdatedAt(LocalDateTime.now());
        if (preferredHint != null && !preferredHint.isBlank()) {
            row.setProjectHint(preferredHint.length() <= 80 ? preferredHint : preferredHint.substring(0, 80));
            if (row.getHintConf() == null) {
                row.setHintConf(5);
            }
            if (row.getLabeledAt() == null) {
                row.setLabeledAt(LocalDateTime.now());
            }
        } else if (row.getId() == null) {
            row.setLabeledAt(null);
        }
        convDigestRepository.save(row);
    }

    static String firstProjectHint(List<String> hints) {
        if (hints == null) return null;
        for (String hint : hints) {
            if (hint != null && !hint.isBlank() && !"null".equalsIgnoreCase(hint)
                && !"UNKNOWN".equalsIgnoreCase(hint)) {
                return hint.trim();
            }
        }
        return null;
    }

    /** Include ANALYZED and SKIPPED_BACKLOG (cheap backfill) plus pending-ish rows with bodies. */
    static boolean includeMessage(String status) {
        if (status == null) return true;
        if (AnalysisStatus.SKIPPED_EMPTY.equals(status)) return false;
        return true;
    }

    private static LocalDateTime timeOf(LocalDateTime received, LocalDateTime ingested) {
        return received != null ? received : ingested;
    }

    private static String personOf(String name, String id) {
        if (name != null && !name.isBlank()) return name.trim();
        return id != null ? id.trim() : "";
    }

    private static String textOf(String summary, String body) {
        if (summary != null && !summary.isBlank()) {
            String trimmed = summary.trim();
            String lower = trimmed.toLowerCase();
            if (!trimmed.startsWith("{")
                && !lower.contains("\"type\":\"error\"")
                && !lower.contains("credit balance")
                && !lower.contains("rate_limit_error")) {
                return trimmed;
            }
        }
        return DigestBodyCleaner.clean(body, 300);
    }
}
