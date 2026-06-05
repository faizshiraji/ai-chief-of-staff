package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeMailService {

    private final ExchangeEwsService ewsService;
    private final ExchangeImapService imapService;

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

    public List<IncomingMessage> fetchUnreadMessages(ExchangeSettings settings) throws Exception {
        if (isEws(settings)) {
            return ewsService.fetchUnreadMessages(settings);
        }
        return imapService.fetchUnreadMessages(settings);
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
