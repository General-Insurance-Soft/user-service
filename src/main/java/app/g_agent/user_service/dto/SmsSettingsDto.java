package app.g_agent.user_service.dto;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record SmsSettingsDto(
		Long id,
		boolean enabled,
		String timeZone,
		LocalTime sendWindowStart,
		LocalTime sendWindowEnd,
		List<DayOfWeek> blockedDays,
		boolean sendOnPublicHolidays,
		boolean sendOnCalendarEvents,
		boolean birthdayMessagesEnabled,
		boolean policyExpiryRemindersEnabled,
		int policyExpiryDaysBefore,
		boolean lowCreditAlertsEnabled,
		int lowCreditThreshold,
		String creditAlertPhone,
		Integer retentionDays,
		LocalDateTime updatedAt) {
}
