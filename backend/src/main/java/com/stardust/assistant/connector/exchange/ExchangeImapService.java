package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.search.FlagTerm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

@Service
@Slf4j
public class ExchangeImapService {

    private static final int BODY_LIMIT = 500;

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

    public List<IncomingMessage> fetchUnreadMessages(ExchangeSettings settings) throws MessagingException {
        MessagingException last = null;
        for (String user : ExchangeAuthHelper.imapUsernameVariants(settings)) {
            try {
                return fetchWithUser(settings, user);
            } catch (MessagingException e) {
                last = e;
                log.debug("IMAP fetch failed ({}): {}", user, e.getMessage());
            }
        }
        throw last != null ? last : new MessagingException("IMAP fetch failed");
    }

    private List<IncomingMessage> fetchWithUser(ExchangeSettings settings, String user) throws MessagingException {
        List<IncomingMessage> result = new ArrayList<>();
        Store store = openStore(settings, user);
        try {
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_ONLY);

            Message[] messages = inbox.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
            int start = Math.max(0, messages.length - 25);
            for (int i = messages.length - 1; i >= start; i--) {
                IncomingMessage msg = parseMessage(messages[i]);
                if (msg != null) result.add(msg);
            }
        } finally {
            store.close();
        }
        return result;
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

    private IncomingMessage parseMessage(Message message) {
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

            IncomingMessage incoming = new IncomingMessage();
            incoming.setSource("exchange");
            incoming.setSenderEmail(senderEmail);
            incoming.setSenderName(senderName);
            incoming.setSubject(subject);
            incoming.setContent(subject + ": " + body);
            incoming.setRawId(String.valueOf(message.getMessageNumber()) + "-" + message.getSentDate().getTime());
            incoming.setReceivedAt(LocalDateTime.now());
            return incoming;
        } catch (Exception e) {
            log.warn("Failed to parse IMAP message: {}", e.getMessage());
            return null;
        }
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
