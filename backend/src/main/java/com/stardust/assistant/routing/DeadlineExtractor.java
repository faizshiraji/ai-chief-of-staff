package com.stardust.assistant.routing;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Regex + calendar parsing for EN / Bangla digits / Banglish deadline phrases (Asia/Dhaka).
 */
@Service
public class DeadlineExtractor {

    public static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");

    private static final Map<Character, Character> BN_DIGITS = Map.of(
        '০', '0', '১', '1', '২', '2', '৩', '3', '৪', '4',
        '৫', '5', '৬', '6', '৭', '7', '৮', '8', '৯', '9'
    );

    private static final Map<String, Integer> WEEKDAYS = weekdayMap();

    private static final Pattern BY_DATE = Pattern.compile(
        "(?i)\\b(?:by|before|deadline|due|tarikh|তারিখ)\\s*[:\\-]?\\s*"
            + "(\\d{1,2})[\\/\\.\\-](\\d{1,2})(?:[\\/\\.\\-](\\d{2,4}))?");

    private static final Pattern RELATIVE = Pattern.compile(
        "(?i)\\b(aj|ajke|aaj|kal|kalke|porshu|parshu|today|tomorrow|day after tomorrow)\\b");

    private static final Pattern WEEKDAY = Pattern.compile(
        "(?i)\\b(shombar|sombar|mongolbar|budhbar|brihospotibar|brihospoti|shukrobar|shonibar|robibar|"
            + "monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b");

    private static final Pattern IN_N_DAYS = Pattern.compile(
        "(?i)\\bin\\s+(\\d{1,2})\\s+days?\\b");

    public record Deadline(LocalDateTime at, String label, int reminderMinutes) {}

    public Optional<Deadline> extract(String text, LocalDateTime reference) {
        if (text == null || text.isBlank()) return Optional.empty();
        String normalized = normalizeDigits(text);
        ZonedDateTime now = (reference != null ? reference : LocalDateTime.now())
            .atZone(DHAKA);

        Matcher by = BY_DATE.matcher(normalized);
        if (by.find()) {
            int d = Integer.parseInt(by.group(1));
            int m = Integer.parseInt(by.group(2));
            int y = by.group(3) != null ? Integer.parseInt(by.group(3)) : now.getYear();
            if (y < 100) y += 2000;
            LocalDate date = LocalDate.of(y, m, d);
            LocalDateTime at = date.atTime(18, 0);
            return Optional.of(new Deadline(at, "Deadline " + date, minutesUntil(now, at.atZone(DHAKA))));
        }

        Matcher rel = RELATIVE.matcher(normalized);
        if (rel.find()) {
            String token = rel.group(1).toLowerCase(Locale.ROOT);
            LocalDate base = now.toLocalDate();
            LocalDate target = switch (token) {
                case "aj", "ajke", "aaj", "today" -> base;
                case "kal", "kalke", "tomorrow" -> base.plusDays(1);
                case "porshu", "parshu", "day after tomorrow" -> base.plusDays(2);
                default -> base;
            };
            LocalDateTime at = target.atTime(18, 0);
            return Optional.of(new Deadline(at, capitalize(token), minutesUntil(now, at.atZone(DHAKA))));
        }

        Matcher wd = WEEKDAY.matcher(normalized);
        if (wd.find()) {
            Integer dow = WEEKDAYS.get(wd.group(1).toLowerCase(Locale.ROOT));
            if (dow != null) {
                LocalDate target = nextOrSame(now.toLocalDate(), dow);
                LocalDateTime at = target.atTime(18, 0);
                return Optional.of(new Deadline(at, "By " + wd.group(1), minutesUntil(now, at.atZone(DHAKA))));
            }
        }

        Matcher inN = IN_N_DAYS.matcher(normalized);
        if (inN.find()) {
            int n = Integer.parseInt(inN.group(1));
            LocalDateTime at = now.toLocalDate().plusDays(n).atTime(18, 0);
            return Optional.of(new Deadline(at, "In " + n + " days", minutesUntil(now, at.atZone(DHAKA))));
        }

        return Optional.empty();
    }

    static String normalizeDigits(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            sb.append(BN_DIGITS.getOrDefault(c, c));
        }
        return sb.toString();
    }

    private static int minutesUntil(ZonedDateTime now, ZonedDateTime target) {
        long mins = java.time.Duration.between(now, target).toMinutes();
        return (int) Math.max(15, Math.min(mins, 60 * 24 * 30));
    }

    private static LocalDate nextOrSame(LocalDate from, int isoDow) {
        int diff = isoDow - from.getDayOfWeek().getValue();
        if (diff < 0) diff += 7;
        return from.plusDays(diff == 0 ? 7 : diff);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static Map<String, Integer> weekdayMap() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("shombar", 1); m.put("sombar", 1); m.put("monday", 1);
        m.put("mongolbar", 2); m.put("tuesday", 2);
        m.put("budhbar", 3); m.put("wednesday", 3);
        m.put("brihospotibar", 4); m.put("brihospoti", 4); m.put("thursday", 4);
        m.put("shukrobar", 5); m.put("friday", 5);
        m.put("shonibar", 6); m.put("saturday", 6);
        m.put("robibar", 7); m.put("sunday", 7);
        return m;
    }
}
