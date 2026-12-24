package app.g_agent.user_service.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record NotificationReadRequest(
		@NotEmpty @Size(max = 1000) List<@NotBlank @Size(max = 200) String> keys) {
}
