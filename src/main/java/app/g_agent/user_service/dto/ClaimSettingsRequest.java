package app.g_agent.user_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ClaimSettingsRequest(
		boolean remindersEnabled,
		@Min(1) @Max(3650) int reminderAfterDays,
		@Min(1) @Max(3650) Integer retentionDays) {
}
