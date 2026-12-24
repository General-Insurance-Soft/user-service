package app.g_agent.user_service.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;

import app.g_agent.user_service.client.PolicyReminderClient;
import app.g_agent.user_service.dto.CalendarEventDto;
import app.g_agent.user_service.dto.NotificationInboxDto;
import app.g_agent.user_service.dto.SystemNotificationDto;
import app.g_agent.user_service.model.NotificationRead;
import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.NotificationReadRepository;
import app.g_agent.user_service.repository.SmsCampaignRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import app.g_agent.user_service.repository.UserRepository;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class NotificationService {
	private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);
	private static final String SMS_LINK = "/page/crm/sms";
	private static final String POLICY_LINK = "/page/policy/manage";
	private static final String CALENDAR_LINK = "/page/setting/general";

	private final ContextService context;
	private final UserRepository users;
	private final NotificationReadRepository reads;
	private final SmsSettingsRepository settings;
	private final SmsCampaignRepository campaigns;
	private final CelcomSmsClient smsClient;
	private final PolicyReminderClient policies;
	private final EventCalendarService calendar;

	public NotificationService(ContextService context, UserRepository users, NotificationReadRepository reads,
			SmsSettingsRepository settings, SmsCampaignRepository campaigns, CelcomSmsClient smsClient,
			PolicyReminderClient policies, EventCalendarService calendar) {
		this.context = context;
		this.users = users;
		this.reads = reads;
		this.settings = settings;
		this.campaigns = campaigns;
		this.smsClient = smsClient;
		this.policies = policies;
		this.calendar = calendar;
	}

	@Transactional(readOnly = true)
	public NotificationInboxDto getNotifications(HttpServletRequest request) {
		User user = context.getCurrentUser(request);
		Long orgId = user.getOrganization().getId();
		SmsSettings smsSettings = settings.findByOrganizationIdOrderById(orgId).stream().findFirst().orElse(null);
		ZoneId zone = ZoneId.of(smsSettings == null ? "Africa/Nairobi" : smsSettings.getTimeZone());
		ZonedDateTime now = ZonedDateTime.now(zone);
		LocalDate today = now.toLocalDate();
		List<SystemNotificationDto> notifications = new ArrayList<>();
		List<String> warnings = new ArrayList<>();
		addPolicyNotification(request, today, notifications, warnings);
		addSmsNotifications(orgId, today, now, notifications);
		addBalanceNotification(smsSettings, today, notifications, warnings);
		addCalendarNotifications(request, today, notifications);
		Set<String> readKeys = findReadKeys(orgId, user.getId(),
				notifications.stream().map(SystemNotificationDto::key).toList());
		notifications.removeIf(notification -> readKeys.contains(notification.key()));
		return new NotificationInboxDto(notifications, warnings);
	}

	@Transactional
	public void markRead(HttpServletRequest request, List<String> keys) {
		User current = context.getCurrentUser(request);
		Long orgId = current.getOrganization().getId();
		users.findByIdAndOrganizationIdForUpdate(current.getId(), orgId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
		Set<String> existing = findReadKeys(orgId, current.getId(), keys);
		List<NotificationRead> newReads = new ArrayList<>();
		for (String key : keys) {
			if (existing.add(key)) {
				newReads.add(new NotificationRead(orgId, current.getId(), key));
			}
		}
		reads.saveAll(newReads);
	}

	private Set<String> findReadKeys(Long orgId, Long userId, List<String> keys) {
		Set<String> found = new HashSet<>();
		for (int offset = 0; offset < keys.size(); offset += 500) {
			reads.findByOrganizationIdAndUserIdAndNotificationKeyIn(
					orgId, userId, keys.subList(offset, Math.min(offset + 500, keys.size())))
					.forEach(read -> found.add(read.getNotificationKey()));
		}
		return found;
	}

	private void addPolicyNotification(HttpServletRequest request, LocalDate today,
			List<SystemNotificationDto> notifications, List<String> warnings) {
		LocalDate end = today.plusDays(14);
		try {
			long count = policies.countExpiringPolicies(request.getHeader("Authorization"), today.toString(), end.toString());
			if (count > 0) {
				notifications.add(new SystemNotificationDto("policy-expiry:" + today,
						"Policies expiring soon", count + " policies expire within 14 days.",
						"From " + today + " through " + end + ", " + count
								+ " policies are due to expire. Review the policy portfolio and follow up on renewals.",
						"warning", POLICY_LINK));
			}
		} catch (FeignException exception) {
			logger.warn("Could not retrieve policy expiry notifications.", exception);
			warnings.add("Policy expiry notifications are unavailable.");
		}
	}

	private void addSmsNotifications(Long orgId, LocalDate today, ZonedDateTime now,
			List<SystemNotificationDto> notifications) {
		Instant until = now.plusDays(3).toInstant();
		LocalDateTime staleBefore = LocalDateTime.now().minusMinutes(5);
		LocalDateTime failureCutoff = LocalDateTime.now().minusDays(7);
		for (SmsCampaign campaign : campaigns.findNotificationCampaigns(orgId, until, failureCutoff)) {
			if ("SCHEDULED".equals(campaign.getStatus()) && campaign.getNextRunAt() != null
					&& !campaign.getNextRunAt().isAfter(until)) {
				notifications.add(new SystemNotificationDto(
						"sms-upcoming:" + campaign.getId() + ":" + campaign.getNextRunAt(),
						"Scheduled SMS: " + campaign.getName(),
						"Due " + campaign.getNextRunAt().atZone(now.getZone()) + ".",
						"Campaign \"" + campaign.getName() + "\" is scheduled for "
								+ campaign.getNextRunAt().atZone(now.getZone()) + " and has "
								+ campaign.getRecipients().size() + " recipients. Message: " + campaign.getMessage()
								+ " Sending windows and blocked days apply.",
						"info", SMS_LINK));
			}
			long failed = campaign.getRecipients().stream().filter(r -> "FAILED".equals(r.getStatus())).count();
			if (failed > 0 && campaign.getUpdatedAt() != null && !campaign.getUpdatedAt().isBefore(failureCutoff)) {
				String errors = campaign.getRecipients().stream()
						.filter(r -> "FAILED".equals(r.getStatus()) && r.getError() != null && !r.getError().isBlank())
						.map(r -> r.getError()).distinct().limit(5)
						.collect(java.util.stream.Collectors.joining("; "));
				notifications.add(new SystemNotificationDto("sms-failed:" + campaign.getId() + ":"
						+ campaign.getLastAttemptScheduledAt() + ":" + today,
						"Failed SMS: " + campaign.getName(), failed + " recipient(s) failed.",
						"Campaign \"" + campaign.getName() + "\" has " + failed
								+ " failed recipient(s)." + (errors.isEmpty() ? "" : " Provider errors: " + errors + ".")
								+ " Review campaign history for details and uncertain outcomes.",
						"danger", SMS_LINK));
			}
			if ("SENDING".equals(campaign.getStatus()) && campaign.getUpdatedAt() != null
					&& campaign.getUpdatedAt().isBefore(staleBefore)) {
				notifications.add(new SystemNotificationDto("sms-stuck:" + campaign.getId() + ":" + today,
						"SMS campaign needs review", "\"" + campaign.getName() + "\" is still sending.",
						"This campaign has been in Sending for more than five minutes. Check the provider before retrying; delivery may be uncertain.",
						"warning", SMS_LINK));
			}
		}
	}

	private void addBalanceNotification(SmsSettings smsSettings, LocalDate today,
			List<SystemNotificationDto> notifications, List<String> warnings) {
		if (smsSettings == null || !smsSettings.isLowCreditAlertsEnabled()) {
			return;
		}
		try {
			JsonNode response = smsClient.getBalance();
			Double code = findNumber(response, Set.of("responsecode", "resposecode"));
			Double credits = findNumber(response, Set.of("balance", "smsbalance", "credit", "credits", "smscredit", "smscredits"));
			if ((code != null && code.intValue() != 200) || credits == null) {
				warnings.add("SMS credit balance could not be determined.");
				return;
			}
			if (credits <= smsSettings.getLowCreditThreshold()) {
				notifications.add(new SystemNotificationDto("sms-low-credit:" + today,
						"SMS credits running low", credits + " credits remaining.",
						"The SMS provider reports " + credits + " credits, at or below your configured threshold of "
								+ smsSettings.getLowCreditThreshold() + ". Top up to avoid interrupted SMS delivery.",
						"warning", SMS_LINK));
			}
		} catch (SmsProviderException exception) {
			logger.warn("Could not retrieve SMS balance for notifications: {}", exception.getMessage());
			warnings.add("SMS credit balance is unavailable.");
		}
	}

	private Double findNumber(JsonNode node, Set<String> names) {
		if (node == null) return null;
		if (node.isObject()) {
			Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
			while (fields.hasNext()) {
				var field = fields.next();
				String key = field.getKey().replaceAll("[_\\s-]", "").toLowerCase(java.util.Locale.ROOT);
				if (names.contains(key) && field.getValue().isValueNode()) {
					try {
						double value = Double.parseDouble(field.getValue().asText());
						if (Double.isFinite(value)) return value;
					} catch (NumberFormatException exception) {
						logger.debug("SMS provider returned a non-numeric {}.", key);
					}
				}
			}
		}
		if (node.isContainerNode()) {
			for (JsonNode child : node) {
				Double found = findNumber(child, names);
				if (found != null) return found;
			}
		}
		return null;
	}

	private void addCalendarNotifications(HttpServletRequest request, LocalDate today,
			List<SystemNotificationDto> notifications) {
		for (CalendarEventDto event : calendar.getEvents(request, today, today.plusDays(3), null)) {
			String details = event.title() + " starts " + event.startAt() + " (" + event.timeZone() + ")."
					+ (event.description() == null || event.description().isBlank() ? "" : " " + event.description());
			notifications.add(new SystemNotificationDto("calendar:" + event.id() + ":" + event.startAt(),
					event.builtIn() ? "Upcoming public holiday" : "Upcoming calendar event",
					event.title() + " - " + event.startAt().toLocalDate(), details, "info", CALENDAR_LINK));
		}
	}
}
