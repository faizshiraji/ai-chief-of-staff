package com.stardust.assistant.contact;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ContactRepository extends JpaRepository<Contact, Long> {
    List<Contact> findByActiveTrue();

    Optional<Contact> findFirstByActiveTrueAndEmailIgnoreCase(String email);

    Optional<Contact> findFirstByActiveTrueAndJiraAccountIdIgnoreCase(String jiraAccountId);

    @Query("""
        select c from Contact c
        where c.active = true
          and (lower(c.name) like lower(concat('%', :q, '%'))
            or lower(c.email) like lower(concat('%', :q, '%'))
            or lower(c.phone) like lower(concat('%', :q, '%'))
            or lower(c.phones) like lower(concat('%', :q, '%'))
            or lower(c.tags) like lower(concat('%', :q, '%'))
            or lower(c.role) like lower(concat('%', :q, '%')))
        order by c.priority asc, c.name asc
        """)
    List<Contact> search(@Param("q") String q, Pageable pageable);
}
