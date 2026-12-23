package app.g_agent.user_service.service;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.SmsSettingsDto;
import app.g_agent.user_service.dto.SmsSettingsRequest;
import app.g_agent.user_service.model.SmsSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import app.g_agent.user_service.repository.SmsTemplateRepository;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class SmsSettingsService {

	private final SmsSettingsRepository smsSettingsRepository;
	private final ContextService contextService;
	private final SmsTemplateRepository templateRepository;

	public SmsSettingsService(SmsSettingsRepository smsSettingsRepository, ContextService contextService,
			SmsTemplateRepository templateRepository) {
		this.smsSettingsRepository = smsSettingsRepository;
		this.contextService = contextService;
		this.templateRepository = templateRepository;
	}

	@Transactional(readOnly = true)
	public List<SmsSettingsDto> getSettings(HttpServletRequest request) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return smsSettingsRepository.findByOrganizationIdOrderById(organizationId).stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional
	public SmsSettingsDto createSettings(HttpServletRequest request, SmsSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		if (smsSettingsRepository.existsByOrganizationId(organizationId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS settings already exist for this organization.");
		}
		validateSettings(settingsRequest, organizationId);
		SmsSettings settings = new SmsSettings();
		settings.setOrganizationId(organizationId);
		settings.setCreatedBy(user.getId());
		applySettings(settings, settingsRequest);
		settings.setUpdatedBy(user.getId());
		return toDto(smsSettingsRepository.save(settings));
	}

	@Transactional
	public SmsSettingsDto updateSettings(HttpServletRequest request, Long settingsId,
			SmsSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		SmsSettings settings = smsSettingsRepository.findByIdAndOrganizationId(settingsId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SMS settings not found."));
		validateSettings(settingsRequest, organizationId);
		applySettings(settings, settingsRequest);
		settings.setUpdatedBy(user.getId());
		return toDto(smsSettingsRepository.save(settings));
	}

	@Transactional
	public void deleteSettings(HttpServletRequest request, Long settingsId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		SmsSettings settings = smsSettingsRepository.findByIdAndOrganizationId(settingsId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SMS settings not found."));
		smsSettingsRepository.delete(settings);
	}

	private void validateSettings(SmsSettingsRequest request, Long organizationId) {
		try {
			ZoneId.of(request.timeZone().trim());
		} catch (DateTimeException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a valid IANA time zone.");
		}
		if (request.sendWindowStart().equals(request.sendWindowEnd())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"SMS sending start and end times must be different.");
		}
		if (request.policyExpiryRemindersEnabled() && request.policyExpiryDaysBefore() < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Policy expiry reminders must be at least one day in advance.");
		}
		if (request.lowCreditAlertsEnabled() && request.lowCreditThreshold() < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Set a credit threshold greater than zero to enable low-credit alerts.");
		}
		if (request.lowCreditAlertsEnabled()
				&& (request.creditAlertPhone() == null || request.creditAlertPhone().isBlank())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Add an international phone number to receive low-credit alerts.");
		}
		validateTemplate(request.birthdayTemplateId(), organizationId);
		validateTemplate(request.policyExpiryTemplateId(), organizationId);
	}

	private void validateTemplate(Long templateId, Long organizationId) {
		if (templateId != null && templateRepository.findByIdAndOrganizationId(templateId, organizationId).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Selected SMS template was not found for this organization.");
		}
	}

	private void applySettings(SmsSettings settings, SmsSettingsRequest request) {
		settings.setEnabled(request.enabled());
		settings.setTimeZone(request.timeZone().trim());
		settings.setSendWindowStart(request.sendWindowStart());
		settings.setSendWindowEnd(request.sendWindowEnd());
		settings.setBlockedDays(request.blockedDays().stream()
				.distinct()
				.sorted(Comparator.comparingInt(DayOfWeek::getValue))
				.map(DayOfWeek::name)
				.collect(Collectors.joining(",")));
		settings.setBirthdayMessagesEnabled(request.birthdayMessagesEnabled());
		settings.setBirthdayTemplateId(request.birthdayTemplateId());
		settings.setPolicyExpiryRemindersEnabled(request.policyExpiryRemindersEnabled());
		settings.setPolicyExpiryTemplateId(request.policyExpiryTemplateId());
		settings.setPolicyExpiryDaysBefore(request.policyExpiryDaysBefore());
		settings.setLowCreditAlertsEnabled(request.lowCreditAlertsEnabled());
		settings.setLowCreditThreshold(request.lowCreditThreshold());
		settings.setCreditAlertPhone(request.creditAlertPhone() == null ? null : request.creditAlertPhone().trim());
		settings.setRetentionDays(request.retentionDays());
	}

	private SmsSettingsDto toDto(SmsSettings settings) {
		List<DayOfWeek> blockedDays = settings.getBlockedDays().isBlank()
				? List.of()
				: Arrays.stream(settings.getBlockedDays().split(","))
						.map(DayOfWeek::valueOf)
						.sorted(Comparator.comparingInt(DayOfWeek::getValue))
						.toList();
		return new SmsSettingsDto(settings.getId(), settings.isEnabled(), settings.getTimeZone(),
				settings.getSendWindowStart(), settings.getSendWindowEnd(), blockedDays,
				settings.isBirthdayMessagesEnabled(),
				settings.isPolicyExpiryRemindersEnabled(), settings.getPolicyExpiryDaysBefore(),
				settings.isLowCreditAlertsEnabled(), settings.getLowCreditThreshold(), settings.getCreditAlertPhone(),
				settings.getRetentionDays(), settings.getUpdatedAt(), settings.getBirthdayTemplateId(),
				settings.getPolicyExpiryTemplateId());
	}

	private User getCurrentUser(HttpServletRequest request) {
		return contextService.getCurrentUser(request);
	}
}
