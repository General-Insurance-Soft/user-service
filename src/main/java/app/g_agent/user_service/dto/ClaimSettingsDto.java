package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record ClaimSettingsDto(
		Long id,
		boolean remindersEnabled,
		int reminderAfterDays,
		Integer retentionDays,
		LocalDateTime updatedAt) {
}
