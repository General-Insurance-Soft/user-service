package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import app.g_agent.user_service.dto.SmsCampaignRequest;
import app.g_agent.user_service.dto.SmsRecipientRequest;
import app.g_agent.user_service.dto.ContactReminderDto;
import app.g_agent.user_service.dto.ContactReminderListDto;
import app.g_agent.user_service.dto.ContactReminderPageDto;
import app.g_agent.user_service.dto.PolicyExpiryReminderDto;
import app.g_agent.user_service.dto.Token;
import app.g_agent.user_service.dto.UserTokenResponse;
import app.g_agent.user_service.client.ContactReminderClient;
import app.g_agent.user_service.client.PolicyReminderClient;
import app.g_agent.user_service.model.BusinessCalendar;
import app.g_agent.user_service.model.CalendarEvent;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsCampaignRecipient;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.SmsTemplate;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.CalendarEventRepository;
import app.g_agent.user_service.repository.SmsCampaignRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import app.g_agent.user_service.repository.UserRepository;
import app.g_agent.user_service.repository.SmsTemplateRepository;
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
	private UserRepository userRepository;
	@Mock
	private JwtService jwtService;
	@Mock
	private ContactReminderClient contactReminderClient;
	@Mock
	private PolicyReminderClient policyReminderClient;
	@Mock
	private SmsTemplateRepository templateRepository;
	@Mock
	private HttpServletRequest servletRequest;
	@Mock
	private PlatformTransactionManager transactionManager;

	private SmsCampaignService service;
	private SmsSettings settings;
	private User user;

	@BeforeEach
	void setUp() {
		service = new SmsCampaignService(campaignRepository, settingsRepository, eventRepository,
				celcomSmsClient, contextService, userRepository, jwtService,
				contactReminderClient, policyReminderClient, templateRepository, transactionManager);
		lenient().when(transactionManager.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
		settings = new SmsSettings();
		settings.setOrganizationId(7L);
		settings.setEnabled(true);
		settings.setTimeZone("UTC");
		settings.setSendWindowStart(LocalTime.MIN);
		settings.setSendWindowEnd(LocalTime.MAX);
		settings.setBlockedDays("");
		settings.setRetentionDays(30);

		Organization organization = new Organization();
		organization.setId(7L);
		user = new User();
		user.setId(5L);
		user.setEmail("crm-test@example.test");
		user.setOrganization(organization);
		lenient().when(contextService.getCurrentUser(servletRequest)).thenReturn(user);
		lenient().when(settingsRepository.findByOrganizationIdOrderById(7L)).thenReturn(List.of(settings));
	}

	@Test
	void sendsBirthdayReminderToContactsWhoseBirthdayIsToday() {
		settings.setBirthdayMessagesEnabled(true);
		when(settingsRepository.findAll()).thenReturn(List.of(settings));
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(userRepository.findByOrganizationId(7L)).thenReturn(Optional.of(List.of(user)));
		when(jwtService.getTokenUserResponse(user)).thenReturn(tokenResponse("internal-token"));
		when(contactReminderClient.getContacts("Bearer internal-token", 0, 500))
				.thenReturn(new ContactReminderPageDto(List.of(new ContactReminderDto(
						21L, "Ada", "Byron", "Lovelace", "0799000111", LocalDate.now(ZoneId.of("UTC")))), 1));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		service.dispatchAutomatedReminders();
		service.dispatchAutomatedReminders();

		ArgumentCaptor<SmsCampaign> campaignCaptor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(campaignCaptor.capture());
		assertEquals("AUTOMATED", campaignCaptor.getAllValues().get(0).getType());
		assertEquals("SCHEDULED", campaignCaptor.getValue().getStatus());
		verify(contactReminderClient, org.mockito.Mockito.times(1)).getContacts("Bearer internal-token", 0, 500);
		verify(celcomSmsClient, never()).sendBulk(any());
	}

	@Test
	void sendsPolicyExpiryReminderForPoliciesEndingOnConfiguredReminderDate() {
		settings.setPolicyExpiryRemindersEnabled(true);
		settings.setPolicyExpiryDaysBefore(30);
		settings.setPolicyExpiryTemplateId(12L);
		SmsTemplate template = new SmsTemplate();
		template.setMessage("Dear [first_name], [policy_number] expires [event_date].");
		when(templateRepository.findByIdAndOrganizationId(12L, 7L)).thenReturn(Optional.of(template));
		when(settingsRepository.findAll()).thenReturn(List.of(settings));
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(userRepository.findByOrganizationId(7L)).thenReturn(Optional.of(List.of(user)));
		when(jwtService.getTokenUserResponse(user)).thenReturn(tokenResponse("internal-token"));
		when(contactReminderClient.getContactsByIds("Bearer internal-token", "21"))
				.thenReturn(new ContactReminderListDto(List.of(new ContactReminderDto(
						21L, "Ada", "Byron", "Lovelace", "0799000111", null))));
		LocalDate expiryDate = LocalDate.now(ZoneId.of("UTC")).plusDays(30);
		when(policyReminderClient.getPoliciesExpiringOn("Bearer internal-token", expiryDate))
				.thenReturn(List.of(new PolicyExpiryReminderDto(15L, 21L, "POL-15", expiryDate)));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		service.dispatchAutomatedReminders();

		verify(policyReminderClient).getPoliciesExpiringOn("Bearer internal-token", expiryDate);
		ArgumentCaptor<SmsCampaign> captor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(captor.capture());
		assertEquals("Dear [first_name], [policy_number] expires " + expiryDate + ".", captor.getValue().getMessage());
	}

	@Test
	void queuesSelectedBirthdayTemplateAndKeepsEventDateWhenSentLater() {
		settings.setBirthdayMessagesEnabled(true);
		settings.setBirthdayTemplateId(13L);
		settings.setBlockedDays(java.time.ZonedDateTime.now(ZoneId.of("UTC")).getDayOfWeek().name());
		SmsTemplate template = new SmsTemplate();
		template.setMessage("Happy birthday [first_name] on [event_date]!");
		when(templateRepository.findByIdAndOrganizationId(13L, 7L)).thenReturn(Optional.of(template));
		when(settingsRepository.findAll()).thenReturn(List.of(settings));
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(userRepository.findByOrganizationId(7L)).thenReturn(Optional.of(List.of(user)));
		when(jwtService.getTokenUserResponse(user)).thenReturn(tokenResponse("internal-token"));
		LocalDate today = LocalDate.now(ZoneId.of("UTC"));
		when(contactReminderClient.getContacts("Bearer internal-token", 0, 500))
				.thenReturn(new ContactReminderPageDto(List.of(new ContactReminderDto(
						21L, "Ada", "", "Lovelace", "0799000111", today)), 1));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		service.dispatchAutomatedReminders();

		ArgumentCaptor<SmsCampaign> captor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(captor.capture());
		SmsCampaign campaign = captor.getValue();
		assertEquals("SCHEDULED", campaign.getStatus());
		assertEquals("Happy birthday [first_name] on " + today + "!", campaign.getMessage());
		settings.setBlockedDays("");
		campaign.setId(42L);
		campaign.setNextRunAt(java.time.Instant.now().minusSeconds(1));
		when(campaignRepository.findDueCampaignIds(any())).thenReturn(List.of(42L));
		when(campaignRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(campaign));
		when(celcomSmsClient.sendBulk(any())).thenAnswer(invocation -> {
			@SuppressWarnings("unchecked")
			List<CelcomSmsClient.SmsProviderMessage> messages = invocation.getArgument(0);
			assertEquals("Happy birthday Ada on " + today + "!", messages.get(0).message());
			return Map.of(messages.get(0).clientId(),
					new CelcomSmsClient.SmsProviderResult(true, "id", null));
		});
		service.dispatchDueCampaigns();
	}

	@Test
	void doesNotSendOrMarkProcessedWhenSelectedTemplateIsUnavailable() {
		settings.setBirthdayMessagesEnabled(true);
		settings.setBirthdayTemplateId(99L);
		when(settingsRepository.findAll()).thenReturn(List.of(settings));
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(templateRepository.findByIdAndOrganizationId(99L, 7L)).thenReturn(Optional.empty());

		service.dispatchAutomatedReminders();

		assertEquals(null, settings.getLastBirthdayReminderDate());
		verify(celcomSmsClient, never()).sendBulk(any());
		verify(contactReminderClient, never()).getContacts(any(), org.mockito.ArgumentMatchers.anyInt(),
				org.mockito.ArgumentMatchers.anyInt());
	}

	@Test
	void manualRunRescansTodayAndSkipsSentAndUncertainBirthdayEvents() {
		settings.setBirthdayMessagesEnabled(true);
		LocalDate today = LocalDate.now(ZoneId.of("UTC"));
		settings.setLastBirthdayReminderDate(today);
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(jwtService.getTokenUserResponse(user)).thenReturn(tokenResponse("internal-token"));
		when(contactReminderClient.getContacts("Bearer internal-token", 0, 500))
				.thenReturn(new ContactReminderPageDto(List.of(
						new ContactReminderDto(21L, "Sent", "", "", "0799000111", today),
						new ContactReminderDto(22L, "Uncertain", "", "", "0799000222", today),
						new ContactReminderDto(23L, "New", "", "", "0799000333", today),
						new ContactReminderDto(24L, "Rejected", "", "", "0799000444", today)), 1));
		SmsCampaign history = new SmsCampaign();
		history.addRecipient(reminder("birthday:21:" + today, "254799000111", false));
		history.addRecipient(reminder("birthday:22:" + today, "254799000222", null));
		history.addRecipient(reminder("birthday:24:" + today, "254799000444", true));
		when(campaignRepository.findByOrganizationIdAndNameAndType(7L, "Birthday reminders " + today, "AUTOMATED"))
				.thenReturn(List.of(history));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		service.runScheduler(servletRequest);

		ArgumentCaptor<SmsCampaign> captor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(captor.capture());
		assertEquals(List.of("birthday:23:" + today, "birthday:24:" + today),
				captor.getValue().getRecipients().stream().map(SmsCampaignRecipient::getReminderEventKey).toList());
		verify(campaignRepository).findDueCampaignIdsForOrganization(org.mockito.ArgumentMatchers.eq(7L), any());
		verify(celcomSmsClient, never()).sendBulk(any());
	}

	@Test
	void manualRunRetriesOnlyConfirmedRejectionsFromScheduledCampaigns() {
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		SmsCampaign original = new SmsCampaign();
		original.setOrganizationId(7L);
		original.setName("Schedule");
		original.setMessage("Hello");
		original.setTimeZone("UTC");
		LocalDateTime occurrence = LocalDateTime.now().minusDays(1);
		original.setLastAttemptScheduledAt(occurrence);
		SmsCampaignRecipient rejected = reminder(null, "254799000111", true);
		original.addRecipient(rejected);
		original.addRecipient(reminder(null, "254799000222", null));
		when(campaignRepository.findScheduledWithRejectedRecipientsForUpdate(7L)).thenReturn(List.of(original));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		service.runScheduler(servletRequest);

		ArgumentCaptor<SmsCampaign> captor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(captor.capture());
		assertEquals(1, captor.getValue().getRecipients().size());
		assertEquals("254799000111", captor.getValue().getRecipients().get(0).getMobile());
		assertEquals(occurrence, captor.getValue().getScheduledAt());
		assertEquals(false, rejected.getProviderRejected());
	}

	@Test
	void manualRunDoesNotResendPolicyEventRecordedOnAnotherReminderDate() {
		settings.setPolicyExpiryRemindersEnabled(true);
		settings.setPolicyExpiryDaysBefore(1);
		LocalDate expiry = LocalDate.now(ZoneId.of("UTC")).plusDays(1);
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		when(jwtService.getTokenUserResponse(user)).thenReturn(tokenResponse("internal-token"));
		when(policyReminderClient.getPoliciesExpiringOn("Bearer internal-token", expiry))
				.thenReturn(List.of(new PolicyExpiryReminderDto(15L, 21L, "POL-15", expiry),
						new PolicyExpiryReminderDto(16L, 21L, "POL-16", expiry)));
		when(contactReminderClient.getContactsByIds("Bearer internal-token", "21"))
				.thenReturn(new ContactReminderListDto(List.of(new ContactReminderDto(
						21L, "Ada", "", "Lovelace", "0799000111", null))));
		when(campaignRepository.findReminderRecipientsByEventKeys(any(), any()))
				.thenReturn(List.of(reminder("policy:15:" + expiry, "254799000111", false)));
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		service.runScheduler(servletRequest);

		ArgumentCaptor<SmsCampaign> captor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(captor.capture());
		assertEquals(List.of("policy:16:" + expiry), captor.getValue().getRecipients().stream()
				.map(SmsCampaignRecipient::getReminderEventKey).toList());
	}

	@Test
	void manualRunLeavesDueCampaignQueuedOnBlockedDay() {
		settings.setBlockedDays(java.time.ZonedDateTime.now(ZoneId.of("UTC")).getDayOfWeek().name());
		when(settingsRepository.findByOrganizationIdForUpdate(7L)).thenReturn(Optional.of(settings));
		SmsCampaign campaign = new SmsCampaign();
		campaign.setOrganizationId(7L);
		campaign.setStatus("SCHEDULED");
		campaign.setTimeZone("UTC");
		campaign.setNextRunAt(java.time.Instant.now().minusSeconds(1));
		when(campaignRepository.findDueCampaignIdsForOrganization(any(), any())).thenReturn(List.of(42L));
		when(campaignRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(campaign));

		service.runScheduler(servletRequest);

		assertEquals("SCHEDULED", campaign.getStatus());
		verify(celcomSmsClient, never()).sendBulk(any());
	}

	@Test
	void dueCampaignIsClaimedBeforeSendingAndCannotBeClaimedTwice() {
		SmsCampaign campaign = new SmsCampaign();
		campaign.setId(42L);
		campaign.setOrganizationId(7L);
		campaign.setStatus("SCHEDULED");
		campaign.setTimeZone("UTC");
		campaign.setScheduledAt(LocalDateTime.now().minusMinutes(1));
		campaign.setNextRunAt(java.time.Instant.now().minusSeconds(1));
		campaign.setMessage("Hello");
		campaign.addRecipient(reminder(null, "254799000111", null));
		when(campaignRepository.findDueCampaignIds(any())).thenReturn(List.of(42L, 42L));
		when(campaignRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(campaign));
		when(celcomSmsClient.sendBulk(any())).thenAnswer(invocation -> {
			assertEquals("SENDING", campaign.getStatus());
			@SuppressWarnings("unchecked")
			List<CelcomSmsClient.SmsProviderMessage> messages = invocation.getArgument(0);
			return Map.of(messages.get(0).clientId(), new CelcomSmsClient.SmsProviderResult(true, "id", null));
		});

		service.dispatchDueCampaigns();

		verify(celcomSmsClient).sendBulk(any());
		assertEquals("COMPLETED", campaign.getStatus());
	}

	private SmsCampaignRecipient reminder(String key, String mobile, Boolean rejected) {
		SmsCampaignRecipient recipient = new SmsCampaignRecipient();
		recipient.setReminderEventKey(key);
		recipient.setMobile(mobile);
		recipient.setFirstName("");
		recipient.setMiddleName("");
		recipient.setLastName("");
		recipient.setStatus("FAILED");
		recipient.setProviderRejected(rejected);
		return recipient;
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
		ArgumentCaptor<SmsCampaign> campaignCaptor = ArgumentCaptor.forClass(SmsCampaign.class);
		verify(campaignRepository).save(campaignCaptor.capture());
		assertNotNull(campaignCaptor.getValue().getRecipients().get(0).getSentAt());
	}

	@Test
	void sendsNowWhenOrganizationHasNoSmsSettings() {
		when(settingsRepository.findByOrganizationIdOrderById(7L)).thenReturn(List.of());
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		when(celcomSmsClient.sendBulk(any())).thenAnswer(invocation -> {
			@SuppressWarnings("unchecked")
			List<CelcomSmsClient.SmsProviderMessage> messages = invocation.getArgument(0);
			return Map.of(messages.get(0).clientId(),
					new CelcomSmsClient.SmsProviderResult(true, "provider-123", null));
		});

		var result = service.sendNow(servletRequest, new SmsCampaignRequest(
				"Test campaign",
				"Hello",
				List.of(new SmsRecipientRequest("Ada", null, null, "0799000111")),
				null,
				null,
				null,
				null));

		assertEquals("COMPLETED", result.status());
		assertEquals(1, result.sentCount());
	}

	@Test
	void schedulesWhenOrganizationHasNoSmsSettingsUsingDefaultTimeZone() {
		when(settingsRepository.findByOrganizationIdOrderById(7L)).thenReturn(List.of());
		when(campaignRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		LocalDateTime scheduledAt = LocalDateTime.now(ZoneId.of("Africa/Nairobi")).plusDays(2);

		var result = service.schedule(servletRequest, new SmsCampaignRequest(
				"Test schedule",
				"Hello",
				List.of(new SmsRecipientRequest("Ada", null, null, "0799000111")),
				scheduledAt,
				null,
				null,
				null));

		assertEquals("SCHEDULED", result.status());
		assertEquals("Africa/Nairobi", result.timeZone());
	}

	@Test
	void countsSentMessagesForTheRequestedOrganizationAndDateRange() {
		LocalDate from = LocalDate.of(2026, 12, 1);
		LocalDate to = LocalDate.of(2026, 12, 18);
		when(campaignRepository.countSentRecipientsByOrganizationAndSentAt(
				7L, from.atStartOfDay(), to.plusDays(1).atStartOfDay())).thenReturn(12L);

		assertEquals(12L, service.getSentCount(servletRequest, from, to));
		verify(campaignRepository).countSentRecipientsByOrganizationAndSentAt(
				7L, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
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

	private UserTokenResponse tokenResponse(String value) {
		Token token = new Token();
		token.setToken(value);
		UserTokenResponse response = new UserTokenResponse();
		response.setJwtToken(token);
		return response;
	}
}
