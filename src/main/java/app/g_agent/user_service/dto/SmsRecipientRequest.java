package app.g_agent.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SmsRecipientRequest(
		@Size(max = 100) String firstName,
		@Size(max = 100) String lastName,
		@Size(max = 100) String middleName,
		@NotBlank @Size(max = 20) String mobile) {
}
