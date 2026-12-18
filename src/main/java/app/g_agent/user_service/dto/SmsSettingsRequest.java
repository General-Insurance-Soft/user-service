package app.g_agent.user_service.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SmsSettingsRequest(
		boolean enabled,
		@NotBlank @Size(max = 64) String timeZone,
		@NotNull LocalTime sendWindowStart,
		@NotNull LocalTime sendWindowEnd,
		@NotNull List<@NotNull DayOfWeek> blockedDays,
		boolean sendOnPublicHolidays,
		boolean sendOnCalendarEvents,
		boolean birthdayMessagesEnabled,
		boolean policyExpiryRemindersEnabled,
		@Min(1) @Max(365) int policyExpiryDaysBefore,
		boolean lowCreditAlertsEnabled,
		@Min(0) @Max(10000000) int lowCreditThreshold,
		@Pattern(regexp = "^$|^\\+[1-9][0-9]{7,14}$", message = "Use an international phone number, for example +254700000000")
		@Size(max = 20) String creditAlertPhone,
		@Min(1) @Max(3650) Integer retentionDays) {
}
