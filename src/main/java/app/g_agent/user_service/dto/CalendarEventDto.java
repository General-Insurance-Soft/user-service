package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record CalendarEventDto(
		String id,
		Long calendarId,
		String countryCode,
		String countryName,
		String title,
		String description,
		CalendarEventCategory category,
		LocalDateTime startAt,
		LocalDateTime endAt,
		LocalDateTime seriesStartAt,
		LocalDateTime seriesEndAt,
		String recurrenceRule,
		String timeZone,
		boolean allDay,
		boolean builtIn,
		LocalDateTime updatedAt) {
}
