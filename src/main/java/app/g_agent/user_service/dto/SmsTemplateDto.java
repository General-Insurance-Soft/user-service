package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record SmsTemplateDto(
		Long id,
		String name,
		String message,
		String category,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {
}
