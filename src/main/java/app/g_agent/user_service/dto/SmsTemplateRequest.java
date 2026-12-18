package app.g_agent.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SmsTemplateRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 1600) String message,
		@NotBlank @Size(max = 40) String category) {
}
