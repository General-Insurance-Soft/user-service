package app.g_agent.user_service.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record SmsCampaignRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 1600) String message,
		@NotEmpty @Size(max = 500) List<@Valid SmsRecipientRequest> recipients,
		LocalDateTime scheduledAt,
		@Size(max = 64) String timeZone,
		@Size(max = 1024) String recurrenceRule,
		Long calendarEventId) {
}
