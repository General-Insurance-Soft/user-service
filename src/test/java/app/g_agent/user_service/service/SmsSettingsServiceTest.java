package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import app.g_agent.user_service.dto.SmsSettingsRequest;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class SmsSettingsServiceTest {

	@Mock
	private SmsSettingsRepository smsSettingsRepository;
	@Mock
	private ContextService contextService;
	@Mock
	private HttpServletRequest request;

	private SmsSettingsService service;
	private User user;

	@BeforeEach
	void setUp() {
		service = new SmsSettingsService(smsSettingsRepository, contextService);
		Organization organization = new Organization();
		organization.setId(42L);
		user = new User();
		user.setId(7L);
		user.setOrganization(organization);
	}

	@Test
	void createsTenantScopedSettingsAndReturnsSavedPreferences() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		when(smsSettingsRepository.existsByOrganizationId(42L)).thenReturn(false);
		when(smsSettingsRepository.save(any(SmsSettings.class))).thenAnswer(invocation -> {
			SmsSettings settings = invocation.getArgument(0);
			settings.setId(9L);
			return settings;
		});
		SmsSettingsRequest settingsRequest = new SmsSettingsRequest(true, " Africa/Nairobi ",
				LocalTime.of(8, 0), LocalTime.of(20, 0), List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
				false, false, false, false, 7, true, 100, "+254700000000", 90);

		var result = service.createSettings(request, settingsRequest);

		ArgumentCaptor<SmsSettings> settingsCaptor = ArgumentCaptor.forClass(SmsSettings.class);
		verify(smsSettingsRepository).save(settingsCaptor.capture());
		SmsSettings storedSettings = settingsCaptor.getValue();
		assertEquals(42L, storedSettings.getOrganizationId());
		assertEquals(7L, storedSettings.getCreatedBy());
		assertEquals("Africa/Nairobi", storedSettings.getTimeZone());
		assertEquals("SATURDAY,SUNDAY", storedSettings.getBlockedDays());
		assertEquals("+254700000000", storedSettings.getCreditAlertPhone());
		assertEquals(9L, result.id());
		assertEquals(List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), result.blockedDays());
		assertFalse(result.sendOnPublicHolidays());
		assertEquals(90, result.retentionDays());
	}

	@Test
	void returnsOnlyCurrentOrganizationSettings() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		SmsSettings settings = new SmsSettings();
		settings.setId(9L);
		settings.setOrganizationId(42L);
		settings.setEnabled(false);
		settings.setTimeZone("UTC");
		settings.setSendWindowStart(LocalTime.of(8, 0));
		settings.setSendWindowEnd(LocalTime.of(20, 0));
		settings.setBlockedDays("");
		when(smsSettingsRepository.findByOrganizationIdOrderById(42L)).thenReturn(List.of(settings));

		var results = service.getSettings(request);

		assertEquals(1, results.size());
		assertEquals(9L, results.get(0).id());
		assertEquals(List.of(), results.get(0).blockedDays());
	}

	@Test
	void deletesSettingsOnlyWhenTheyBelongToCurrentOrganization() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		SmsSettings settings = new SmsSettings();
		when(smsSettingsRepository.findByIdAndOrganizationId(9L, 42L)).thenReturn(Optional.of(settings));

		service.deleteSettings(request, 9L);

		verify(smsSettingsRepository).delete(settings);
	}
}
