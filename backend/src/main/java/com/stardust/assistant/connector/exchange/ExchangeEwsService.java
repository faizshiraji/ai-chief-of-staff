package com.stardust.assistant.connector.exchange;

import com.stardust.assistant.dto.IncomingMessage;
import com.stardust.assistant.message.MailDirection;
import com.stardust.assistant.message.MailFolder;
import lombok.extern.slf4j.Slf4j;
import microsoft.exchange.webservices.data.core.ExchangeService;
import microsoft.exchange.webservices.data.core.enumeration.misc.ExchangeVersion;
import microsoft.exchange.webservices.data.core.enumeration.property.WellKnownFolderName;
import microsoft.exchange.webservices.data.core.enumeration.service.SyncFolderItemsScope;
import microsoft.exchange.webservices.data.core.enumeration.sync.ChangeType;
import microsoft.exchange.webservices.data.core.service.folder.Folder;
import microsoft.exchange.webservices.data.core.service.item.Appointment;
import microsoft.exchange.webservices.data.core.service.item.EmailMessage;
import microsoft.exchange.webservices.data.core.service.item.Item;
import microsoft.exchange.webservices.data.core.service.schema.AppointmentSchema;
import microsoft.exchange.webservices.data.core.service.schema.EmailMessageSchema;
import microsoft.exchange.webservices.data.core.service.schema.ItemSchema;
import microsoft.exchange.webservices.data.property.complex.Attendee;
import microsoft.exchange.webservices.data.property.complex.AttendeeCollection;
import microsoft.exchange.webservices.data.property.complex.EmailAddressCollection;
import microsoft.exchange.webservices.data.search.CalendarView;
import microsoft.exchange.webservices.data.core.PropertySet;
import microsoft.exchange.webservices.data.property.complex.EmailAddress;
import microsoft.exchange.webservices.data.property.complex.FolderId;
import microsoft.exchange.webservices.data.property.complex.ItemId;
import microsoft.exchange.webservices.data.sync.ChangeCollection;
import microsoft.exchange.webservices.data.sync.ItemChange;
import microsoft.exchange.webservices.data.core.enumeration.search.LogicalOperator;
import microsoft.exchange.webservices.data.core.enumeration.search.SortDirection;
import microsoft.exchange.webservices.data.search.FindItemsResults;
import microsoft.exchange.webservices.data.search.ItemView;
import microsoft.exchange.webservices.data.search.filter.SearchFilter;
import org.springframework.stereotype.Service;

import java.net.Authenticator;
import java.net.PasswordAuthentication;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Slf4j
public class ExchangeEwsService {

    private static final int BODY_LIMIT = 500;

    private static final PropertySet MESSAGE_PROPS = new PropertySet(
        ItemSchema.Subject,
        ItemSchema.Body,
        ItemSchema.DateTimeReceived,
        ItemSchema.DateTimeSent,
        EmailMessageSchema.From,
        EmailMessageSchema.ToRecipients,
        EmailMessageSchema.IsRead
    );

    private static final PropertySet APPOINTMENT_PROPS = new PropertySet(
        ItemSchema.Id,
        ItemSchema.Subject,
        ItemSchema.Body,
        AppointmentSchema.Start,
        AppointmentSchema.End,
        AppointmentSchema.Location,
        AppointmentSchema.IsAllDayEvent,
        AppointmentSchema.RequiredAttendees,
        AppointmentSchema.OptionalAttendees,
        AppointmentSchema.Organizer
    );

    public int getInboxTotalCount(ExchangeSettings settings) throws Exception {
        return getFolderTotalCount(settings, WellKnownFolderName.Inbox, "inbox");
    }

    public int getSentTotalCount(ExchangeSettings settings) throws Exception {
        return getFolderTotalCount(settings, WellKnownFolderName.SentItems, "sent");
    }

    private int getFolderTotalCount(ExchangeSettings settings, WellKnownFolderName folder, String label)
        throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                Folder bound = Folder.bind(service, folder);
                return bound.getTotalCount();
            } catch (Exception e) {
                last = e;
                log.debug("EWS {} count failed ({}): {}", label, attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS " + label + " count failed");
    }

    /** Fetch the real DateTimeReceived from Exchange for a stored message (used after DB migration). */
    public LocalDateTime fetchMessageReceivedAt(ExchangeSettings settings, String itemUniqueId) throws Exception {
        if (itemUniqueId == null || itemUniqueId.isBlank()) {
            return null;
        }
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                ItemId itemId = new ItemId(itemUniqueId);
                EmailMessage email = EmailMessage.bind(service, itemId);
                email.load(new PropertySet(ItemSchema.DateTimeReceived));
                return toLocalDateTime(email.getDateTimeReceived());
            } catch (Exception e) {
                last = e;
                log.debug("EWS received-at fetch failed ({}): {}", attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS received-at fetch failed");
    }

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

    /** Full inbox enumeration via SyncFolderItems — returns every normal item in the inbox. */
    public InboxFetchPage fetchInboxSyncPage(ExchangeSettings settings, String syncState, int limit)
        throws Exception {
        return fetchFolderSyncPage(settings, WellKnownFolderName.Inbox, MailFolder.INBOX, syncState, limit);
    }

    public InboxFetchPage fetchSentSyncPage(ExchangeSettings settings, String syncState, int limit)
        throws Exception {
        return fetchFolderSyncPage(settings, WellKnownFolderName.SentItems, MailFolder.SENT, syncState, limit);
    }

    private InboxFetchPage fetchFolderSyncPage(
        ExchangeSettings settings,
        WellKnownFolderName folder,
        String mailFolder,
        String syncState,
        int limit
    ) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                return fetchSyncWithService(service, folder, mailFolder, syncState, limit);
            } catch (Exception e) {
                last = e;
                log.debug("EWS {} sync fetch failed ({}): {}", mailFolder, attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS " + mailFolder + " sync fetch failed");
    }

    /** Unfiltered offset paging — reliable for the newest ~1000 inbox items (EWS offset cap). */
    public InboxFetchPage fetchInboxByOffset(ExchangeSettings settings, int offset, int limit) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                return fetchByOffsetWithService(service, WellKnownFolderName.Inbox, MailFolder.INBOX, offset, limit);
            } catch (Exception e) {
                last = e;
                log.debug("EWS offset fetch failed ({}): {}", attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS offset fetch failed");
    }

    public List<ExchangeAppointmentDto> fetchCalendarAppointments(
        ExchangeSettings settings,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd
    ) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                return fetchCalendarWithService(service, rangeStart, rangeEnd);
            } catch (Exception e) {
                last = e;
                log.debug("EWS calendar fetch failed ({}): {}", attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS calendar fetch failed");
    }

    public InboxFetchPage fetchInboxPage(
        ExchangeSettings settings,
        LocalDateTime beforeReceivedAt,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        return fetchFolderPage(
            settings, WellKnownFolderName.Inbox, MailFolder.INBOX,
            beforeReceivedAt, rangeStart, rangeEnd, limit);
    }

    public InboxFetchPage fetchSentPage(
        ExchangeSettings settings,
        LocalDateTime beforeReceivedAt,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        return fetchFolderPage(
            settings, WellKnownFolderName.SentItems, MailFolder.SENT,
            beforeReceivedAt, rangeStart, rangeEnd, limit);
    }

    private InboxFetchPage fetchFolderPage(
        ExchangeSettings settings,
        WellKnownFolderName folder,
        String mailFolder,
        LocalDateTime beforeReceivedAt,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        Exception last = null;
        for (ExchangeAuthHelper.CredentialAttempt attempt : ExchangeAuthHelper.credentialAttempts(settings)) {
            try {
                ExchangeService service = buildService(settings, attempt);
                return fetchWithService(
                    service, folder, mailFolder, beforeReceivedAt, rangeStart, rangeEnd, limit);
            } catch (Exception e) {
                last = e;
                log.debug("EWS {} fetch failed ({}): {}", mailFolder, attempt.label(), e.getMessage());
            }
        }
        throw last != null ? last : new Exception("EWS " + mailFolder + " fetch failed");
    }

    private List<ExchangeAppointmentDto> fetchCalendarWithService(
        ExchangeService service,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd
    ) throws Exception {
        CalendarView view = new CalendarView(toDate(rangeStart), toDate(rangeEnd));
        view.setPropertySet(PropertySet.IdOnly);

        FindItemsResults<Appointment> results = service.findAppointments(
            WellKnownFolderName.Calendar, view);

        List<ExchangeAppointmentDto> appointments = new ArrayList<>();
        for (Appointment item : results.getItems()) {
            try {
                Appointment appointment = Appointment.bind(service, item.getId());
                appointment.load(APPOINTMENT_PROPS);
                ExchangeAppointmentDto dto = parseAppointment(appointment);
                if (dto != null) {
                    appointments.add(dto);
                }
            } catch (Exception e) {
                log.debug("Skipping calendar item: {}", e.getMessage());
            }
        }
        log.info("EWS calendar: fetched {} appointment(s) between {} and {}",
            appointments.size(), rangeStart, rangeEnd);
        return appointments;
    }

    private ExchangeAppointmentDto parseAppointment(Appointment appointment) throws Exception {
        if (appointment.getId() == null) return null;

        String title = appointment.getSubject();
        if (title == null || title.isBlank()) {
            title = "(No title)";
        }

        String body = appointment.getBody() != null ? appointment.getBody().toString() : "";
        body = body.replaceAll("\\s+", " ").trim();
        if (body.length() > 1000) {
            body = body.substring(0, 1000) + "...";
        }

        LocalDateTime start = toLocalDateTime(appointment.getStart());
        LocalDateTime end = appointment.getEnd() != null ? toLocalDateTime(appointment.getEnd()) : null;

        ExchangeAppointmentDto.Builder builder = ExchangeAppointmentDto.builder()
            .externalId(appointment.getId().getUniqueId())
            .title(title.trim())
            .description(body.isBlank() ? null : body)
            .location(appointment.getLocation())
            .startAt(start)
            .endAt(end)
            .allDay(appointment.getIsAllDayEvent());

        addAttendees(builder, appointment.getRequiredAttendees());
        addAttendees(builder, appointment.getOptionalAttendees());
        if (appointment.getOrganizer() != null) {
            builder.attendeeEmail(appointment.getOrganizer().getAddress());
        }

        return builder.build();
    }

    private static void addAttendees(ExchangeAppointmentDto.Builder builder, AttendeeCollection attendees) {
        if (attendees == null) return;
        for (Attendee attendee : attendees.getItems()) {
            if (attendee != null && attendee.getAddress() != null) {
                builder.attendeeEmail(attendee.getAddress());
            }
        }
    }

    private InboxFetchPage fetchSyncWithService(
        ExchangeService service,
        WellKnownFolderName folder,
        String mailFolder,
        String syncState,
        int limit
    ) throws Exception {
        int pageSize = Math.max(1, limit);
        // SyncFolderItems only accepts IdOnly — load full properties per item afterward.
        ChangeCollection<ItemChange> changes = service.syncFolderItems(
            new FolderId(folder),
            PropertySet.IdOnly,
            null,
            pageSize,
            SyncFolderItemsScope.NormalItems,
            syncState);

        List<IncomingMessage> messages = new ArrayList<>();
        for (ItemChange change : changes) {
            if (change.getChangeType() != ChangeType.Create
                && change.getChangeType() != ChangeType.Update) {
                continue;
            }
            Item item = change.getItem();
            if (item == null || item.getId() == null) continue;
            try {
                EmailMessage email = EmailMessage.bind(service, item.getId());
                email.load(MESSAGE_PROPS);
                IncomingMessage msg = parseEmail(email, mailFolder);
                if (msg != null) {
                    messages.add(msg);
                }
            } catch (Exception e) {
                log.debug("Skipping item during sync: {}", e.getMessage());
            }
        }

        return new InboxFetchPage(
            messages, 0, null, changes.getMoreChangesAvailable(), changes.getSyncState());
    }

    private InboxFetchPage fetchByOffsetWithService(
        ExchangeService service,
        WellKnownFolderName folder,
        String mailFolder,
        int offset,
        int limit
    ) throws Exception {
        int pageSize = Math.max(1, limit);
        ItemView view = new ItemView(pageSize, offset);
        view.getOrderBy().add(ItemSchema.DateTimeReceived, SortDirection.Descending);

        FindItemsResults<Item> results = service.findItems(folder, view);
        int rawCount = results.getItems().size();
        List<IncomingMessage> messages = parseItems(results.getItems(), mailFolder);
        if (offset == 0 && rawCount != messages.size()) {
            log.info("EWS {} offset page: {} raw items, {} parsed as email",
                mailFolder, rawCount, messages.size());
        }
        int nextOffset = offset + rawCount;
        LocalDateTime oldest = oldestReceivedAt(results.getItems());
        boolean more = results.isMoreAvailable() && nextOffset < 1000;
        return new InboxFetchPage(messages, nextOffset, oldest, more);
    }

    private InboxFetchPage fetchWithService(
        ExchangeService service,
        WellKnownFolderName folder,
        String mailFolder,
        LocalDateTime beforeReceivedAt,
        LocalDateTime rangeStart,
        LocalDateTime rangeEnd,
        int limit
    ) throws Exception {
        int pageSize = Math.max(1, limit);
        ItemView view = new ItemView(pageSize);
        view.getOrderBy().add(ItemSchema.DateTimeReceived, SortDirection.Descending);

        SearchFilter.SearchFilterCollection filters =
            new SearchFilter.SearchFilterCollection(LogicalOperator.And);
        if (rangeStart != null) {
            filters.add(new SearchFilter.IsGreaterThanOrEqualTo(
                ItemSchema.DateTimeReceived, toDate(rangeStart)));
        }
        LocalDateTime upper = beforeReceivedAt != null ? beforeReceivedAt : rangeEnd;
        if (upper != null) {
            filters.add(new SearchFilter.IsLessThan(
                ItemSchema.DateTimeReceived, toDate(upper)));
        }

        FindItemsResults<Item> results = filters.getCount() > 0
            ? service.findItems(folder, filters, view)
            : service.findItems(folder, view);

        List<Item> rawItems = results.getItems();
        List<IncomingMessage> messages = parseItems(rawItems, mailFolder);
        LocalDateTime oldest = oldestReceivedAt(rawItems);
        boolean more = !rawItems.isEmpty();
        return new InboxFetchPage(messages, 0, oldest, more);
    }

    private LocalDateTime oldestReceivedAt(List<Item> items) throws Exception {
        if (items.isEmpty()) return null;
        Item last = items.get(items.size() - 1);
        last.load(MESSAGE_PROPS);
        Date received = last.getDateTimeReceived();
        return received != null ? toLocalDateTime(received) : null;
    }

    private List<IncomingMessage> parseItems(Iterable<Item> items, String mailFolder) throws Exception {
        List<IncomingMessage> messages = new ArrayList<>();
        for (Item item : items) {
            item.load(MESSAGE_PROPS);
            if (item instanceof EmailMessage email) {
                IncomingMessage msg = parseEmail(email, mailFolder);
                if (msg != null) {
                    messages.add(msg);
                }
            } else {
                log.debug("Skipping non-email {} item: class={}",
                    mailFolder, item.getClass().getSimpleName());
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

    private IncomingMessage parseEmail(EmailMessage email, String mailFolder) {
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

            boolean sent = MailFolder.isSent(mailFolder);
            Date when = sent ? email.getDateTimeSent() : email.getDateTimeReceived();
            if (when == null) {
                when = email.getDateTimeReceived() != null
                    ? email.getDateTimeReceived()
                    : email.getDateTimeSent();
            }

            IncomingMessage incoming = new IncomingMessage();
            incoming.setSource("exchange");
            incoming.setSenderEmail(senderEmail);
            incoming.setSenderName(senderName);
            incoming.setSubject(subject);
            incoming.setContent(subject + ": " + body);
            incoming.setRawId(email.getId().getUniqueId());
            incoming.setReceivedAt(toLocalDateTime(when));
            incoming.setFolder(sent ? MailFolder.SENT : MailFolder.INBOX);
            incoming.setDirection(sent ? MailDirection.OUTBOUND : MailDirection.INBOUND);
            incoming.setToEmails(formatToEmails(email.getToRecipients()));
            return incoming;
        } catch (Exception e) {
            log.warn("Failed to parse EWS email: {}", e.getMessage());
            return null;
        }
    }

    private static String formatToEmails(EmailAddressCollection recipients) {
        if (recipients == null) return null;
        Set<String> emails = new LinkedHashSet<>();
        try {
            for (EmailAddress addr : recipients) {
                if (addr == null || addr.getAddress() == null || addr.getAddress().isBlank()) continue;
                emails.add(addr.getAddress().trim().toLowerCase(Locale.ROOT));
            }
        } catch (Exception ignored) {
            return null;
        }
        if (emails.isEmpty()) return null;
        String joined = String.join(",", emails);
        return joined.length() <= 512 ? joined : joined.substring(0, 512);
    }

    private static LocalDateTime toLocalDateTime(Date date) {
        if (date == null) return LocalDateTime.now();
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(date.getTime()), ZoneId.systemDefault());
    }

    private static Date toDate(LocalDateTime dateTime) {
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }
}
