package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.SmsTemplateRequest;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.SmsTemplate;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.SmsTemplateRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class SmsTemplateServiceTest {

	@Mock
	private SmsTemplateRepository templateRepository;
	@Mock
	private ContextService contextService;
	@Mock
	private SmsSettingsRepository settingsRepository;
	@Mock
	private HttpServletRequest servletRequest;

	private SmsTemplateService service;

	@BeforeEach
	void setUp() {
		service = new SmsTemplateService(templateRepository, contextService, settingsRepository);
		Organization organization = new Organization();
		organization.setId(7L);
		User user = new User();
		user.setId(5L);
		user.setOrganization(organization);
		when(contextService.getCurrentUser(servletRequest)).thenReturn(user);
	}

	@Test
	void rejectsTemplateNamesThatDifferOnlyByCase() {
		when(templateRepository.existsByOrganizationIdAndNameIgnoreCase(7L, "Welcome"))
				.thenReturn(true);

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.createTemplate(servletRequest,
						new SmsTemplateRequest(" Welcome ", "Hello", "General")));

		assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
		verify(templateRepository, never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void rejectsRenamingATemplateToAnotherTemplatesName() {
		SmsTemplate template = new SmsTemplate();
		template.setId(3L);
		template.setOrganizationId(7L);
		when(templateRepository.findByIdAndOrganizationId(3L, 7L)).thenReturn(Optional.of(template));
		when(templateRepository.existsByOrganizationIdAndNameIgnoreCaseAndIdNot(7L, "Welcome", 3L))
				.thenReturn(true);

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.updateTemplate(servletRequest, 3L,
						new SmsTemplateRequest("Welcome", "Hello", "General")));

		assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
		verify(templateRepository, never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void rejectsDeletingTemplateUsedByReminders() {
		SmsTemplate template = new SmsTemplate();
		when(templateRepository.findByIdAndOrganizationId(3L, 7L)).thenReturn(Optional.of(template));
		when(settingsRepository.existsByOrganizationIdAndBirthdayTemplateIdOrOrganizationIdAndPolicyExpiryTemplateId(
				7L, 3L, 7L, 3L)).thenReturn(true);
		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> service.deleteTemplate(servletRequest, 3L));
		assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
		verify(templateRepository, never()).delete(template);
	}
}
