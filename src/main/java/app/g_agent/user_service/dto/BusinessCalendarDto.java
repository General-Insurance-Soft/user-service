package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record BusinessCalendarDto(
		Long id,
		String countryCode,
		String countryName,
		String timeZone,
		boolean defaultCalendar,
		boolean publicHolidaysEnabled,
		LocalDateTime updatedAt) {
}
