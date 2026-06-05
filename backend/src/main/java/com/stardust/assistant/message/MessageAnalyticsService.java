package com.stardust.assistant.message;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class MessageAnalyticsService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;

    public Map<String, Object> buildAnalytics() {
        List<EmailMessageRecord> emails = emailRepository.findAll();
        List<WhatsAppMessageRecord> whatsapp = whatsAppRepository.findAll();

        Map<String, Object> analytics = new LinkedHashMap<>();
        analytics.put("emailCount", emails.size());
        analytics.put("whatsappCount", whatsapp.size());
        analytics.put("totalCount", emails.size() + whatsapp.size());

        analytics.put("urgencyBreakdown", urgencyBreakdown(emails, whatsapp));
        analytics.put("messagesByHour", messagesByHour(emails, whatsapp));
        analytics.put("messagesByDayOfWeek", messagesByDayOfWeek(emails, whatsapp));
        analytics.put("modelUsage", modelUsage(emails, whatsapp));
        analytics.put("costMetrics", costMetrics(emails, whatsapp));
        analytics.put("latencyMetrics", latencyMetrics(emails, whatsapp));
        analytics.put("textMetrics", textMetrics(emails, whatsapp));
        analytics.put("senderPriorityBreakdown", senderPriorityBreakdown(emails, whatsapp));
        analytics.put("analysisStatusBreakdown", analysisStatusBreakdown(emails, whatsapp));

        return analytics;
    }

    private Map<String, Long> urgencyBreakdown(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<String, Long> counts = new TreeMap<>();
        Stream.concat(
            emails.stream().map(e -> e.getUrgency() != null ? e.getUrgency() : "UNKNOWN"),
            wa.stream().map(w -> w.getUrgency() != null ? w.getUrgency() : "UNKNOWN")
        ).forEach(u -> counts.merge(u, 1L, Long::sum));
        return counts;
    }

    private Map<Integer, Long> messagesByHour(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<Integer, Long> counts = new TreeMap<>();
        emails.forEach(e -> counts.merge(e.getHourOfDay(), 1L, Long::sum));
        wa.forEach(w -> counts.merge(w.getHourOfDay(), 1L, Long::sum));
        return counts;
    }

    private Map<Integer, Long> messagesByDayOfWeek(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<Integer, Long> counts = new TreeMap<>();
        emails.forEach(e -> counts.merge(e.getDayOfWeek(), 1L, Long::sum));
        wa.forEach(w -> counts.merge(w.getDayOfWeek(), 1L, Long::sum));
        return counts;
    }

    private Map<String, Long> modelUsage(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<String, Long> counts = new TreeMap<>();
        Stream.concat(
            emails.stream().map(e -> e.getModelUsed() != null ? e.getModelUsed() : "none"),
            wa.stream().map(w -> w.getModelUsed() != null ? w.getModelUsed() : "none")
        ).forEach(m -> counts.merge(m, 1L, Long::sum));
        return counts;
    }

    private Map<String, Object> costMetrics(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        BigDecimal total = Stream.concat(
            emails.stream().map(e -> e.getEstimatedCostUsd() != null ? e.getEstimatedCostUsd() : BigDecimal.ZERO),
            wa.stream().map(w -> w.getEstimatedCostUsd() != null ? w.getEstimatedCostUsd() : BigDecimal.ZERO)
        ).reduce(BigDecimal.ZERO, BigDecimal::add);

        long analyzed = emails.stream().filter(e -> "ANALYZED".equals(getStatus(e))).count()
            + wa.stream().filter(w -> "ANALYZED".equals(getStatus(w))).count();

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("totalCostUsd", total.setScale(4, RoundingMode.HALF_UP));
        metrics.put("avgCostPerMessageUsd", analyzed > 0
            ? total.divide(BigDecimal.valueOf(analyzed), 6, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        metrics.put("totalInputTokens", sumTokens(emails, wa, true, false));
        metrics.put("totalOutputTokens", sumTokens(emails, wa, false, true));
        metrics.put("dailyCostUsd", dailyCostBreakdown(emails, wa));
        return metrics;
    }

    private Map<String, BigDecimal> dailyCostBreakdown(List<EmailMessageRecord> emails,
                                                        List<WhatsAppMessageRecord> wa) {
        Map<String, BigDecimal> daily = new TreeMap<>();
        emails.stream()
            .filter(e -> e.getAnalyzedAt() != null && e.getEstimatedCostUsd() != null)
            .forEach(e -> daily.merge(
                e.getAnalyzedAt().toLocalDate().toString(),
                e.getEstimatedCostUsd(),
                BigDecimal::add));
        wa.stream()
            .filter(w -> w.getAnalyzedAt() != null && w.getEstimatedCostUsd() != null)
            .forEach(w -> daily.merge(
                w.getAnalyzedAt().toLocalDate().toString(),
                w.getEstimatedCostUsd(),
                BigDecimal::add));
        daily.replaceAll((k, v) -> v.setScale(4, RoundingMode.HALF_UP));
        return daily;
    }

    private long sumTokens(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa,
                           boolean input, boolean output) {
        long emailSum = emails.stream()
            .mapToLong(e -> input ? e.getInputTokens() : (output ? e.getOutputTokens() : 0))
            .sum();
        long waSum = wa.stream()
            .mapToLong(w -> input ? w.getInputTokens() : (output ? w.getOutputTokens() : 0))
            .sum();
        return emailSum + waSum;
    }

    private Map<String, Object> latencyMetrics(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        List<Long> latencies = Stream.concat(
            emails.stream().map(EmailMessageRecord::getProcessingLatencyMs),
            wa.stream().map(WhatsAppMessageRecord::getProcessingLatencyMs)
        ).filter(l -> l > 0).collect(Collectors.toList());

        Map<String, Object> metrics = new LinkedHashMap<>();
        if (latencies.isEmpty()) {
            metrics.put("avgMs", 0);
            metrics.put("maxMs", 0);
            metrics.put("minMs", 0);
            return metrics;
        }
        LongSummaryStatistics stats = latencies.stream().mapToLong(Long::longValue).summaryStatistics();
        metrics.put("avgMs", Math.round(stats.getAverage()));
        metrics.put("maxMs", stats.getMax());
        metrics.put("minMs", stats.getMin());
        return metrics;
    }

    private Map<String, Object> textMetrics(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        int totalWords = emails.stream().mapToInt(EmailMessageRecord::getWordCount).sum()
            + wa.stream().mapToInt(WhatsAppMessageRecord::getWordCount).sum();
        int totalLength = emails.stream().mapToInt(EmailMessageRecord::getBodyLength).sum()
            + wa.stream().mapToInt(WhatsAppMessageRecord::getBodyLength).sum();
        int count = emails.size() + wa.size();

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("avgWordCount", count > 0 ? totalWords / count : 0);
        metrics.put("avgBodyLength", count > 0 ? totalLength / count : 0);
        metrics.put("whatsappWithMedia", wa.stream().filter(WhatsAppMessageRecord::isHasMedia).count());
        return metrics;
    }

    private Map<Integer, Long> senderPriorityBreakdown(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<Integer, Long> counts = new TreeMap<>();
        emails.forEach(e -> counts.merge(e.getSenderPriority(), 1L, Long::sum));
        wa.forEach(w -> counts.merge(w.getSenderPriority(), 1L, Long::sum));
        return counts;
    }

    private Map<String, Long> analysisStatusBreakdown(List<EmailMessageRecord> emails, List<WhatsAppMessageRecord> wa) {
        Map<String, Long> counts = new TreeMap<>();
        emails.forEach(e -> counts.merge(getStatus(e), 1L, Long::sum));
        wa.forEach(w -> counts.merge(getStatus(w), 1L, Long::sum));
        return counts;
    }

    private String getStatus(EmailMessageRecord r) {
        return r.getAnalysisStatus() != null ? r.getAnalysisStatus() : "UNKNOWN";
    }

    private String getStatus(WhatsAppMessageRecord r) {
        return r.getAnalysisStatus() != null ? r.getAnalysisStatus() : "UNKNOWN";
    }
}
