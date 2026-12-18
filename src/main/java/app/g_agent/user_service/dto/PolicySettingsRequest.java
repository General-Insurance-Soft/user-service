package app.g_agent.user_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record PolicySettingsRequest(
		boolean expiryRemindersEnabled,
		@Min(1) @Max(365) int firstAlertDaysBefore,
		@Min(1) @Max(365) int reminderIntervalDays,
		@Min(1) @Max(100) int maximumAlerts,
		boolean smsEnabled,
		@Min(1) @Max(3650) Integer retentionDays) {
}
