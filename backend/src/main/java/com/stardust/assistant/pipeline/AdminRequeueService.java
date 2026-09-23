package com.stardust.assistant.pipeline;

import com.stardust.assistant.ai.AnalysisStatus;
import com.stardust.assistant.ai.ContentExtractService;
import com.stardust.assistant.ai.DeferredAnalysisService;
import com.stardust.assistant.audit.AuditService;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.EmailMessageRecord;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRecord;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminRequeueService {

    static final List<String> DEFAULT_REQUEUE_STATUSES = List.of(
        AnalysisStatus.apiError(400),
        AnalysisStatus.apiError(429),
        AnalysisStatus.PARSE_ERROR
    );

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;
    private final DeferredAnalysisService deferredAnalysisService;
    private final ContentExtractService contentExtractService;
    private final AuditService auditService;

    public AdminRequeueReport requeue(
        String source,
        String statusesCsv,
        int sinceDays,
        int limit,
        boolean dryRun
    ) {
        String normalizedSource = normalizeSource(source);
        List<String> statuses = parseStatuses(statusesCsv);
        int safeDays = Math.max(1, Math.min(sinceDays, 365));
        int safeLimit = Math.max(1, Math.min(limit, 200));
        LocalDateTime since = LocalDateTime.now().minusDays(safeDays);

        List<Candidate> matches = findRequeueCandidates(normalizedSource, statuses, since, safeLimit);

        AdminRequeueReport report = baseReport("requeue", dryRun);
        report.setSource(normalizedSource);
        report.setStatuses(statuses);
        report.setSinceDays(safeDays);
        report.setLimit(safeLimit);
        fillCounts(report, matches);

        BigDecimal avg = averageRecentAnalyzedCost();
        report.setAvgCostUsd(avg);
        report.setEstimatedCostUsd(avg.multiply(BigDecimal.valueOf(matches.size())).setScale(4, RoundingMode.HALF_UP));

        if (dryRun) {
            report.setWouldAffectCount(matches.size());
            report.setMessage(String.format(
                "Dry run: %d messages would be requeued (~$%s)",
                matches.size(), report.getEstimatedCostUsd()));
            return report;
        }

        int affected = 0;
        for (Candidate c : matches) {
            IncomingMessage prepared = prepare(c.message());
            deferredAnalysisService.enqueue(c.recordId(), prepared);
            affected++;
        }
        report.setAffectedCount(affected);
        report.setWouldAffectCount(affected);
        report.setMessage(String.format(
            "Requeued %d messages into deferred queue (~$%s est.)",
            affected, report.getEstimatedCostUsd()));
        auditService.log("ADMIN_REQUEUE", "MESSAGE", null,
            report.getMessage(), "source=" + normalizedSource + ", statuses=" + statuses);
        return report;
    }

    @Transactional
    public AdminRequeueReport markBacklog(int olderThanDays, boolean dryRun) {
        int safeDays = Math.max(1, Math.min(olderThanDays, 3650));
        LocalDateTime cutoff = LocalDateTime.now().minusDays(safeDays);
        List<Candidate> matches = findBacklogCandidates(cutoff);

        AdminRequeueReport report = baseReport("mark-backlog", dryRun);
        report.setOlderThanDays(safeDays);
        fillCounts(report, matches);

        if (dryRun) {
            report.setWouldAffectCount(matches.size());
            report.setMessage(String.format(
                "Dry run: %d messages would be marked SKIPPED_BACKLOG", matches.size()));
            return report;
        }

        int affected = 0;
        for (Candidate c : matches) {
            if (c.email() != null) {
                c.email().setAnalysisStatus(AnalysisStatus.SKIPPED_BACKLOG);
                emailRepository.save(c.email());
            } else {
                c.whatsApp().setAnalysisStatus(AnalysisStatus.SKIPPED_BACKLOG);
                whatsAppRepository.save(c.whatsApp());
            }
            affected++;
        }
        report.setAffectedCount(affected);
        report.setWouldAffectCount(affected);
        report.setMessage(String.format("Marked %d messages SKIPPED_BACKLOG", affected));
        auditService.log("ADMIN_MARK_BACKLOG", "MESSAGE", null,
            report.getMessage(), "olderThanDays=" + safeDays);
        return report;
    }

    private List<Candidate> findRequeueCandidates(
        String source, List<String> statuses, LocalDateTime since, int limit
    ) {
        List<Candidate> all = new ArrayList<>();
        int pageSize = 500;
        if (!"WHATSAPP".equals(source)) {
            for (int page = 0; page < 20 && all.size() < limit * 4; page++) {
                var batch = emailRepository.findByIngestedAtGreaterThanEqualOrderByIngestedAtDesc(
                    since, PageRequest.of(page, pageSize));
                if (batch.isEmpty()) break;
                for (EmailMessageRecord m : batch) {
                    if (AnalysisStatus.matchesStatusFilter(m.getAnalysisStatus(), statuses)) {
                        all.add(Candidate.email(m));
                    }
                }
                if (batch.size() < pageSize) break;
            }
        }
        if (!"EMAIL".equals(source)) {
            for (int page = 0; page < 20 && all.size() < limit * 4; page++) {
                var batch = whatsAppRepository.findByIngestedAtGreaterThanEqualOrderByIngestedAtDesc(
                    since, PageRequest.of(page, pageSize));
                if (batch.isEmpty()) break;
                for (WhatsAppMessageRecord m : batch) {
                    if (AnalysisStatus.matchesStatusFilter(m.getAnalysisStatus(), statuses)) {
                        all.add(Candidate.whatsApp(m));
                    }
                }
                if (batch.size() < pageSize) break;
            }
        }
        all.sort(Comparator.comparing(Candidate::ingestedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        if (all.size() > limit) {
            return new ArrayList<>(all.subList(0, limit));
        }
        return all;
    }

    private List<Candidate> findBacklogCandidates(LocalDateTime cutoff) {
        List<Candidate> all = new ArrayList<>();
        int pageSize = 500;
        for (int page = 0; page < 40; page++) {
            var batch = emailRepository.findByIngestedAtLessThanOrderByIngestedAtAsc(
                cutoff, PageRequest.of(page, pageSize));
            if (batch.isEmpty()) break;
            for (EmailMessageRecord m : batch) {
                if (AnalysisStatus.isMarkableBacklog(m.getAnalysisStatus())) {
                    all.add(Candidate.email(m));
                }
            }
            if (batch.size() < pageSize) break;
        }
        for (int page = 0; page < 40; page++) {
            var batch = whatsAppRepository.findByIngestedAtLessThanOrderByIngestedAtAsc(
                cutoff, PageRequest.of(page, pageSize));
            if (batch.isEmpty()) break;
            for (WhatsAppMessageRecord m : batch) {
                if (AnalysisStatus.isMarkableBacklog(m.getAnalysisStatus())) {
                    all.add(Candidate.whatsApp(m));
                }
            }
            if (batch.size() < pageSize) break;
        }
        return all;
    }

    private IncomingMessage prepare(IncomingMessage raw) {
        IncomingMessage copy = new IncomingMessage();
        copy.setSource(raw.getSource());
        copy.setSenderEmail(raw.getSenderEmail());
        copy.setSenderPhone(raw.getSenderPhone());
        copy.setSenderName(raw.getSenderName());
        copy.setSubject(raw.getSubject());
        copy.setContent(contentExtractService.prepareForAnalysis(raw));
        copy.setReceivedAt(raw.getReceivedAt());
        copy.setRawId(raw.getRawId());
        copy.setHasMedia(raw.isHasMedia());
        return copy;
    }

    private BigDecimal averageRecentAnalyzedCost() {
        List<BigDecimal> costs = new ArrayList<>();
        costs.addAll(emailRepository.findRecentAnalyzedCosts(PageRequest.of(0, 50)));
        costs.addAll(whatsAppRepository.findRecentAnalyzedCosts(PageRequest.of(0, 50)));
        if (costs.isEmpty()) return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        BigDecimal sum = costs.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(costs.size()), 6, RoundingMode.HALF_UP)
            .setScale(4, RoundingMode.HALF_UP);
    }

    private static AdminRequeueReport baseReport(String action, boolean dryRun) {
        AdminRequeueReport report = new AdminRequeueReport();
        report.setAction(action);
        report.setDryRun(dryRun);
        return report;
    }

    private static void fillCounts(AdminRequeueReport report, List<Candidate> matches) {
        report.setMatchedCount(matches.size());
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        Map<String, Integer> bySource = new LinkedHashMap<>();
        for (Candidate c : matches) {
            byStatus.merge(c.status(), 1, Integer::sum);
            bySource.merge(c.sourceLabel(), 1, Integer::sum);
        }
        report.setByStatus(byStatus);
        report.setBySource(bySource);
    }

    static List<String> parseStatuses(String statusesCsv) {
        if (statusesCsv == null || statusesCsv.isBlank()) {
            return new ArrayList<>(DEFAULT_REQUEUE_STATUSES);
        }
        Set<String> set = Arrays.stream(statusesCsv.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(s -> s.toUpperCase(Locale.ROOT))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        return new ArrayList<>(set);
    }

    static String normalizeSource(String source) {
        if (source == null || source.isBlank() || "ALL".equalsIgnoreCase(source)) return "ALL";
        if ("WA".equalsIgnoreCase(source) || "WHATSAPP".equalsIgnoreCase(source)) return "WHATSAPP";
        if ("EMAIL".equalsIgnoreCase(source) || "EXCHANGE".equalsIgnoreCase(source)) return "EMAIL";
        return "ALL";
    }

    private record Candidate(
        Long recordId,
        String status,
        LocalDateTime ingestedAt,
        String sourceLabel,
        IncomingMessage message,
        EmailMessageRecord email,
        WhatsAppMessageRecord whatsApp
    ) {
        static Candidate email(EmailMessageRecord m) {
            IncomingMessage msg = new IncomingMessage();
            msg.setSource("exchange");
            msg.setSenderEmail(m.getSenderEmail());
            msg.setSenderName(m.getSenderName());
            msg.setSubject(m.getSubject());
            msg.setContent(m.getBodyText());
            msg.setRawId(m.getExternalId());
            msg.setReceivedAt(m.getReceivedAt() != null ? m.getReceivedAt() : m.getIngestedAt());
            return new Candidate(m.getId(), m.getAnalysisStatus(), m.getIngestedAt(), "EMAIL", msg, m, null);
        }

        static Candidate whatsApp(WhatsAppMessageRecord m) {
            IncomingMessage msg = new IncomingMessage();
            msg.setSource("whatsapp");
            msg.setSenderPhone(m.getSenderPhone());
            msg.setSenderName(m.getSenderName());
            msg.setContent(m.getBodyText());
            msg.setRawId(m.getExternalId());
            msg.setHasMedia(m.isHasMedia());
            msg.setReceivedAt(m.getReceivedAt() != null ? m.getReceivedAt() : m.getIngestedAt());
            return new Candidate(m.getId(), m.getAnalysisStatus(), m.getIngestedAt(), "WHATSAPP", msg, null, m);
        }
    }
}
