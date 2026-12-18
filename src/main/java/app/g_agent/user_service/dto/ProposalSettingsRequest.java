package app.g_agent.user_service.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ProposalSettingsRequest(
		@Min(1) @Max(3650) Integer retentionDays) {
}
