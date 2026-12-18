package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record PaymentSettingsDto(Long id, boolean paymentReceivedSmsEnabled, LocalDateTime updatedAt) {
}
