package app.g_agent.user_service.dto;

public record SmsCampaignRecipientDto(
		Long id,
		String name,
		String mobile,
		String status,
		String providerMessageId,
		String error) {
}
