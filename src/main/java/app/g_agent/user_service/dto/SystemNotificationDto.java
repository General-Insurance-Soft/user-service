package app.g_agent.user_service.dto;

public record SystemNotificationDto(
		String key, String title, String summary, String details, String severity, String link) {
}
