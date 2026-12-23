package app.g_agent.user_service.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ContactReminderPageDto(List<ContactReminderDto> contacts, int totalPages) {
}
