package app.g_agent.user_service.dto;

import java.util.List;

public record NotificationInboxDto(List<SystemNotificationDto> notifications, List<String> warnings) {
}
