package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.connector.MessageDedupService;
import com.stardust.assistant.connector.MessageProcessor;
import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.EmailMessageRepository;
import com.stardust.assistant.message.MessageStoreService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Polls Exchange mailbox and ingests Inbox + Sent Items (read and unread).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeConnector {

    private final ExchangeSettingsService settingsService;
    private final ExchangeMailService mailService;
    private final MessageProcessor messageProcessor;
    private final MessageDedupService dedupService;
    private final MessageStoreService messageStore;
    private final EmailMessageRepository emailRepository;

    @Value("${exchange.poll.batch-size:200}")
    private int pollBatchSize;

    @Value("${exchange.backfill.pages-per-poll:5}")
    private int pagesPerPoll;

    private volatile String syncState;
    private volatile boolean backfillComplete;

    private volatile String sentSyncState;
    private volatile boolean sentBackfillComplete;

    @PostConstruct
    void resumeBackfillFromDatabase() {
        startFullBackfill("Resuming mail backfill");
    }

    @Scheduled(fixedDelayString = "${exchange.poll.interval-ms:60000}")
    public void pollNewEmails() {
        ExchangeSettings settings = settingsService.getActiveSettings();
        if (settings == null) {
            log.debug("Exchange not configured or disabled");
            return;
        }

        try {
            pollInbox(settings);
            pollSent(settings);
            settingsService.markSuccess();
        } catch (Exception e) {
            log.error("Exchange polling error: {}", e.getMessage());
            settingsService.markError(ExchangeAuthHelper.formatError(e));
        }
    }

    private void pollInbox(ExchangeSettings settings) throws Exception {
        if (!backfillComplete) {
            int totalIngested = 0;
            for (int page = 0; page < pagesPerPoll; page++) {
                InboxFetchPage batch = mailService.fetchInboxSyncPage(settings, syncState, pollBatchSize);
                int ingested = ingestMessages(batch.messages(), true);
                totalIngested += ingested;
                syncState = batch.nextSyncState();

                if (!batch.moreAvailable()) {
                    backfillComplete = true;
                    syncState = null;
                    log.info("Exchange inbox backfill complete — {} total in DB",
                        emailRepository.count());
                    break;
                }
            }
            if (!backfillComplete) {
                log.info("Exchange inbox backfill progress: ingested={} this cycle, dbTotal={}",
                    totalIngested, emailRepository.count());
            }
        } else {
            LocalDateTime now = LocalDateTime.now();
            InboxFetchPage page = mailService.fetchInboxPage(
                settings, 0, null, now.minusDays(7), now, pollBatchSize);
            int ingested = ingestMessages(page.messages(), false);
            if (ingested > 0) {
                log.info("Exchange inbox poll ingested {} new message(s)", ingested);
            }
        }
    }

    private void pollSent(ExchangeSettings settings) throws Exception {
        if (!sentBackfillComplete) {
            int totalIngested = 0;
            for (int page = 0; page < pagesPerPoll; page++) {
                InboxFetchPage batch = mailService.fetchSentSyncPage(settings, sentSyncState, pollBatchSize);
                int ingested = ingestMessages(batch.messages(), true);
                totalIngested += ingested;
                sentSyncState = batch.nextSyncState();

                if (!batch.moreAvailable()) {
                    sentBackfillComplete = true;
                    sentSyncState = null;
                    log.info("Exchange sent backfill complete — {} total emails in DB",
                        emailRepository.count());
                    break;
                }
            }
            if (!sentBackfillComplete) {
                log.info("Exchange sent backfill progress: ingested={} this cycle, dbTotal={}",
                    totalIngested, emailRepository.count());
            }
        } else {
            LocalDateTime now = LocalDateTime.now();
            InboxFetchPage page = mailService.fetchSentPage(
                settings, 0, null, now.minusDays(7), now, pollBatchSize);
            int ingested = ingestMessages(page.messages(), false);
            if (ingested > 0) {
                log.info("Exchange sent poll ingested {} new message(s)", ingested);
            }
        }
    }

    public void resetBackfill() {
        startFullBackfill("Exchange mail backfill reset");
    }

    public record MailSyncSnapshot(long dbTotal, Integer serverTotal) {}

    /** Schedules a full Inbox + Sent backfill and returns current DB vs inbox server counts. */
    public MailSyncSnapshot scheduleInboxSync() {
        resetBackfill();
        long dbTotal = emailRepository.count();
        Integer serverTotal = null;
        try {
            ExchangeSettings settings = settingsService.getActiveSettings();
            if (settings != null) {
                int inbox = mailService.getInboxTotalCount(settings);
                int sent = -1;
                try {
                    sent = mailService.getSentTotalCount(settings);
                } catch (Exception e) {
                    log.debug("Could not read Exchange sent total: {}", e.getMessage());
                }
                serverTotal = sent >= 0 ? inbox + sent : inbox;
            }
        } catch (Exception e) {
            log.debug("Could not read Exchange mailbox totals: {}", e.getMessage());
        }
        return new MailSyncSnapshot(dbTotal, serverTotal);
    }

    private void startFullBackfill(String reason) {
        backfillComplete = false;
        syncState = null;
        sentBackfillComplete = false;
        sentSyncState = null;
        long dbTotal = emailRepository.count();
        log.info("{} — dbTotal={}", reason, dbTotal);
        try {
            ExchangeSettings settings = settingsService.getActiveSettings();
            if (settings != null) {
                int inboxTotal = mailService.getInboxTotalCount(settings);
                int sentTotal = -1;
                try {
                    sentTotal = mailService.getSentTotalCount(settings);
                } catch (Exception e) {
                    log.debug("Could not read Exchange sent total: {}", e.getMessage());
                }
                log.info("Exchange reports inbox={} sent={} item(s) on server, {} in DB",
                    inboxTotal, sentTotal >= 0 ? sentTotal : "?", dbTotal);
            }
        } catch (Exception e) {
            log.debug("Could not read Exchange mailbox totals: {}", e.getMessage());
        }
    }

    private int ingestMessages(List<IncomingMessage> messages, boolean backfill) {
        int ingested = 0;
        for (IncomingMessage incoming : messages) {
            String msgId = "exchange:" + incoming.getRawId();
            if (messageStore.alreadyStored(incoming)) {
                if (backfill && messageStore.refreshReceivedAtIfStored(incoming)) {
                    ingested++;
                }
                dedupService.markProcessed(msgId, 7);
                continue;
            }
            if (!backfill && dedupService.isProcessed(msgId)) continue;

            boolean saved = backfill
                ? messageProcessor.ingestOnly(incoming)
                : saveAndAnalyze(incoming);
            if (saved) {
                dedupService.markProcessed(msgId, 7);
                ingested++;
            }
        }
        return ingested;
    }

    private boolean saveAndAnalyze(IncomingMessage incoming) {
        if (messageStore.alreadyStored(incoming)) return false;
        messageProcessor.processAndAnalyze(incoming);
        return messageStore.alreadyStored(incoming);
    }
}
