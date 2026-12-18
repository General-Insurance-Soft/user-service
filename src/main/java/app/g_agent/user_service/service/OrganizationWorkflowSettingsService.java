package app.g_agent.user_service.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.ClaimSettingsDto;
import app.g_agent.user_service.dto.ClaimSettingsRequest;
import app.g_agent.user_service.dto.PaymentSettingsDto;
import app.g_agent.user_service.dto.PaymentSettingsRequest;
import app.g_agent.user_service.dto.PolicySettingsDto;
import app.g_agent.user_service.dto.PolicySettingsRequest;
import app.g_agent.user_service.dto.ProposalSettingsDto;
import app.g_agent.user_service.dto.ProposalSettingsRequest;
import app.g_agent.user_service.model.OrganizationWorkflowSettings;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.OrganizationWorkflowSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class OrganizationWorkflowSettingsService {

	private final OrganizationWorkflowSettingsRepository settingsRepository;
	private final ContextService contextService;

	public OrganizationWorkflowSettingsService(OrganizationWorkflowSettingsRepository settingsRepository,
			ContextService contextService) {
		this.settingsRepository = settingsRepository;
		this.contextService = contextService;
	}

	@Transactional(readOnly = true)
	public List<ProposalSettingsDto> getProposalSettings(HttpServletRequest request) {
		return findSettings(request).filter(OrganizationWorkflowSettings::isProposalConfigured)
				.map(settings -> List.of(toProposalDto(settings)))
				.orElseGet(List::of);
	}

	@Transactional
	public ProposalSettingsDto createProposalSettings(HttpServletRequest request,
			ProposalSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = getOrCreateSettings(user);
		if (settings.isProposalConfigured()) {
			throw settingsAlreadyExist();
		}
		settings.setProposalConfigured(true);
		settings.setProposalRetentionDays(settingsRequest.retentionDays());
		settings.setUpdatedBy(user.getId());
		return toProposalDto(settingsRepository.save(settings));
	}

	@Transactional
	public ProposalSettingsDto updateProposalSettings(HttpServletRequest request, Long settingsId,
			ProposalSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isProposalConfigured()) {
			throw settingsNotFound();
		}
		settings.setProposalRetentionDays(settingsRequest.retentionDays());
		settings.setUpdatedBy(user.getId());
		return toProposalDto(settingsRepository.save(settings));
	}

	@Transactional
	public void deleteProposalSettings(HttpServletRequest request, Long settingsId) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isProposalConfigured()) {
			throw settingsNotFound();
		}
		settings.setProposalConfigured(false);
		settings.setProposalRetentionDays(null);
		deleteIfEmptyOrSave(settings, user);
	}

	@Transactional(readOnly = true)
	public List<PolicySettingsDto> getPolicySettings(HttpServletRequest request) {
		return findSettings(request).filter(OrganizationWorkflowSettings::isPolicyConfigured)
				.map(settings -> List.of(toPolicyDto(settings)))
				.orElseGet(List::of);
	}

	@Transactional
	public PolicySettingsDto createPolicySettings(HttpServletRequest request, PolicySettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = getOrCreateSettings(user);
		if (settings.isPolicyConfigured()) {
			throw settingsAlreadyExist();
		}
		applyPolicySettings(settings, settingsRequest);
		settings.setPolicyConfigured(true);
		settings.setUpdatedBy(user.getId());
		return toPolicyDto(settingsRepository.save(settings));
	}

	@Transactional
	public PolicySettingsDto updatePolicySettings(HttpServletRequest request, Long settingsId,
			PolicySettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isPolicyConfigured()) {
			throw settingsNotFound();
		}
		applyPolicySettings(settings, settingsRequest);
		settings.setUpdatedBy(user.getId());
		return toPolicyDto(settingsRepository.save(settings));
	}

	@Transactional
	public void deletePolicySettings(HttpServletRequest request, Long settingsId) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isPolicyConfigured()) {
			throw settingsNotFound();
		}
		settings.setPolicyConfigured(false);
		settings.setPolicyExpiryRemindersEnabled(false);
		settings.setPolicyFirstAlertDaysBefore(0);
		settings.setPolicyReminderIntervalDays(0);
		settings.setPolicyMaximumAlerts(0);
		settings.setPolicySmsEnabled(false);
		settings.setPolicyRetentionDays(null);
		deleteIfEmptyOrSave(settings, user);
	}

	@Transactional(readOnly = true)
	public List<ClaimSettingsDto> getClaimSettings(HttpServletRequest request) {
		return findSettings(request).filter(OrganizationWorkflowSettings::isClaimConfigured)
				.map(settings -> List.of(toClaimDto(settings)))
				.orElseGet(List::of);
	}

	@Transactional
	public ClaimSettingsDto createClaimSettings(HttpServletRequest request, ClaimSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = getOrCreateSettings(user);
		if (settings.isClaimConfigured()) {
			throw settingsAlreadyExist();
		}
		applyClaimSettings(settings, settingsRequest);
		settings.setClaimConfigured(true);
		settings.setUpdatedBy(user.getId());
		return toClaimDto(settingsRepository.save(settings));
	}

	@Transactional
	public ClaimSettingsDto updateClaimSettings(HttpServletRequest request, Long settingsId,
			ClaimSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isClaimConfigured()) {
			throw settingsNotFound();
		}
		applyClaimSettings(settings, settingsRequest);
		settings.setUpdatedBy(user.getId());
		return toClaimDto(settingsRepository.save(settings));
	}

	@Transactional
	public void deleteClaimSettings(HttpServletRequest request, Long settingsId) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isClaimConfigured()) {
			throw settingsNotFound();
		}
		settings.setClaimConfigured(false);
		settings.setClaimRemindersEnabled(false);
		settings.setClaimReminderAfterDays(0);
		settings.setClaimRetentionDays(null);
		deleteIfEmptyOrSave(settings, user);
	}

	@Transactional(readOnly = true)
	public List<PaymentSettingsDto> getPaymentSettings(HttpServletRequest request) {
		return findSettings(request).filter(OrganizationWorkflowSettings::isPaymentConfigured)
				.map(settings -> List.of(toPaymentDto(settings)))
				.orElseGet(List::of);
	}

	@Transactional
	public PaymentSettingsDto createPaymentSettings(HttpServletRequest request,
			PaymentSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = getOrCreateSettings(user);
		if (settings.isPaymentConfigured()) {
			throw settingsAlreadyExist();
		}
		settings.setPaymentConfigured(true);
		settings.setPaymentReceivedSmsEnabled(settingsRequest.paymentReceivedSmsEnabled());
		settings.setUpdatedBy(user.getId());
		return toPaymentDto(settingsRepository.save(settings));
	}

	@Transactional
	public PaymentSettingsDto updatePaymentSettings(HttpServletRequest request, Long settingsId,
			PaymentSettingsRequest settingsRequest) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isPaymentConfigured()) {
			throw settingsNotFound();
		}
		settings.setPaymentReceivedSmsEnabled(settingsRequest.paymentReceivedSmsEnabled());
		settings.setUpdatedBy(user.getId());
		return toPaymentDto(settingsRepository.save(settings));
	}

	@Transactional
	public void deletePaymentSettings(HttpServletRequest request, Long settingsId) {
		User user = getCurrentUser(request);
		OrganizationWorkflowSettings settings = requireSettings(settingsId, user);
		if (!settings.isPaymentConfigured()) {
			throw settingsNotFound();
		}
		settings.setPaymentConfigured(false);
		settings.setPaymentReceivedSmsEnabled(false);
		deleteIfEmptyOrSave(settings, user);
	}

	private void applyPolicySettings(OrganizationWorkflowSettings settings, PolicySettingsRequest request) {
		settings.setPolicyExpiryRemindersEnabled(request.expiryRemindersEnabled());
		settings.setPolicyFirstAlertDaysBefore(request.firstAlertDaysBefore());
		settings.setPolicyReminderIntervalDays(request.reminderIntervalDays());
		settings.setPolicyMaximumAlerts(request.maximumAlerts());
		settings.setPolicySmsEnabled(request.smsEnabled());
		settings.setPolicyRetentionDays(request.retentionDays());
	}

	private void applyClaimSettings(OrganizationWorkflowSettings settings, ClaimSettingsRequest request) {
		settings.setClaimRemindersEnabled(request.remindersEnabled());
		settings.setClaimReminderAfterDays(request.reminderAfterDays());
		settings.setClaimRetentionDays(request.retentionDays());
	}

	private void deleteIfEmptyOrSave(OrganizationWorkflowSettings settings, User user) {
		settings.setUpdatedBy(user.getId());
		if (!settings.isProposalConfigured() && !settings.isPolicyConfigured()
				&& !settings.isClaimConfigured() && !settings.isPaymentConfigured()) {
			settingsRepository.delete(settings);
		} else {
			settingsRepository.save(settings);
		}
	}

	private java.util.Optional<OrganizationWorkflowSettings> findSettings(HttpServletRequest request) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return settingsRepository.findByOrganizationId(organizationId);
	}

	private OrganizationWorkflowSettings getOrCreateSettings(User user) {
		Long organizationId = user.getOrganization().getId();
		return settingsRepository.findByOrganizationId(organizationId).orElseGet(() -> {
			OrganizationWorkflowSettings settings = new OrganizationWorkflowSettings();
			settings.setOrganizationId(organizationId);
			settings.setCreatedBy(user.getId());
			settings.setUpdatedBy(user.getId());
			return settings;
		});
	}

	private OrganizationWorkflowSettings requireSettings(Long settingsId, User user) {
		return settingsRepository.findByIdAndOrganizationId(settingsId, user.getOrganization().getId())
				.orElseThrow(this::settingsNotFound);
	}

	private ResponseStatusException settingsAlreadyExist() {
		return new ResponseStatusException(HttpStatus.CONFLICT,
				"Settings already exist for this organization.");
	}

	private ResponseStatusException settingsNotFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND,
				"Settings not found for this organization.");
	}

	private ProposalSettingsDto toProposalDto(OrganizationWorkflowSettings settings) {
		return new ProposalSettingsDto(settings.getId(), settings.getProposalRetentionDays(), settings.getUpdatedAt());
	}

	private PolicySettingsDto toPolicyDto(OrganizationWorkflowSettings settings) {
		return new PolicySettingsDto(settings.getId(), settings.isPolicyExpiryRemindersEnabled(),
				settings.getPolicyFirstAlertDaysBefore(), settings.getPolicyReminderIntervalDays(),
				settings.getPolicyMaximumAlerts(), settings.isPolicySmsEnabled(),
				settings.getPolicyRetentionDays(), settings.getUpdatedAt());
	}

	private ClaimSettingsDto toClaimDto(OrganizationWorkflowSettings settings) {
		return new ClaimSettingsDto(settings.getId(), settings.isClaimRemindersEnabled(),
				settings.getClaimReminderAfterDays(), settings.getClaimRetentionDays(), settings.getUpdatedAt());
	}

	private PaymentSettingsDto toPaymentDto(OrganizationWorkflowSettings settings) {
		return new PaymentSettingsDto(settings.getId(), settings.isPaymentReceivedSmsEnabled(),
				settings.getUpdatedAt());
	}

	private User getCurrentUser(HttpServletRequest request) {
		return contextService.getCurrentUser(request);
	}
}
