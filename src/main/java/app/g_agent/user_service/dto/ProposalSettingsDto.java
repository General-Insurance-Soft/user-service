package app.g_agent.user_service.dto;

import java.time.LocalDateTime;

public record ProposalSettingsDto(Long id, Integer retentionDays, LocalDateTime updatedAt) {
}
