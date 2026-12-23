package app.g_agent.user_service.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PolicyExpiryReminderDto(
		Long id,
		@JsonProperty("contact_id") Long contactId,
		@JsonProperty("policy_number") String policyNumber,
		@JsonProperty("end_date") LocalDate endDate) {
}
