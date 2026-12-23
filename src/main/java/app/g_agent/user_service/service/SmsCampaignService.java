package app.g_agent.user_service.service;

import java.text.ParseException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import feign.FeignException;

import app.g_agent.user_service.client.ContactReminderClient;
import app.g_agent.user_service.client.PolicyReminderClient;
import app.g_agent.user_service.dto.ContactReminderDto;
import app.g_agent.user_service.dto.ContactReminderListDto;
import app.g_agent.user_service.dto.ContactReminderPageDto;
import app.g_agent.user_service.dto.PolicyExpiryReminderDto;
import app.g_agent.user_service.dto.SmsCampaignDto;
import app.g_agent.user_service.dto.SmsCampaignRecipientDto;
import app.g_agent.user_service.dto.SmsCampaignRequest;
import app.g_agent.user_service.dto.SmsRecipientRequest;
import app.g_agent.user_service.model.CalendarEvent;
import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsCampaignRecipient;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.CalendarEventRepository;
import app.g_agent.user_service.repository.SmsCampaignRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import app.g_agent.user_service.repository.SmsTemplateRepository;
import app.g_agent.user_service.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import net.fortuna.ical4j.model.DateTime;
import net.fortuna.ical4j.model.Recur;
import net.fortuna.ical4j.model.parameter.Value;

@Service
public class SmsCampaignService {

	private static final Logger logger = LoggerFactory.getLogger(SmsCampaignService.class);
	private static final int MAX_RECIPIENTS = 500;
	private static final int PROVIDER_BATCH_SIZE = 100;
	private static final int REMINDER_CONTACT_PAGE_SIZE = 500;
	private static final String DEFAULT_TIME_ZONE = "Africa/Nairobi";
	private static final String AUTOMATED_CAMPAIGN_TYPE = "AUTOMATED";
	private static final String BIRTHDAY_MESSAGE = "Happy birthday, [first_name]! Wishing you a wonderful day. Thank you for choosing us as your insurance partner.";
	private static final String POLICY_EXPIRY_MESSAGE = "Hello [first_name], your policy [policy_number] expires on [event_date]. Please contact us to discuss renewal.";
	private static final DateTimeFormatter ICAL_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
	private static final Pattern MOBILE_PATTERN = Pattern.compile("^\\+?[1-9][0-9]{7,14}$");

	private final SmsCampaignRepository campaignRepository;
	private final SmsSettingsRepository settingsRepository;
	private final CalendarEventRepository eventRepository;
	private final CelcomSmsClient celcomSmsClient;
	private final ContextService contextService;
	private final UserRepository userRepository;
	private final JwtService jwtService;
	private final ContactReminderClient contactReminderClient;
	private final PolicyReminderClient policyReminderClient;
	private final SmsTemplateRepository templateRepository;
	private final TransactionTemplate transactions;

	public SmsCampaignService(SmsCampaignRepository campaignRepository,
			SmsSettingsRepository settingsRepository,
			CalendarEventRepository eventRepository,
			CelcomSmsClient celcomSmsClient,
			ContextService contextService,
			UserRepository userRepository,
			JwtService jwtService,
			ContactReminderClient contactReminderClient,
			PolicyReminderClient policyReminderClient,
			SmsTemplateRepository templateRepository,
			PlatformTransactionManager transactionManager) {
		this.campaignRepository = campaignRepository;
		this.settingsRepository = settingsRepository;
		this.eventRepository = eventRepository;
		this.celcomSmsClient = celcomSmsClient;
		this.contextService = contextService;
		this.userRepository = userRepository;
		this.jwtService = jwtService;
		this.contactReminderClient = contactReminderClient;
		this.policyReminderClient = policyReminderClient;
		this.templateRepository = templateRepository;
		this.transactions = new TransactionTemplate(transactionManager);
		this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@Transactional(readOnly = true)
	public List<SmsCampaignDto> getCampaigns(HttpServletRequest request) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return campaignRepository.findTop100ByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public long getSentCount(HttpServletRequest request, LocalDate from, LocalDate to) {
		if (from == null && to == null) {
			Long organizationId = getCurrentUser(request).getOrganization().getId();
			return campaignRepository.countSentRecipientsByOrganization(organizationId);
		}
		if (from == null || to == null || to.isBefore(from)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid from/to date range is required.");
		}
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return campaignRepository.countSentRecipientsByOrganizationAndSentAt(
				organizationId, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
	}

	@Transactional
	public SmsCampaignDto sendNow(HttpServletRequest request, SmsCampaignRequest input) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		SmsSettings settings = getSettingsOrDefault(organizationId);
		if (!settings.isEnabled()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS delivery is turned off for this organization.");
		}
		if (!isWithinSendPolicy(settings, ZonedDateTime.now(ZoneId.of(settings.getTimeZone())))) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"SMS cannot be sent now because it is outside the configured sending window or on a blocked day.");
		}

		SmsCampaign campaign = createCampaign(user, input, "BULK");
		campaign.setStatus("SENDING");
		campaign = campaignRepository.save(campaign);
		deliver(campaign, null, LocalDateTime.now(ZoneId.of(settings.getTimeZone())));
		return toDto(campaign);
	}

	@Transactional
	public SmsCampaignDto schedule(HttpServletRequest request, SmsCampaignRequest input) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		SmsSettings settings = getSettingsOrDefault(organizationId);
		if (!settings.isEnabled()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS delivery is turned off for this organization.");
		}

		SmsCampaign campaign = createCampaign(user, input, "SCHEDULED");
		ZoneId zone = ZoneId.of(campaign.getTimeZone());
		if (!campaign.getScheduledAt().atZone(zone).toInstant().isAfter(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scheduled time must be in the future.");
		}
		campaign.setStatus("SCHEDULED");
		campaign.setNextRunAt(campaign.getScheduledAt().atZone(zone).toInstant());
		campaign = campaignRepository.save(campaign);
		return toDto(campaign);
	}

	@Transactional
	public void cancel(HttpServletRequest request, Long campaignId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		SmsCampaign campaign = campaignRepository.findByIdAndOrganizationId(campaignId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SMS campaign not found."));
		if (!"SCHEDULED".equals(campaign.getStatus())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending scheduled campaigns can be cancelled.");
		}
		campaign.setStatus("CANCELLED");
		campaign.setNextRunAt(null);
		campaignRepository.save(campaign);
	}

	@Transactional(readOnly = true)
	public JsonNode getBalance(HttpServletRequest request) {
		getCurrentUser(request);
		try {
			return celcomSmsClient.getBalance();
		} catch (SmsProviderException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, exception.getMessage());
		}
	}

	@Scheduled(fixedDelayString = "${sms.scheduler.delay-ms:60000}")
	public void dispatchDueCampaigns() {
		List<Long> ids = transactions.execute(status -> campaignRepository.findDueCampaignIds(Instant.now()));
		processDueCampaigns(ids, false);
	}

	private void processDueCampaigns(List<Long> campaignIds, boolean manual) {
		for (Long campaignId : campaignIds) {
			try {
				Boolean claimed = transactions.execute(status -> claimDueCampaign(campaignId));
				if (Boolean.TRUE.equals(claimed)) {
					transactions.executeWithoutResult(status -> {
						SmsCampaign campaign = campaignRepository.findByIdForUpdate(campaignId)
								.orElseThrow(() -> new IllegalStateException("Claimed SMS campaign no longer exists."));
						deliver(campaign, campaign.getCalendarEventTitle(), campaign.getScheduledAt());
						advanceSchedule(campaign, ZoneId.of(campaign.getTimeZone()));
					});
				}
			} catch (RuntimeException exception) {
				logger.error("Unable to process scheduled SMS campaign {}. A claimed campaign requires review.",
						campaignId, exception);
				if (manual) {
					throw exception;
				}
			}
		}
	}

	private boolean claimDueCampaign(Long campaignId) {
			SmsCampaign campaign = campaignRepository.findByIdForUpdate(campaignId).orElse(null);
			if (campaign == null || !"SCHEDULED".equals(campaign.getStatus())
					|| campaign.getNextRunAt() == null || campaign.getNextRunAt().isAfter(Instant.now())) {
				return false;
			}
			SmsSettings settings = getSettingsOrDefault(campaign.getOrganizationId());
			if (!settings.isEnabled()) {
				return false;
			}

			try {
				ZoneId.of(campaign.getTimeZone());
			} catch (DateTimeException exception) {
				campaign.setStatus("FAILED");
				campaign.setNextRunAt(null);
				setAllRecipientsFailed(campaign, "The campaign time zone is invalid.");
				return false;
			}
			ZoneId policyZone;
			try {
				policyZone = ZoneId.of(settings.getTimeZone());
			} catch (DateTimeException exception) {
				campaign.setStatus("FAILED");
				campaign.setNextRunAt(null);
				setAllRecipientsFailed(campaign, "The SMS settings time zone is invalid.");
				return false;
			}
			if (!isWithinSendPolicy(settings, ZonedDateTime.now(policyZone))) {
				return false;
			}

			if (campaign.getCalendarEventId() != null) {
				CalendarEvent event = eventRepository.findByIdAndOrganizationId(
						campaign.getCalendarEventId(), campaign.getOrganizationId()).orElse(null);
				if (event == null) {
					campaign.setStatus("CANCELLED");
					campaign.setNextRunAt(null);
					return false;
				}
				campaign.setCalendarEventTitle(event.getTitle());
			}

			campaign.setStatus("SENDING");
			campaign.setLastAttemptScheduledAt(campaign.getScheduledAt());
			return true;
	}

	@Scheduled(cron = "0 0 3 * * *")
	@Transactional
	public void purgeExpiredCampaigns() {
		for (SmsSettings settings : settingsRepository.findAll()) {
			Integer retentionDays = settings.getRetentionDays();
			if (retentionDays != null && retentionDays > 0) {
				campaignRepository.deleteByOrganizationIdAndCreatedAtBeforeAndStatusNotIn(
						settings.getOrganizationId(), LocalDateTime.now().minusDays(retentionDays),
						List.of("SCHEDULED", "SENDING"));
			}
		}
	}

	@Scheduled(cron = "0 5 * * * *")
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void dispatchAutomatedReminders() {
		for (SmsSettings candidate : settingsRepository.findAll()) {
			SmsSettings settings = settingsRepository
					.findByOrganizationIdForUpdate(candidate.getOrganizationId())
					.orElse(null);
			if (settings != null) {
				processAutomatedReminders(settings, null, false);
			}
		}
	}

	public void runScheduler(HttpServletRequest request) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		transactions.executeWithoutResult(status -> prepareManualReminders(user));
		List<Long> ids = transactions.execute(status ->
				campaignRepository.findDueCampaignIdsForOrganization(organizationId, Instant.now()));
		processDueCampaigns(ids, true);
	}

	private void prepareManualReminders(User user) {
		Long organizationId = user.getOrganization().getId();
		SmsSettings settings = settingsRepository.findByOrganizationIdForUpdate(organizationId).orElse(null);
		if (settings != null && !settings.isEnabled()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS delivery is turned off for this organization.");
		}
		if (settings != null) {
			processAutomatedReminders(settings, user, true);
		}
		queueRejectedScheduledRecipients(user);
	}

	private void queueRejectedScheduledRecipients(User user) {
		for (SmsCampaign original : campaignRepository
				.findScheduledWithRejectedRecipientsForUpdate(user.getOrganization().getId())) {
			List<SmsCampaignRecipient> rejected = original.getRecipients().stream()
					.filter(recipient -> Boolean.TRUE.equals(recipient.getProviderRejected())).toList();
			if (rejected.isEmpty()) {
				continue;
			}
			SmsCampaign retry = new SmsCampaign();
			retry.setOrganizationId(original.getOrganizationId());
			retry.setName(original.getName());
			retry.setMessage(original.getMessage());
			retry.setType("SCHEDULED");
			retry.setStatus("SCHEDULED");
			retry.setTimeZone(original.getTimeZone());
			retry.setScheduledAt(original.getLastAttemptScheduledAt());
			retry.setCalendarEventTitle(original.getCalendarEventTitle());
			retry.setNextRunAt(Instant.now());
			retry.setCreatedBy(user.getId());
			retry.setUpdatedBy(user.getId());
			for (SmsCampaignRecipient previous : rejected) {
				SmsCampaignRecipient recipient = new SmsCampaignRecipient();
				recipient.setFirstName(previous.getFirstName());
				recipient.setMiddleName(previous.getMiddleName());
				recipient.setLastName(previous.getLastName());
				recipient.setMobile(previous.getMobile());
				recipient.setPolicyNumber(previous.getPolicyNumber());
				recipient.setStatus("PENDING");
				retry.addRecipient(recipient);
				previous.setProviderRejected(false);
			}
			campaignRepository.save(retry);
		}
	}

	private void processAutomatedReminders(SmsSettings settings, User requestingUser, boolean manual) {
			if (!settings.isEnabled()
					|| (!settings.isBirthdayMessagesEnabled() && !settings.isPolicyExpiryRemindersEnabled())) {
				return;
			}
			ZoneId zone;
			try {
				zone = ZoneId.of(settings.getTimeZone());
			} catch (DateTimeException exception) {
				if (manual) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "The SMS settings time zone is invalid.", exception);
				}
				logger.error("Skipping SMS reminders for organization {} because its time zone is invalid.",
						settings.getOrganizationId(), exception);
				return;
			}
			ZonedDateTime now = ZonedDateTime.now(zone);
			LocalDate today = now.toLocalDate();
			boolean sendBirthday = settings.isBirthdayMessagesEnabled()
					&& (manual || !today.equals(settings.getLastBirthdayReminderDate()));
			boolean sendExpiry = settings.isPolicyExpiryRemindersEnabled()
					&& settings.getPolicyExpiryDaysBefore() >= 1
					&& (manual || !today.equals(settings.getLastPolicyExpiryReminderDate()));
			if (settings.isPolicyExpiryRemindersEnabled() && settings.getPolicyExpiryDaysBefore() < 1) {
				if (manual) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "The policy expiry reminder lead time is invalid.");
				}
				logger.error("Skipping policy expiry reminders for organization {} because the lead time is invalid.",
						settings.getOrganizationId());
			}
			String birthdayMessage = sendBirthday
					? reminderMessage(settings.getBirthdayTemplateId(), settings.getOrganizationId(), BIRTHDAY_MESSAGE)
					: null;
			String expiryMessage = sendExpiry
					? reminderMessage(settings.getPolicyExpiryTemplateId(), settings.getOrganizationId(), POLICY_EXPIRY_MESSAGE)
					: null;
			sendBirthday = sendBirthday && birthdayMessage != null;
			sendExpiry = sendExpiry && expiryMessage != null;
			if (manual && ((settings.isBirthdayMessagesEnabled() && birthdayMessage == null)
					|| (settings.isPolicyExpiryRemindersEnabled() && expiryMessage == null))) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "A configured SMS reminder template is unavailable.");
			}
			if (!sendBirthday && !sendExpiry) {
				return;
			}

			User automationUser = requestingUser;
			if (automationUser == null) {
				List<User> organizationUsers = userRepository.findByOrganizationId(settings.getOrganizationId())
						.orElse(List.of());
				if (organizationUsers.isEmpty()) {
					logger.warn("Skipping SMS reminders for organization {} because it has no user to authorize service calls.",
							settings.getOrganizationId());
					return;
				}
				automationUser = organizationUsers.get(0);
			}
			String authorization = "Bearer " + jwtService.getTokenUserResponse(automationUser)
					.getJwtToken().getToken();

			Map<Long, ContactReminderDto> contactsById = new LinkedHashMap<>();
			if (sendBirthday) {
				try {
					contactsById = fetchOrganizationContacts(authorization);
					List<SmsCampaignRecipient> birthdayRecipients = contactsById.values().stream()
							.filter(contact -> contact.dateOfBirth() != null
									&& contact.dateOfBirth().getMonth() == today.getMonth()
									&& contact.dateOfBirth().getDayOfMonth() == today.getDayOfMonth())
							.map(contact -> toBirthdayRecipient(contact, today))
							.filter(java.util.Objects::nonNull)
							.toList();
					boolean processed = createAutomatedCampaign(
							automationUser, settings, birthdayCampaignName(today),
							birthdayMessage, birthdayRecipients, today, manual);
					if (processed) {
						settings.setLastBirthdayReminderDate(today);
					}
				} catch (FeignException exception) {
					if (manual) {
						throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to fetch birthday contacts.", exception);
					}
					logger.error("Unable to fetch birthday contacts for organization {}.",
							settings.getOrganizationId(), exception);
				}
			}

			if (sendExpiry) {
				try {
					LocalDate expiryDate = today.plusDays(settings.getPolicyExpiryDaysBefore());
					List<PolicyExpiryReminderDto> expiringPolicies = policyReminderClient
							.getPoliciesExpiringOn(authorization, expiryDate);
					if (contactsById.isEmpty() && !expiringPolicies.isEmpty()) {
						contactsById = fetchContactsByIds(authorization, expiringPolicies);
					}
					List<SmsCampaignRecipient> expiryRecipients = buildExpiryRecipients(
							expiringPolicies, contactsById);
					boolean processed = createAutomatedCampaign(
							automationUser, settings, policyExpiryCampaignName(today),
							expiryMessage, expiryRecipients, expiryDate, manual);
					if (processed) {
						settings.setLastPolicyExpiryReminderDate(today);
					}
				} catch (FeignException exception) {
					if (manual) {
						throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to fetch expiring policies.", exception);
					}
					logger.error("Unable to fetch expiring policies for SMS reminders in organization {}.",
							settings.getOrganizationId(), exception);
				}
			}
			settingsRepository.save(settings);
	}

	private String reminderMessage(Long templateId, Long organizationId, String defaultMessage) {
		if (templateId == null) {
			return defaultMessage;
		}
		return templateRepository.findByIdAndOrganizationId(templateId, organizationId)
				.map(template -> template.getMessage())
				.orElseGet(() -> {
					logger.error("SMS reminder template {} is unavailable for organization {}.", templateId, organizationId);
					return null;
				});
	}

	private Map<Long, ContactReminderDto> fetchOrganizationContacts(String authorization) {
		Map<Long, ContactReminderDto> contacts = new LinkedHashMap<>();
		ContactReminderPageDto firstPage = contactReminderClient.getContacts(
				authorization, 0, REMINDER_CONTACT_PAGE_SIZE);
		if (firstPage == null || firstPage.contacts() == null) {
			throw new IllegalStateException("The contact service returned an invalid contact page.");
		}
		addContacts(contacts, firstPage.contacts());
		for (int page = 1; page < firstPage.totalPages(); page++) {
			ContactReminderPageDto nextPage = contactReminderClient.getContacts(
					authorization, page, REMINDER_CONTACT_PAGE_SIZE);
			if (nextPage == null || nextPage.contacts() == null) {
				throw new IllegalStateException("The contact service returned an invalid contact page.");
			}
			addContacts(contacts, nextPage.contacts());
		}
		return contacts;
	}

	private Map<Long, ContactReminderDto> fetchContactsByIds(
			String authorization,
			List<PolicyExpiryReminderDto> policies) {
		List<Long> contactIds = policies.stream()
				.map(PolicyExpiryReminderDto::contactId)
				.filter(java.util.Objects::nonNull)
				.distinct()
				.toList();
		Map<Long, ContactReminderDto> contacts = new LinkedHashMap<>();
		for (int offset = 0; offset < contactIds.size(); offset += 100) {
			String ids = contactIds.subList(offset, Math.min(offset + 100, contactIds.size())).stream()
					.map(String::valueOf)
					.collect(java.util.stream.Collectors.joining(","));
			ContactReminderListDto response = contactReminderClient.getContactsByIds(authorization, ids);
			if (response == null) {
				throw new IllegalStateException("The contact service returned an invalid contact list.");
			}
			if (response.contacts() != null) {
				addContacts(contacts, response.contacts());
			}
		}
		return contacts;
	}

	private void addContacts(Map<Long, ContactReminderDto> contacts, List<ContactReminderDto> page) {
		for (ContactReminderDto contact : page) {
			if (contact != null && contact.id() != null) {
				contacts.put(contact.id(), contact);
			}
		}
	}

	private List<SmsCampaignRecipient> buildExpiryRecipients(
			List<PolicyExpiryReminderDto> policies,
			Map<Long, ContactReminderDto> contactsById) {
		List<SmsCampaignRecipient> recipients = new ArrayList<>();
		for (PolicyExpiryReminderDto policy : policies) {
			ContactReminderDto contact = policy.contactId() == null ? null : contactsById.get(policy.contactId());
			if (contact == null) {
				continue;
			}
			SmsCampaignRecipient recipient = toReminderRecipient(contact);
			if (recipient == null || policy.id() == null || policy.endDate() == null) {
				continue;
			}
			recipient.setReminderEventKey("policy:" + policy.id() + ":" + policy.endDate());
			if (policy.policyNumber() != null && !policy.policyNumber().isBlank()) {
				recipient.setPolicyNumber(policy.policyNumber().trim());
			}
			recipients.add(recipient);
		}
		return recipients;
	}

	private SmsCampaignRecipient toBirthdayRecipient(ContactReminderDto contact, LocalDate today) {
		SmsCampaignRecipient recipient = toReminderRecipient(contact);
		if (recipient != null) {
			recipient.setReminderEventKey("birthday:" + contact.id() + ":" + today);
		}
		return recipient;
	}

	private SmsCampaignRecipient toReminderRecipient(ContactReminderDto contact) {
		if (contact.phone() == null || contact.phone().isBlank()) {
			return null;
		}
		try {
			SmsCampaignRecipient recipient = new SmsCampaignRecipient();
			recipient.setFirstName(normalizeName(contact.firstName()));
			recipient.setMiddleName(normalizeName(contact.secondName()));
			recipient.setLastName(normalizeName(contact.lastName()));
			recipient.setMobile(normalizeMobile(contact.phone()));
			recipient.setStatus("PENDING");
			return recipient;
		} catch (ResponseStatusException exception) {
			logger.warn("Skipping automated SMS recipient with invalid phone number for contact {}.", contact.id());
			return null;
		}
	}

	private boolean createAutomatedCampaign(
			User user,
			SmsSettings settings,
			String name,
			String message,
			List<SmsCampaignRecipient> recipients,
			LocalDate eventDate,
			boolean manual) {
		List<SmsCampaignRecipient> existing = new ArrayList<>(campaignRepository
				.findByOrganizationIdAndNameAndType(settings.getOrganizationId(), name, AUTOMATED_CAMPAIGN_TYPE)
				.stream().flatMap(campaign -> campaign.getRecipients().stream()).toList());
		List<String> eventKeys = recipients.stream().map(SmsCampaignRecipient::getReminderEventKey).distinct().toList();
		for (int offset = 0; offset < eventKeys.size(); offset += MAX_RECIPIENTS) {
			existing.addAll(campaignRepository.findReminderRecipientsByEventKeys(settings.getOrganizationId(),
					eventKeys.subList(offset, Math.min(offset + MAX_RECIPIENTS, eventKeys.size()))));
		}
		List<SmsCampaignRecipient> pending = recipients.stream()
				.filter(recipient -> existing.stream().noneMatch(previous ->
						sameReminderEvent(previous, recipient) && !Boolean.TRUE.equals(previous.getProviderRejected())))
				.collect(java.util.stream.Collectors.toMap(SmsCampaignRecipient::getReminderEventKey,
						recipient -> recipient, (first, duplicate) -> first, LinkedHashMap::new))
				.values().stream().toList();
		if (pending.isEmpty()) {
			return true;
		}
		SmsCampaign campaign = new SmsCampaign();
		campaign.setOrganizationId(settings.getOrganizationId());
		campaign.setName(name);
		campaign.setMessage(message.replace("[event_date]", eventDate.toString()));
		campaign.setType(AUTOMATED_CAMPAIGN_TYPE);
		campaign.setTimeZone(settings.getTimeZone());
		ZonedDateTime now = ZonedDateTime.now(ZoneId.of(settings.getTimeZone()));
		ZonedDateTime sendAt = nextAllowedSendTime(settings, now);
		if (sendAt == null) {
			logger.error("Could not find an allowed SMS sending time for organization {} within the next week.",
					settings.getOrganizationId());
			if (manual) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"No SMS sending time is available within the next week.");
			}
			return false;
		}
		campaign.setScheduledAt(sendAt.toLocalDateTime());
		campaign.setCreatedBy(user.getId());
		campaign.setUpdatedBy(user.getId());
		pending.forEach(campaign::addRecipient);
		campaign.setStatus("SCHEDULED");
		campaign.setNextRunAt(sendAt.toInstant());
		campaignRepository.save(campaign);
		return true;
	}

	private boolean sameReminderEvent(SmsCampaignRecipient previous, SmsCampaignRecipient current) {
		if (previous.getReminderEventKey() != null) {
			return previous.getReminderEventKey().equals(current.getReminderEventKey());
		}
		if (!previous.getMobile().equals(current.getMobile())) {
			return false;
		}
		if (current.getReminderEventKey().startsWith("birthday:")) {
			return true;
		}
		if (previous.getPolicyNumber() == null || previous.getPolicyNumber().isBlank()
				|| current.getPolicyNumber() == null || current.getPolicyNumber().isBlank()) {
			return true;
		}
		return Arrays.stream(previous.getPolicyNumber().split(","))
				.map(String::trim).anyMatch(current.getPolicyNumber()::equals);
	}

	private ZonedDateTime nextAllowedSendTime(SmsSettings settings, ZonedDateTime from) {
		ZonedDateTime candidate = from.withSecond(0).withNano(0);
		for (int minute = 0; minute <= 7 * 24 * 60; minute++) {
			if (isWithinSendPolicy(settings, candidate)) {
				return candidate;
			}
			candidate = candidate.plusMinutes(1);
		}
		return null;
	}

	private String birthdayCampaignName(LocalDate today) {
		return "Birthday reminders " + today;
	}

	private String policyExpiryCampaignName(LocalDate today) {
		return "Policy expiry reminders " + today;
	}

	private SmsCampaign createCampaign(User user, SmsCampaignRequest input, String type) {
		validateRecipients(input.recipients());
		SmsCampaign campaign = new SmsCampaign();
		campaign.setOrganizationId(user.getOrganization().getId());
		campaign.setName(input.name().trim());
		campaign.setMessage(input.message().trim());
		campaign.setType(type);
		campaign.setCreatedBy(user.getId());
		campaign.setUpdatedBy(user.getId());

		if ("SCHEDULED".equals(type) && input.calendarEventId() != null) {
			if (input.scheduledAt() != null || (input.recurrenceRule() != null && !input.recurrenceRule().isBlank())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"When a calendar event is selected, its date and recurrence are used automatically.");
			}
			CalendarEvent event = eventRepository.findByIdAndOrganizationId(
					input.calendarEventId(), campaign.getOrganizationId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
							"Calendar event not found for this organization."));
			String eventZone = event.getCalendar().getTimeZone();
			ZoneId zone = ZoneId.of(eventZone);
			LocalDateTime now = LocalDateTime.now(zone);
			LocalDateTime firstOccurrence = event.getStartAt();
			String eventRule = normalizeRecurrenceRule(event.getRecurrenceRule());
			if (firstOccurrence.atZone(zone).toInstant().isBefore(Instant.now())) {
				firstOccurrence = nextOccurrence(event.getStartAt(), eventRule, now);
			}
			if (firstOccurrence == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"This calendar event has no future occurrences to schedule.");
			}
			campaign.setCalendarEventId(event.getId());
			campaign.setCalendarEventTitle(event.getTitle());
			campaign.setTimeZone(eventZone);
			campaign.setScheduledAt(firstOccurrence);
			campaign.setRecurrenceSeedAt(event.getStartAt());
			campaign.setRecurrenceRule(eventRule);
		} else if ("SCHEDULED".equals(type)) {
			if (input.scheduledAt() == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a scheduled date and time.");
			}
			String timeZone = input.timeZone() == null || input.timeZone().isBlank()
					? getSettingsOrDefault(campaign.getOrganizationId()).getTimeZone()
					: input.timeZone().trim();
			ZoneId zone;
			try {
				zone = ZoneId.of(timeZone);
			} catch (DateTimeException exception) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a valid IANA time zone.");
			}
			String recurrenceRule = normalizeRecurrenceRule(input.recurrenceRule());
			campaign.setTimeZone(zone.getId());
			campaign.setScheduledAt(input.scheduledAt());
			campaign.setRecurrenceSeedAt(input.scheduledAt());
			campaign.setRecurrenceRule(recurrenceRule);
		}

		for (SmsRecipientRequest recipientRequest : input.recipients()) {
			SmsCampaignRecipient recipient = new SmsCampaignRecipient();
			recipient.setFirstName(normalizeName(recipientRequest.firstName()));
			recipient.setLastName(normalizeName(recipientRequest.lastName()));
			recipient.setMiddleName(normalizeName(recipientRequest.middleName()));
			recipient.setMobile(normalizeMobile(recipientRequest.mobile()));
			recipient.setStatus("PENDING");
			campaign.addRecipient(recipient);
		}
		return campaign;
	}

	private void validateRecipients(List<SmsRecipientRequest> recipients) {
		if (recipients == null || recipients.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one recipient.");
		}
		if (recipients.size() > MAX_RECIPIENTS) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"A campaign can contain at most " + MAX_RECIPIENTS + " recipients.");
		}
		Set<String> mobileNumbers = new HashSet<>();
		for (SmsRecipientRequest recipient : recipients) {
			if (!mobileNumbers.add(normalizeMobile(recipient.mobile()))) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"A mobile number can only appear once in a campaign.");
			}
		}
	}

	private String normalizeMobile(String value) {
		String mobile = value.trim().replaceAll("[\\s()-]", "");
		if (mobile.startsWith("0")) {
			mobile = "254" + mobile.substring(1);
		} else if (mobile.startsWith("+254")) {
			mobile = mobile.substring(1);
		}
		if (!MOBILE_PATTERN.matcher(mobile).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A recipient has an invalid mobile number.");
		}
		return mobile;
	}

	private String normalizeName(String value) {
		return value == null || value.isBlank() ? "" : value.trim();
	}

	private SmsSettings getSettings(Long organizationId) {
		return settingsRepository.findByOrganizationIdOrderById(organizationId).stream().findFirst().orElse(null);
	}

	private SmsSettings getSettingsOrDefault(Long organizationId) {
		SmsSettings settings = getSettings(organizationId);
		if (settings != null) {
			return settings;
		}
		SmsSettings defaults = new SmsSettings();
		defaults.setEnabled(true);
		defaults.setTimeZone(DEFAULT_TIME_ZONE);
		defaults.setSendWindowStart(LocalDateTime.MIN.toLocalTime());
		defaults.setSendWindowEnd(LocalDateTime.MAX.toLocalTime());
		defaults.setBlockedDays("");
		return defaults;
	}

	private boolean isWithinSendPolicy(SmsSettings settings, ZonedDateTime currentTime) {
		if (settings.getBlockedDays() != null && !settings.getBlockedDays().isBlank()) {
			boolean blocked = Arrays.stream(settings.getBlockedDays().split(","))
					.map(String::trim)
					.anyMatch(day -> day.equalsIgnoreCase(currentTime.getDayOfWeek().name()));
			if (blocked) {
				return false;
			}
		}
		var time = currentTime.toLocalTime();
		var start = settings.getSendWindowStart();
		var end = settings.getSendWindowEnd();
		if (start.isBefore(end)) {
			return !time.isBefore(start) && time.isBefore(end);
		}
		return !time.isBefore(start) || time.isBefore(end);
	}

	private void deliver(SmsCampaign campaign, String eventTitle, LocalDateTime scheduledTime) {
		List<SmsCampaignRecipient> recipients = campaign.getRecipients();
		List<CelcomSmsClient.SmsProviderMessage> messages = new ArrayList<>();
		Map<String, SmsCampaignRecipient> recipientsById = new HashMap<>();
		for (SmsCampaignRecipient recipient : recipients) {
			String message = renderMessage(campaign.getMessage(), recipient, eventTitle, scheduledTime);
			String clientId = recipient.getId() == null
					? "recipient-" + recipients.indexOf(recipient)
					: recipient.getId().toString();
			messages.add(new CelcomSmsClient.SmsProviderMessage(clientId, recipient.getMobile(), message));
			recipientsById.put(clientId, recipient);
			recipient.setStatus("SENDING");
			recipient.setSentAt(null);
			recipient.setError(null);
			recipient.setProviderMessageId(null);
			recipient.setProviderRejected(false);
		}

		boolean providerFailed = false;
		for (int offset = 0; offset < messages.size(); offset += PROVIDER_BATCH_SIZE) {
			List<CelcomSmsClient.SmsProviderMessage> batch = messages.subList(offset,
					Math.min(offset + PROVIDER_BATCH_SIZE, messages.size()));
			try {
				Map<String, CelcomSmsClient.SmsProviderResult> results = celcomSmsClient.sendBulk(batch);
				for (CelcomSmsClient.SmsProviderMessage message : batch) {
					SmsCampaignRecipient recipient = recipientsById.get(message.clientId());
					CelcomSmsClient.SmsProviderResult result = results.get(message.clientId());
					if (result != null && result.accepted()) {
						recipient.setStatus("SENT");
						recipient.setSentAt(LocalDateTime.now());
						recipient.setProviderMessageId(result.messageId());
					} else {
						recipient.setStatus("FAILED");
						recipient.setSentAt(null);
						recipient.setError(result == null ? "The SMS provider returned no recipient result."
								: limitError(result.error()));
						recipient.setProviderRejected(result != null && result.rejected());
						providerFailed = true;
					}
				}
			} catch (SmsProviderException exception) {
				providerFailed = true;
				for (CelcomSmsClient.SmsProviderMessage message : batch) {
					SmsCampaignRecipient recipient = recipientsById.get(message.clientId());
					recipient.setStatus("FAILED");
					recipient.setSentAt(null);
					recipient.setError(limitError(exception.getMessage()));
					recipient.setProviderRejected(exception.isNotSubmitted());
				}
			}
		}

		long sent = recipients.stream().filter(recipient -> "SENT".equals(recipient.getStatus())).count();
		if (sent == recipients.size()) {
			campaign.setStatus("COMPLETED");
		} else if (sent > 0) {
			campaign.setStatus("PARTIAL");
		} else {
			campaign.setStatus("FAILED");
		}
		if (providerFailed && sent == 0) {
			campaign.setStatus("FAILED");
		}
	}

	private void advanceSchedule(SmsCampaign campaign, ZoneId zone) {
		if (campaign.getRecurrenceRule() == null) {
			campaign.setNextRunAt(null);
			return;
		}
		LocalDateTime next = nextOccurrence(campaign.getRecurrenceSeedAt(),
				campaign.getRecurrenceRule(), campaign.getScheduledAt());
		if (next == null) {
			campaign.setNextRunAt(null);
			return;
		}
		campaign.setScheduledAt(next);
		campaign.setNextRunAt(next.atZone(zone).toInstant());
		campaign.setStatus("SCHEDULED");
	}

	private String renderMessage(String template, SmsCampaignRecipient recipient,
			String eventTitle, LocalDateTime scheduledTime) {
		String rendered = template
				.replace("[first_name]", recipient.getFirstName())
				.replace("[last_name]", recipient.getLastName())
				.replace("[middle_name]", recipient.getMiddleName())
				.replace("[policy_number]", recipient.getPolicyNumber() == null ? "" : recipient.getPolicyNumber())
				.replace("[event_name]", eventTitle == null ? "" : eventTitle)
				.replace("[event_date]", scheduledTime == null ? "" : scheduledTime.toLocalDate().toString());
		return rendered;
	}

	private String normalizeRecurrenceRule(String recurrenceRule) {
		if (recurrenceRule == null || recurrenceRule.isBlank()) {
			return null;
		}
		String rule = recurrenceRule.trim();
		if (rule.regionMatches(true, 0, "RRULE:", 0, 6)) {
			rule = rule.substring(6).trim();
		}
		try {
			Recur parsedRule = new Recur(rule);
			if (parsedRule.getFrequency() == null || parsedRule.getCount() == 0 || parsedRule.getInterval() == 0
					|| (parsedRule.getCount() > 0 && parsedRule.getUntil() != null)) {
				throw new IllegalArgumentException("Invalid recurrence limits.");
			}
		} catch (ParseException | IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Choose a valid daily, weekly, or monthly recurrence.");
		}
		return rule;
	}

	private LocalDateTime nextOccurrence(LocalDateTime seedAt, String recurrenceRule, LocalDateTime after) {
		if (recurrenceRule == null || recurrenceRule.isBlank()) {
			return null;
		}
		try {
			Recur recurrence = new Recur(recurrenceRule);
			DateTime seed = toIcalDateTime(seedAt);
			DateTime periodStart = toIcalDateTime(after.plusSeconds(1));
			DateTime periodEnd = toIcalDateTime(after.plusYears(20));
			var dates = recurrence.getDates(seed, periodStart, periodEnd, Value.DATE_TIME, 1);
			if (dates.isEmpty()) {
				return null;
			}
			return LocalDateTime.parse(new DateTime(dates.get(0)).toString(), ICAL_DATE_TIME_FORMAT);
		} catch (ParseException | DateTimeException exception) {
			throw new IllegalStateException("Could not calculate the next SMS recurrence.", exception);
		}
	}

	private DateTime toIcalDateTime(LocalDateTime dateTime) throws ParseException {
		return new DateTime(dateTime.format(ICAL_DATE_TIME_FORMAT));
	}

	private void setAllRecipientsFailed(SmsCampaign campaign, String error) {
		for (SmsCampaignRecipient recipient : campaign.getRecipients()) {
			recipient.setStatus("FAILED");
			recipient.setError(error);
		}
	}

	private String limitError(String error) {
		if (error == null || error.isBlank()) {
			return "SMS provider rejected this message.";
		}
		return error.length() > 255 ? error.substring(0, 255) : error;
	}

	private SmsCampaignDto toDto(SmsCampaign campaign) {
		List<SmsCampaignRecipientDto> recipientDtos = campaign.getRecipients().stream()
				.map(recipient -> new SmsCampaignRecipientDto(recipient.getId(),
						concatName(recipient), recipient.getMobile(), recipient.getStatus(),
						recipient.getProviderMessageId(), recipient.getError()))
				.toList();
		int sentCount = (int) campaign.getRecipients().stream()
				.filter(recipient -> "SENT".equals(recipient.getStatus())).count();
		int failedCount = (int) campaign.getRecipients().stream()
				.filter(recipient -> "FAILED".equals(recipient.getStatus())).count();
		return new SmsCampaignDto(campaign.getId(), campaign.getName(), campaign.getMessage(),
				campaign.getType(), campaign.getStatus(), campaign.getScheduledAt(), campaign.getNextRunAt(),
				campaign.getTimeZone(), campaign.getRecurrenceRule(), campaign.getCalendarEventId(),
				campaign.getCalendarEventTitle(), campaign.getRecipients().size(), sentCount, failedCount,
				campaign.getCreatedAt(), recipientDtos);
	}

	private String concatName(SmsCampaignRecipient recipient) {
		return List.of(recipient.getFirstName(), recipient.getMiddleName(), recipient.getLastName()).stream()
				.filter(name -> name != null && !name.isBlank())
				.reduce((left, right) -> left + " " + right)
				.orElse("");
	}

	private User getCurrentUser(HttpServletRequest request) {
		return contextService.getCurrentUser(request);
	}
}
