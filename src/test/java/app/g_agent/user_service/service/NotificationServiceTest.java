package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;

import app.g_agent.user_service.client.PolicyReminderClient;
import app.g_agent.user_service.dto.CalendarEventCategory;
import app.g_agent.user_service.dto.CalendarEventDto;
import app.g_agent.user_service.model.NotificationRead;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsCampaignRecipient;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.NotificationReadRepository;
import app.g_agent.user_service.repository.SmsCampaignRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import app.g_agent.user_service.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
	@Mock ContextService context;
	@Mock UserRepository users;
	@Mock NotificationReadRepository reads;
	@Mock SmsSettingsRepository settings;
	@Mock SmsCampaignRepository campaigns;
	@Mock CelcomSmsClient smsClient;
	@Mock PolicyReminderClient policies;
	@Mock EventCalendarService calendar;
	@Mock HttpServletRequest request;
	private NotificationService service;
	private SmsSettings smsSettings;
	private User user;
	private LocalDate today;

	@BeforeEach
	void setup() {
		service = new NotificationService(context, users, reads, settings, campaigns, smsClient, policies, calendar);
		Organization organization = new Organization();
		organization.setId(7L);
		user = new User();
		user.setId(5L);
		user.setOrganization(organization);
		smsSettings = new SmsSettings();
		smsSettings.setTimeZone("UTC");
		today = LocalDate.now(ZoneId.of("UTC"));
		lenient().when(context.getCurrentUser(request)).thenReturn(user);
		lenient().when(settings.findByOrganizationIdOrderById(7L)).thenReturn(List.of(smsSettings));
		lenient().when(request.getHeader("Authorization")).thenReturn("Bearer token");
	}

	@Test
	void collectsIssuesAndUpcomingEventsWithConfiguredWindows() throws Exception {
		smsSettings.setLowCreditAlertsEnabled(true);
		smsSettings.setLowCreditThreshold(100);
		when(smsClient.getBalance()).thenReturn(new ObjectMapper().readTree(
				"{\"response-code\":200,\"data\":{\"balance\":\"70\"}}"));
		when(policies.countExpiringPolicies("Bearer token", today.toString(), today.plusDays(14).toString()))
				.thenReturn(3L);
		SmsCampaign scheduled = new SmsCampaign();
		scheduled.setId(10L);
		scheduled.setName("Upcoming");
		scheduled.setStatus("SCHEDULED");
		scheduled.setNextRunAt(Instant.now().plusSeconds(3600));
		SmsCampaign failed = org.mockito.Mockito.mock(SmsCampaign.class);
		SmsCampaignRecipient recipient = new SmsCampaignRecipient();
		recipient.setStatus("FAILED");
		when(failed.getId()).thenReturn(11L);
		when(failed.getName()).thenReturn("Failed");
		when(failed.getStatus()).thenReturn("FAILED");
		when(failed.getUpdatedAt()).thenReturn(LocalDateTime.now().minusMinutes(1));
		when(failed.getRecipients()).thenReturn(List.of(recipient));
		when(campaigns.findNotificationCampaigns(eq(7L), any(), any())).thenReturn(List.of(scheduled, failed));
		var event = new CalendarEventDto("holiday-KE-2026", 1L, "KE", "Kenya", "Holiday", null,
				CalendarEventCategory.PUBLIC_HOLIDAY, today.plusDays(1).atStartOfDay(),
				today.plusDays(1).atTime(LocalTime.MAX), null, null, null, "UTC", true, true, null);
		when(calendar.getEvents(request, today, today.plusDays(3), null)).thenReturn(List.of(event));

		var inbox = service.getNotifications(request);

		assertEquals(5, inbox.notifications().size());
		assertTrue(inbox.notifications().stream().anyMatch(n -> n.key().equals("policy-expiry:" + today)));
		assertTrue(inbox.notifications().stream().anyMatch(n -> n.key().equals("sms-low-credit:" + today)));
		assertTrue(inbox.notifications().stream().anyMatch(n -> n.key().startsWith("sms-failed:11:")));
		assertTrue(inbox.notifications().stream().anyMatch(n -> n.key().startsWith("calendar:")));
		assertTrue(inbox.warnings().isEmpty());
	}

	@Test
	void filtersOnlyCurrentUsersReadKeysAndIssuesReappearOnNewDay() {
		when(policies.countExpiringPolicies("Bearer token", today.toString(), today.plusDays(14).toString()))
				.thenReturn(2L);
		when(reads.findByOrganizationIdAndUserIdAndNotificationKeyIn(eq(7L), eq(5L), any())).thenReturn(List.of(
				new NotificationRead(7L, 5L, "policy-expiry:" + today.minusDays(1))));

		assertEquals(1, service.getNotifications(request).notifications().size());
		when(reads.findByOrganizationIdAndUserIdAndNotificationKeyIn(eq(7L), eq(5L), any())).thenReturn(List.of(
				new NotificationRead(7L, 5L, "policy-expiry:" + today)));
		assertTrue(service.getNotifications(request).notifications().isEmpty());
	}

	@Test
	void markAllStoresOnlyNewKeysForCurrentUser() {
		when(users.findByIdAndOrganizationIdForUpdate(5L, 7L)).thenReturn(Optional.of(user));
		when(reads.findByOrganizationIdAndUserIdAndNotificationKeyIn(eq(7L), eq(5L), any()))
				.thenReturn(List.of(new NotificationRead(7L, 5L, "already-read")));

		service.markRead(request, List.of("already-read", "new", "new"));

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<NotificationRead>> captor = ArgumentCaptor.forClass(List.class);
		verify(reads).saveAll(captor.capture());
		assertEquals(List.of("new"), captor.getValue().stream().map(NotificationRead::getNotificationKey).toList());
	}

	@Test
	void showsWarningWhenBalanceIsUnavailable() {
		smsSettings.setLowCreditAlertsEnabled(true);
		when(smsClient.getBalance()).thenThrow(new SmsProviderException("unavailable"));

		assertEquals(List.of("SMS credit balance is unavailable."), service.getNotifications(request).warnings());
	}

	@Test
	void showsWarningWhenPolicyServiceIsUnavailable() {
		when(policies.countExpiringPolicies("Bearer token", today.toString(), today.plusDays(14).toString()))
				.thenThrow(org.mockito.Mockito.mock(feign.FeignException.class));

		assertEquals(List.of("Policy expiry notifications are unavailable."), service.getNotifications(request).warnings());
	}
}
