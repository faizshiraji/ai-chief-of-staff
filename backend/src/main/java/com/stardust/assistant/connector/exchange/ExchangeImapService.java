package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.MailFolder;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

@Service
@Slf4j
public class ExchangeImapService {

    private static final int BODY_LIMIT = 500;
    private static final String[] SENT_FOLDER_CANDIDATES = {
        "Sent Items", "Sent", "INBOX.Sent", "INBOX.Sent Items"
    };

    public void testConnection(ExchangeSettings settings) throws MessagingException {
        MessagingException last = null;
        for (String user : ExchangeAuthHelper.imapUsernameVariants(settings)) {
            try (Store store = openStore(settings, user)) {
                store.getFolder("INBOX").open(Folder.READ_ONLY);
                log.info("IMAP connected as {}", user);
                return;
            } catch (MessagingException e) {
                last = e;
                log.debug("IMAP attempt failed ({}): {}", user, e.getMessage());
            }
        }
        throw last != null ? last : new MessagingException("IMAP connection failed");
    }

    public InboxFetchPage fetchInboxPage(ExchangeSettings settings, int offset, int limit)
        throws MessagingException {
        return fetchFolderPage(settings, "INBOX", MailFolder.INBOX, offset, limit);
    }

    public InboxFetchPage fetchSentPage(ExchangeSettings settings, int offset, int limit)
        throws MessagingException {
        MessagingException last = null;
        for (String user : ExchangeAuthHelper.imapUsernameVariants(settings)) {
            try (Store store = openStore(settings, user)) {
                Folder sent = openSentFolder(store);
                if (sent == null) {
                    throw new MessagingException("No Sent folder found");
                }
                return fetchFromOpenFolder(sent, MailFolder.SENT, offset, limit);
            } catch (MessagingException e) {
                last = e;
                log.debug("IMAP sent fetch failed ({}): {}", user, e.getMessage());
            }
        }
        throw last != null ? last : new MessagingException("IMAP sent fetch failed");
    }

    private InboxFetchPage fetchFolderPage(
        ExchangeSettings settings,
        String folderName,
        String mailFolder,
        int offset,
        int limit
    ) throws MessagingException {
        MessagingException last = null;
        for (String user : ExchangeAuthHelper.imapUsernameVariants(settings)) {
            try {
                return fetchWithUser(settings, user, folderName, mailFolder, offset, limit);
            } catch (MessagingException e) {
                last = e;
                log.debug("IMAP {} fetch failed ({}): {}", mailFolder, user, e.getMessage());
            }
        }
        throw last != null ? last : new MessagingException("IMAP " + mailFolder + " fetch failed");
    }

    private InboxFetchPage fetchWithUser(
        ExchangeSettings settings,
        String user,
        String folderName,
        String mailFolder,
        int offset,
        int limit
    ) throws MessagingException {
        Store store = openStore(settings, user);
        try {
            Folder folder = store.getFolder(folderName);
            folder.open(Folder.READ_ONLY);
            return fetchFromOpenFolder(folder, mailFolder, offset, limit);
        } finally {
            store.close();
        }
    }

    private InboxFetchPage fetchFromOpenFolder(Folder folder, String mailFolder, int offset, int limit)
        throws MessagingException {
        List<IncomingMessage> result = new ArrayList<>();
        int total = folder.getMessageCount();
        if (total == 0) {
            return new InboxFetchPage(result, offset, null, false);
        }

        int safeOffset = Math.max(0, offset);
        int safeLimit = Math.max(1, limit);
        int endNum = Math.max(1, total - safeOffset);
        int startNum = Math.max(1, endNum - safeLimit + 1);
        Message[] messages = folder.getMessages(startNum, endNum);
        for (int i = messages.length - 1; i >= 0; i--) {
            IncomingMessage msg = parseMessage(messages[i], folder, mailFolder);
            if (msg != null) result.add(msg);
        }
        int nextOffset = offset + result.size();
        boolean more = !result.isEmpty();
        return new InboxFetchPage(result, nextOffset, null, more);
    }

    private Folder openSentFolder(Store store) throws MessagingException {
        for (String name : SENT_FOLDER_CANDIDATES) {
            Folder folder = store.getFolder(name);
            if (folder != null && folder.exists()) {
                folder.open(Folder.READ_ONLY);
                return folder;
            }
        }
        return null;
    }

    private Date messageTimestamp(Message message, boolean sent) {
        try {
            if (sent) {
                Date sentDate = message.getSentDate();
                if (sentDate != null) return sentDate;
            }
            Date received = message.getReceivedDate();
            if (received != null) return received;
            return message.getSentDate();
        } catch (MessagingException e) {
            return new Date(0);
        }
    }

    private Store openStore(ExchangeSettings settings, String username) throws MessagingException {
        String host = resolveImapHost(settings);
        Properties props = new Properties();
        props.put("mail.store.protocol", "imap");
        props.put("mail.imap.host", host);
        props.put("mail.imap.port", String.valueOf(settings.getImapPort()));
        props.put("mail.imap.ssl.enable", String.valueOf(settings.isUseSsl()));
        props.put("mail.imap.connectiontimeout", "15000");
        props.put("mail.imap.timeout", "15000");
        props.put("mail.imap.auth", "true");

        Session session = Session.getInstance(props);
        Store store = session.getStore("imap");
        store.connect(host, settings.getImapPort(), username, settings.getPassword());
        return store;
    }

    private String resolveImapHost(ExchangeSettings settings) {
        if (settings.getImapHost() != null && !settings.getImapHost().isBlank()) {
            return settings.getImapHost().trim();
        }
        if (settings.getExchangeServer() != null && !settings.getExchangeServer().isBlank()) {
            return settings.getExchangeServer().trim();
        }
        throw new IllegalArgumentException("IMAP host is required");
    }

    private IncomingMessage parseMessage(Message message, Folder folder, String mailFolder) {
        try {
            Address[] from = message.getFrom();
            String senderEmail = "";
            String senderName = "Unknown";
            if (from != null && from.length > 0 && from[0] instanceof InternetAddress addr) {
                senderEmail = addr.getAddress() != null ? addr.getAddress() : "";
                senderName = addr.getPersonal() != null ? addr.getPersonal() : senderEmail;
            }

            String subject = message.getSubject() != null ? message.getSubject() : "(no subject)";
            String body = extractText(message);
            if (body.length() > BODY_LIMIT) {
                body = body.substring(0, BODY_LIMIT) + "...";
            }

            boolean sent = MailFolder.isSent(mailFolder);
            IncomingMessage incoming = new IncomingMessage();
            incoming.setSource("exchange");
            incoming.setSenderEmail(senderEmail);
            incoming.setSenderName(senderName);
            incoming.setSubject(subject);
            incoming.setContent(subject + ": " + body);
            incoming.setRawId(resolveRawId(message, folder, sent));
            incoming.setReceivedAt(toLocalDateTime(messageTimestamp(message, sent)));
            incoming.setFolder(sent ? MailFolder.SENT : MailFolder.INBOX);
            incoming.setDirection(sent ? MailDirection.OUTBOUND : MailDirection.INBOUND);
            incoming.setToEmails(formatToEmails(message.getRecipients(Message.RecipientType.TO)));
            return incoming;
        } catch (Exception e) {
            log.warn("Failed to parse IMAP message: {}", e.getMessage());
            return null;
        }
    }

    private String resolveRawId(Message message, Folder folder, boolean sent) throws MessagingException {
        String prefix = sent ? "sent:" : "";
        if (folder instanceof UIDFolder uidFolder) {
            return prefix + "uid:" + uidFolder.getUID(message);
        }
        Date sentDate = message.getSentDate();
        long sentMs = sentDate != null ? sentDate.getTime() : 0L;
        return prefix + message.getMessageNumber() + "-" + sentMs;
    }

    private static String formatToEmails(Address[] recipients) {
        if (recipients == null || recipients.length == 0) return null;
        Set<String> emails = new LinkedHashSet<>();
        for (Address address : recipients) {
            if (address instanceof InternetAddress ia && ia.getAddress() != null && !ia.getAddress().isBlank()) {
                emails.add(ia.getAddress().trim().toLowerCase(Locale.ROOT));
            }
        }
        if (emails.isEmpty()) return null;
        String joined = String.join(",", emails);
        return joined.length() <= 512 ? joined : joined.substring(0, 512);
    }

    private static LocalDateTime toLocalDateTime(Date date) {
        if (date == null) return LocalDateTime.now();
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(date.getTime()), ZoneId.systemDefault());
    }

    private String extractText(Message message) throws Exception {
        Object content = message.getContent();
        if (content instanceof String text) {
            return text.replaceAll("\\s+", " ").trim();
        }
        if (content instanceof Multipart multipart) {
            return extractFromMultipart(multipart);
        }
        return "";
    }

    private String extractFromMultipart(Multipart multipart) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.isMimeType("text/plain")) {
                return part.getContent().toString().replaceAll("\\s+", " ").trim();
            }
        }
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if (part.isMimeType("text/html")) {
                return part.getContent().toString().replaceAll("<[^>]+>", " ")
                    .replaceAll("\\s+", " ").trim();
            }
        }
        return "";
    }
}
