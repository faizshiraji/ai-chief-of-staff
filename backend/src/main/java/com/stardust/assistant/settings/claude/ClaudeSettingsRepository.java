package com.stardust.assistant.settings.claude;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaudeSettingsRepository extends JpaRepository<ClaudeSettings, Long> {
}
