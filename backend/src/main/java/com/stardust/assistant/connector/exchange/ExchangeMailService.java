package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeMailService {

    private final ExchangeEwsService ewsService;
    private final ExchangeImapService imapService;

    public int getInboxTotalCount(ExchangeSettings settings) throws Exception {
        if (isEws(settings)) {
            return ewsService.getInboxTotalCount(settings);
        }
        return -1;
    }

    public int getSentTotalCount(ExchangeSettings settings) throws Exception {
        if (isEws(settings)) {
            return ewsService.getSentTotalCount(settings);
        }
        return -1;
    }

    public void testConnection(ExchangeSettings settings) throws Exception {
        if (isEws(settings)) {
            try {
                ewsService.testConnection(settings);
                return;
            } catch (Exception e) {
                if (canFallbackToImap(settings)) {
                    log.warn("EWS test failed ({}), trying IMAP fallback", e.getMessage());
                    imapService.testConnection(settings);
                    return;
                }
                throw e;
            }
        }
        imapService.testConnection(settings);
    }

    public InboxFetchPage fetchInboxSyncPage(ExchangeSettings settings, String syncState, int limit)
        throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchInboxSyncPage(settings, syncState, limit);
        }
        return imapService.fetchInboxPage(settings, 0, limit);
    }

    public InboxFetchPage fetchSentSyncPage(ExchangeSettings settings, String syncState, int limit)
        throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchSentSyncPage(settings, syncState, limit);
        }
        return imapService.fetchSentPage(settings, 0, limit);
    }

    public InboxFetchPage fetchInboxByOffset(ExchangeSettings settings, int offset, int limit) throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchInboxByOffset(settings, offset, limit);
        }
        return imapService.fetchInboxPage(settings, offset, limit);
    }

    public InboxFetchPage fetchInboxPage(
        ExchangeSettings settings,
        int offset,
        LocalDateTime cursor,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchInboxPage(settings, cursor, rangeStart, rangeEnd, limit);
        }
        return imapService.fetchInboxPage(settings, offset, limit);
    }

    public InboxFetchPage fetchSentPage(
        ExchangeSettings settings,
        int offset,
        LocalDateTime cursor,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchSentPage(settings, cursor, rangeStart, rangeEnd, limit);
        }
        return imapService.fetchSentPage(settings, offset, limit);
    }

    private boolean canFallbackToImap(ExchangeSettings settings) {
        String host = settings.getImapHost();
        if (host != null && !host.isBlank()) return true;
        return settings.getExchangeServer() != null && !settings.getExchangeServer().isBlank();
    }

    private boolean isEws(ExchangeSettings settings) {
        return settings.getConnectionType() == null
            || "EWS".equalsIgnoreCase(settings.getConnectionType());
    }
}
