package com.stardust.assistant.routing;

import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.WhatsAppMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class RoutingStatsService {

    private final EmailMessageRepository emailRepository;
    private final WhatsAppMessageRepository whatsAppRepository;

    public RoutingStatsDto stats(int days) {
        int window = Math.max(1, Math.min(days, 365));
        LocalDateTime start = LocalDate.now().minusDays(window - 1L).atStartOfDay();

        Map<String, RoutingStatsDto.DayRow> byDay = new TreeMap<>();
        for (int i = 0; i < window; i++) {
            String day = LocalDate.now().minusDays(window - 1L - i).toString();
            RoutingStatsDto.DayRow row = new RoutingStatsDto.DayRow();
            row.setDay(day);
            byDay.put(day, row);
        }

        mergeRouted(byDay, emailRepository.countRoutedByDaySince(start));
        mergeRouted(byDay, whatsAppRepository.countRoutedByDaySince(start));
        mergeCost(byDay, emailRepository.sumLlmCostByDaySince(start));
        mergeCost(byDay, whatsAppRepository.sumLlmCostByDaySince(start));
        mergeAgreement(byDay, emailRepository.shadowAgreementByDaySince(start));
        mergeAgreement(byDay, whatsAppRepository.shadowAgreementByDaySince(start));

        RoutingStatsDto dto = new RoutingStatsDto();
        dto.setDays(window);
        dto.getDaysSeries().addAll(byDay.values());

        Map<String, Long> totals = new LinkedHashMap<>();
        BigDecimal totalCost = BigDecimal.ZERO;
        long compared = 0;
        long urgOk = 0;
        long actOk = 0;
        for (RoutingStatsDto.DayRow row : byDay.values()) {
            for (Map.Entry<String, Long> e : row.getByRoutedTo().entrySet()) {
                totals.merge(e.getKey(), e.getValue(), Long::sum);
            }
            totalCost = totalCost.add(row.getLlmCostUsd() != null ? row.getLlmCostUsd() : BigDecimal.ZERO);
            if (row.getShadowCompared() != null) {
                compared += row.getShadowCompared();
                urgOk += row.getShadowUrgencyAgree() != null ? row.getShadowUrgencyAgree() : 0;
                actOk += row.getShadowActionAgree() != null ? row.getShadowActionAgree() : 0;
            }
        }
        dto.setTotalsByRoutedTo(totals);
        dto.setTotalLlmCostUsd(totalCost.setScale(6, RoundingMode.HALF_UP));
        dto.setAgreement(buildAgreement(compared, urgOk, actOk));
        return dto;
    }

    static RoutingStatsDto.AgreementStats buildAgreement(long compared, long urgOk, long actOk) {
        RoutingStatsDto.AgreementStats a = new RoutingStatsDto.AgreementStats();
        a.setCompared(compared);
        a.setUrgencyAgree(urgOk);
        a.setActionAgree(actOk);
        a.setUrgencyRate(compared == 0 ? 0.0 : roundRate(urgOk, compared));
        a.setActionRate(compared == 0 ? 0.0 : roundRate(actOk, compared));
        return a;
    }

    private static double roundRate(long num, long den) {
        return BigDecimal.valueOf(num)
            .divide(BigDecimal.valueOf(den), 4, RoundingMode.HALF_UP)
            .doubleValue();
    }

    private static void mergeRouted(Map<String, RoutingStatsDto.DayRow> byDay, List<Object[]> rows) {
        for (Object[] row : rows) {
            String day = asDay(row[0]);
            if (day == null) continue;
            RoutingStatsDto.DayRow target = byDay.computeIfAbsent(day, d -> {
                RoutingStatsDto.DayRow r = new RoutingStatsDto.DayRow();
                r.setDay(d);
                return r;
            });
            String routed = row[1] != null ? row[1].toString() : "UNKNOWN";
            long n = ((Number) row[2]).longValue();
            target.getByRoutedTo().merge(routed, n, Long::sum);
        }
    }

    private static void mergeCost(Map<String, RoutingStatsDto.DayRow> byDay, List<Object[]> rows) {
        for (Object[] row : rows) {
            String day = asDay(row[0]);
            if (day == null) continue;
            RoutingStatsDto.DayRow target = byDay.computeIfAbsent(day, d -> {
                RoutingStatsDto.DayRow r = new RoutingStatsDto.DayRow();
                r.setDay(d);
                return r;
            });
            BigDecimal cost = toDecimal(row[1]);
            target.setLlmCostUsd(target.getLlmCostUsd().add(cost));
        }
    }

    private static void mergeAgreement(Map<String, RoutingStatsDto.DayRow> byDay, List<Object[]> rows) {
        for (Object[] row : rows) {
            String day = asDay(row[0]);
            if (day == null) continue;
            RoutingStatsDto.DayRow target = byDay.computeIfAbsent(day, d -> {
                RoutingStatsDto.DayRow r = new RoutingStatsDto.DayRow();
                r.setDay(d);
                return r;
            });
            long compared = ((Number) row[1]).longValue();
            long urg = ((Number) row[2]).longValue();
            long act = ((Number) row[3]).longValue();
            target.setShadowCompared((target.getShadowCompared() == null ? 0 : target.getShadowCompared()) + compared);
            target.setShadowUrgencyAgree((target.getShadowUrgencyAgree() == null ? 0 : target.getShadowUrgencyAgree()) + urg);
            target.setShadowActionAgree((target.getShadowActionAgree() == null ? 0 : target.getShadowActionAgree()) + act);
        }
    }

    private static String asDay(Object value) {
        if (value == null) return null;
        if (value instanceof java.sql.Date d) return d.toLocalDate().toString();
        if (value instanceof LocalDate d) return d.toString();
        if (value instanceof LocalDateTime d) return d.toLocalDate().toString();
        String s = value.toString();
        return s.length() >= 10 ? s.substring(0, 10) : s;
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal bd) return bd;
        return new BigDecimal(value.toString());
    }
}
