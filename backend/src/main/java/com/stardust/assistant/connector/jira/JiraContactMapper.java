package com.stardust.assistant.connector.jira;

import com.stardust.assistant.contact.Contact;
import com.stardust.assistant.contact.ContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class JiraContactMapper {

    private final ContactRepository contactRepository;

    public Optional<Contact> mapAssignee(String assigneeAccountId, String assigneeEmail) {
        if (assigneeAccountId != null && !assigneeAccountId.isBlank()) {
            Optional<Contact> byAccount = contactRepository
                .findFirstByActiveTrueAndJiraAccountIdIgnoreCase(assigneeAccountId.trim());
            if (byAccount.isPresent()) return byAccount;
        }
        if (assigneeEmail != null && !assigneeEmail.isBlank()) {
            return contactRepository.findFirstByActiveTrueAndEmailIgnoreCase(assigneeEmail.trim());
        }
        return Optional.empty();
    }
}
