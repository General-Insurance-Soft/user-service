package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.SmsCampaignRequest;
import app.g_agent.user_service.dto.SmsRecipientRequest;
import app.g_agent.user_service.model.BusinessCalendar;
import app.g_agent.user_service.model.CalendarEvent;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.CalendarEventRepository;
import app.g_agent.user_service.repository.SmsCampaignRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class SmsCampaignServiceTest {

	@Mock
	private SmsCampaignRepository campaignRepository;
	@Mock
	private SmsSettingsRepository settingsRepository;
	@Mock
	private CalendarEventRepository eventRepository;
	@Mock
	private CelcomSmsClient celcomSmsClient;
	@Mock
	private ContextService contextService;
	@Mock
	private HttpServletRequest servletRequest;

	private SmsCampaignService service;
	private SmsSettings settings;

	@BeforeEach
	void setUp() {
		service = new SmsCampaignService(campaignRepository, settingsRepository, eventRepository,
				celcomSmsClient, contextService);
		settings = new SmsSettings();
		settings.setEnabled(true);
		settings.setTimeZone("UTC");
		settings.setSendWindowStart(LocalTime.MIN);
		settings.setSendWindowEnd(LocalTime.MAX);
		settings.setBlockedDays("");
		settings.setRetentionDays(30);

		Organization organization = new Organization();
		organization.setId(7L);
		User user = new User();
		user.setId(5L);
		user.setEmail("crm-test@example.test");
		user.setOrganization(organization);
		when(contextService.getCurrentUser(servletRequest)).thenReturn(user);
		when(settingsRepository.findByOrganizationIdOrderById(7L)).thenReturn(List.of(settings));
	}

	@Test
	void sendsNowWithNormalizedKenyanNumberAndResolvedPlaceholders() {
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		when(celcomSmsClient.sendBulk(any())).thenAnswer(invocation -> {
			@SuppressWarnings("unchecked")
			List<CelcomSmsClient.SmsProviderMessage> messages = invocation.getArgument(0);
			assertEquals("254799000111", messages.get(0).mobile());
			assertEquals("Hello Ada", messages.get(0).message());
			return Map.of(messages.get(0).clientId(),
					new CelcomSmsClient.SmsProviderResult(true, "provider-123", null));
		});

		var result = service.sendNow(servletRequest, new SmsCampaignRequest(
				"Test campaign",
				"Hello [first_name]",
				List.of(new SmsRecipientRequest("Ada", "Lovelace", null, "0799000111")),
				null,
				null,
				null,
				null));

		assertEquals("COMPLETED", result.status());
		assertEquals(1, result.sentCount());
		assertEquals("provider-123", result.recipients().get(0).providerMessageId());
	}

	@Test
	void doesNotSendOnAConfiguredBlockedWeekday() {
		DayOfWeek today = java.time.ZonedDateTime.now(ZoneId.of(settings.getTimeZone())).getDayOfWeek();
		settings.setBlockedDays(today.name());

		assertThrows(ResponseStatusException.class, () -> service.sendNow(servletRequest, new SmsCampaignRequest(
				"Test campaign",
				"Hello",
				List.of(new SmsRecipientRequest("Ada", null, null, "0799000111")),
				null,
				null,
				null,
				null)));

		verify(celcomSmsClient, never()).sendBulk(any());
	}

	@Test
	void schedulesMessagesAgainstTheCalendarEventRecurrence() {
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setTimeZone("UTC");
		CalendarEvent event = new CalendarEvent();
		event.setId(11L);
		event.setOrganizationId(7L);
		event.setCalendar(calendar);
		event.setTitle("Weekly promotion");
		event.setStartAt(LocalDateTime.now(ZoneId.of("UTC")).plusDays(2).withSecond(0).withNano(0));
		event.setRecurrenceRule("FREQ=WEEKLY;INTERVAL=1");
		when(eventRepository.findByIdAndOrganizationId(11L, 7L)).thenReturn(Optional.of(event));

		var result = service.schedule(servletRequest, new SmsCampaignRequest(
				"Promotion",
				"Visit us for our event",
				List.of(new SmsRecipientRequest("Ada", null, null, "0799000111")),
				null,
				null,
				null,
				11L));

		assertEquals("SCHEDULED", result.status());
		assertEquals(11L, result.calendarEventId());
		assertEquals("Weekly promotion", result.calendarEventTitle());
		assertEquals("FREQ=WEEKLY;INTERVAL=1", result.recurrenceRule());
	}
}
