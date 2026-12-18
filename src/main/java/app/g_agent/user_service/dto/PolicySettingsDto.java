package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record PolicySettingsDto(
		Long id,
		boolean expiryRemindersEnabled,
		int firstAlertDaysBefore,
		int reminderIntervalDays,
		int maximumAlerts,
		boolean smsEnabled,
		Integer retentionDays,
		LocalDateTime updatedAt) {
}
