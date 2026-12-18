package app.g_agent.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BusinessCalendarRequest(
		@NotBlank @Pattern(regexp = "(?i)^[A-Z]{2}$", message = "Use an ISO 3166-1 alpha-2 country code") String countryCode,
		@NotBlank @Size(max = 64) String timeZone,
		boolean defaultCalendar,
		boolean publicHolidaysEnabled) {
}
