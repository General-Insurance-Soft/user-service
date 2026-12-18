package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CalendarEventRequest(
		@NotNull Long calendarId,
		@NotBlank @Size(max = 160) String title,
		@Size(max = 4000) String description,
		@NotNull CalendarEventCategory category,
		@NotNull LocalDateTime startAt,
		@NotNull LocalDateTime endAt,
		boolean allDay,
		@Size(max = 1024) String recurrenceRule) {
}
