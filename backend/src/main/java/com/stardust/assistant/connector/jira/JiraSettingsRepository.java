package com.stardust.assistant.connector.jira;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JiraSettingsRepository extends JpaRepository<JiraSettings, Long> {
}
