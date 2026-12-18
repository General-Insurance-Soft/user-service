package app.g_agent.user_service.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public record SmsCampaignDto(
		Long id,
		String name,
		String message,
		String type,
		String status,
		LocalDateTime scheduledAt,
		Instant nextRunAt,
		String timeZone,
		String recurrenceRule,
		Long calendarEventId,
		String calendarEventTitle,
		int recipientCount,
		int sentCount,
		int failedCount,
		LocalDateTime createdAt,
		List<SmsCampaignRecipientDto> recipients) {
}
