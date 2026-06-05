package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.connector.MessageDedupService;
import com.stardust.assistant.connector.MessageProcessor;
import com.stardust.assistant.dto.IncomingMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Polls Exchange mailbox via IMAP using credentials stored in exchange_settings.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeConnector {

    private final ExchangeSettingsService settingsService;
    private final ExchangeMailService mailService;
    private final MessageProcessor messageProcessor;
    private final MessageDedupService dedupService;

    @Scheduled(fixedDelayString = "${exchange.poll.interval-ms:60000}")
    public void pollNewEmails() {
        ExchangeSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            log.debug("Exchange not configured or disabled");
            return;
        }

        try {
            List<IncomingMessage> messages = mailService.fetchUnreadMessages(settings);

            for (IncomingMessage incoming : messages) {
                String msgId = "exchange:" + incoming.getRawId();
                if (dedupService.isProcessed(msgId)) continue;

                messageProcessor.processAndAnalyze(incoming);
                dedupService.markProcessed(msgId, 7);
            }

            settingsService.markSuccess();
        } catch (Exception e) {
            log.error("Exchange polling error: {}", e.getMessage());
            settingsService.markError(ExchangeAuthHelper.formatError(e));
        }
    }
}
