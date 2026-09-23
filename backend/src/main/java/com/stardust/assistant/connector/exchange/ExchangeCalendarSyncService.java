package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeCalendarSyncService {

    private final ExchangeSettingsService settingsService;
    private final ExchangeSettingsRepository settingsRepository;
    private final ExchangeEwsService ewsService;
    private final ExchangeCalendarEventWriter eventWriter;
    private final ContactRepository contactRepository;

    @Value("${exchange.calendar.past-days:30}")
    private int pastDays;

    @Value("${exchange.calendar.future-days:120}")
    private int futureDays;

    public record SyncResult(boolean success, int synced, int totalFetched, String mailbox, String message) {}

    public SyncResult syncNow() {
        ExchangeSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            return new SyncResult(false, 0, 0, null, "Exchange is not enabled or missing credentials");
        }
        if (settings.getConnectionType() != null
            && !"EWS".equalsIgnoreCase(settings.getConnectionType())) {
            return new SyncResult(false, 0, 0, settings.getEmail(),
                "Calendar sync requires EWS connection type");
        }

        String mailbox = settings.getEmail().trim().toLowerCase(Locale.ROOT);
        LocalDateTime from = LocalDateTime.now().minusDays(pastDays);
        LocalDateTime to = LocalDateTime.now().plusDays(futureDays);

        try {
            List<ExchangeAppointmentDto> appointments =
                ewsService.fetchCalendarAppointments(settings, from, to);
            Map<String, Contact> contactsByEmail = indexContactsByEmail();

            int synced = 0;
            for (ExchangeAppointmentDto appointment : appointments) {
                if (eventWriter.upsert(mailbox, appointment, contactsByEmail)) {
                    synced++;
                }
            }

            markCalendarSyncSuccess(settings);

            log.info("Exchange calendar sync for {}: {} of {} appointment(s) upserted",
                mailbox, synced, appointments.size());
            return new SyncResult(true, synced, appointments.size(), mailbox,
                "Synced " + synced + " calendar event(s) from " + mailbox);
        } catch (Exception e) {
            String error = ExchangeAuthHelper.formatError(e);
            markCalendarSyncError(settings, error);
            log.error("Exchange calendar sync failed for {}: {}", mailbox, error);
            return new SyncResult(false, 0, 0, mailbox, error);
        }
    }

    @Transactional
    protected void markCalendarSyncSuccess(ExchangeSettings settings) {
        settings.setCalendarLastSyncAt(LocalDateTime.now());
        settings.setCalendarLastError(null);
        settingsRepository.save(settings);
    }

    @Transactional
    protected void markCalendarSyncError(ExchangeSettings settings, String error) {
        settings.setCalendarLastError(error);
        settingsRepository.save(settings);
    }

    private Map<String, Contact> indexContactsByEmail() {
        Map<String, Contact> byEmail = new LinkedHashMap<>();
        for (Contact contact : contactRepository.findByActiveTrue()) {
            if (contact.getEmail() != null && !contact.getEmail().isBlank()) {
                byEmail.putIfAbsent(contact.getEmail().trim().toLowerCase(Locale.ROOT), contact);
            }
        }
        return byEmail;
    }
}
