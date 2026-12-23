package app.g_agent.user_service.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ContactReminderDto(
		Long id,
		@JsonProperty("first_name") String firstName,
		@JsonProperty("second_name") String secondName,
		@JsonProperty("last_name") String lastName,
		String phone,
		@JsonProperty("date_of_birth") LocalDate dateOfBirth) {
}
