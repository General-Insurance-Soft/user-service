package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import app.g_agent.user_service.dto.ProposalSettingsRequest;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.OrganizationWorkflowSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.OrganizationWorkflowSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class OrganizationWorkflowSettingsServiceTest {

	@Mock
	private OrganizationWorkflowSettingsRepository settingsRepository;
	@Mock
	private ContextService contextService;
	@Mock
	private HttpServletRequest request;

	private OrganizationWorkflowSettingsService service;
	private User user;

	@BeforeEach
	void setUp() {
		service = new OrganizationWorkflowSettingsService(settingsRepository, contextService);
		Organization organization = new Organization();
		organization.setId(42L);
		user = new User();
		user.setId(7L);
		user.setOrganization(organization);
		when(contextService.getCurrentUser(request)).thenReturn(user);
	}

	@Test
	void createsProposalSettingsForCurrentOrganization() {
		when(settingsRepository.findByOrganizationId(42L)).thenReturn(Optional.empty());
		when(settingsRepository.save(any(OrganizationWorkflowSettings.class))).thenAnswer(invocation -> {
			OrganizationWorkflowSettings settings = invocation.getArgument(0);
			settings.setId(15L);
			return settings;
		});

		var result = service.createProposalSettings(request, new ProposalSettingsRequest(null));

		ArgumentCaptor<OrganizationWorkflowSettings> settingsCaptor =
				ArgumentCaptor.forClass(OrganizationWorkflowSettings.class);
		verify(settingsRepository).save(settingsCaptor.capture());
		assertEquals(42L, settingsCaptor.getValue().getOrganizationId());
		assertEquals(7L, settingsCaptor.getValue().getCreatedBy());
		assertTrue(settingsCaptor.getValue().isProposalConfigured());
		assertEquals(15L, result.id());
		assertNull(result.retentionDays());
	}

	@Test
	void deletionOfOneSectionKeepsOtherConfiguredSections() {
		OrganizationWorkflowSettings settings = new OrganizationWorkflowSettings();
		settings.setId(15L);
		settings.setOrganizationId(42L);
		settings.setPaymentConfigured(true);
		settings.setPaymentReceivedSmsEnabled(true);
		settings.setProposalConfigured(true);
		settings.setProposalRetentionDays(180);
		when(settingsRepository.findByIdAndOrganizationId(15L, 42L)).thenReturn(Optional.of(settings));

		service.deleteProposalSettings(request, 15L);

		assertTrue(settings.isPaymentConfigured());
		assertNull(settings.getProposalRetentionDays());
		verify(settingsRepository).save(settings);
	}
}
