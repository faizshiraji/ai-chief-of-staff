package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import lombok.extern.slf4j.Slf4j;
import microsoft.exchange.webservices.data.core.ExchangeService;
import microsoft.exchange.webservices.data.core.enumeration.misc.ExchangeVersion;
import microsoft.exchange.webservices.data.core.enumeration.property.WellKnownFolderName;
import microsoft.exchange.webservices.data.core.service.item.EmailMessage;
import microsoft.exchange.webservices.data.core.service.item.Item;
import microsoft.exchange.webservices.data.core.service.schema.EmailMessageSchema;
import microsoft.exchange.webservices.data.core.service.schema.ItemSchema;
import microsoft.exchange.webservices.data.core.PropertySet;
import microsoft.exchange.webservices.data.property.complex.EmailAddress;
import microsoft.exchange.webservices.data.search.FindItemsResults;
import microsoft.exchange.webservices.data.search.ItemView;
import microsoft.exchange.webservices.data.search.filter.SearchFilter;
import org.springframework.stereotype.Service;

import java.net.Authenticator;
import java.net.PasswordAuthentication;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class ExchangeEwsService {

    private static final int BODY_LIMIT = 500;

    private static final PropertySet MESSAGE_PROPS = new PropertySet(
        ItemSchema.Subject,
        ItemSchema.Body,
        ItemSchema.DateTimeReceived,
        EmailMessageSchema.From,
        EmailMessageSchema.IsRead
    );

    public void testConnection(ExchangeSettings settings) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                service.findItems(WellKnownFolderName.Inbox, new ItemView(1));
                log.info("EWS connected using {}", attempt.label());
                return;
            } catch (Exception e) {
                last = e;
                log.debug("EWS attempt failed ({}): {}", attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS connection failed");
    }

    public List<IncomingMessage> fetchUnreadMessages(ExchangeSettings settings) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                return fetchWithService(service);
            } catch (Exception e) {
                last = e;
                log.debug("EWS fetch failed ({}): {}", attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS fetch failed");
    }

    private List<IncomingMessage> fetchWithService(ExchangeService service) throws Exception {
        SearchFilter unread = new SearchFilter.IsEqualTo(EmailMessageSchema.IsRead, false);
        FindItemsResults<Item> results = service.findItems(
            WellKnownFolderName.Inbox, unread, new ItemView(25));

        List<IncomingMessage> messages = new ArrayList<>();
        for (Item item : results.getItems()) {
            item.load(MESSAGE_PROPS);
            if (item instanceof EmailMessage email) {
                IncomingMessage msg = parseEmail(email);
                if (msg != null) messages.add(msg);
            }
        }
        return messages;
    }

    private ExchangeService buildService(ExchangeSettings settings,
                                         ExchangeAuthHelper.CredentialAttempt attempt) throws Exception {
        installAuthenticator(attempt);

        ExchangeService service = new ExchangeService(ExchangeVersion.Exchange2010_SP2);
        service.setCredentials(ExchangeAuthHelper.toWebCredentials(attempt));

        URI ewsUrl = ExchangeAuthHelper.buildEwsUrl(settings);
        if (ewsUrl != null) {
            service.setUrl(ewsUrl);
        } else {
            service.autodiscoverUrl(settings.getEmail());
        }
        return service;
    }

    private void installAuthenticator(ExchangeAuthHelper.CredentialAttempt attempt) {
        Authenticator.setDefault(new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                String user = attempt.domain() != null && !attempt.domain().isBlank()
                    ? attempt.domain() + "\\" + attempt.username()
                    : attempt.username();
                return new PasswordAuthentication(user, attempt.password().toCharArray());
            }
        });
    }

    private IncomingMessage parseEmail(EmailMessage email) {
        try {
            String subject = email.getSubject() != null ? email.getSubject() : "(no subject)";
            String body = email.getBody() != null ? email.getBody().toString() : "";
            body = body.replaceAll("\\s+", " ").trim();
            if (body.length() > BODY_LIMIT) body = body.substring(0, BODY_LIMIT) + "...";

            String senderEmail = "";
            String senderName = "Unknown";
            EmailAddress from = email.getFrom();
            if (from != null) {
                senderEmail = from.getAddress() != null ? from.getAddress() : "";
                senderName = from.getName() != null ? from.getName() : senderEmail;
            }

            IncomingMessage incoming = new IncomingMessage();
            incoming.setSource("exchange");
            incoming.setSenderEmail(senderEmail);
            incoming.setSenderName(senderName);
            incoming.setSubject(subject);
            incoming.setContent(subject + ": " + body);
            incoming.setRawId(email.getId().getUniqueId());
            incoming.setReceivedAt(LocalDateTime.now());
            return incoming;
        } catch (Exception e) {
            log.warn("Failed to parse EWS email: {}", e.getMessage());
            return null;
        }
    }
}
