package app.g_agent.user_service.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.SmsTemplateDto;
import app.g_agent.user_service.dto.SmsTemplateRequest;
import app.g_agent.user_service.model.SmsTemplate;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.SmsTemplateRepository;
import app.g_agent.user_service.repository.SmsSettingsRepository;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class SmsTemplateService {

	private final SmsTemplateRepository templateRepository;
	private final ContextService contextService;
	private final SmsSettingsRepository settingsRepository;

	public SmsTemplateService(SmsTemplateRepository templateRepository, ContextService contextService,
			SmsSettingsRepository settingsRepository) {
		this.templateRepository = templateRepository;
		this.contextService = contextService;
		this.settingsRepository = settingsRepository;
	}

	@Transactional(readOnly = true)
	public List<SmsTemplateDto> getTemplates(HttpServletRequest request) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return templateRepository.findTop100ByOrganizationIdOrderByUpdatedAtDesc(organizationId).stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional
	public SmsTemplateDto createTemplate(HttpServletRequest request, SmsTemplateRequest input) {
		User user = getCurrentUser(request);
		validateUniqueName(user.getOrganization().getId(), null, input.name());
		SmsTemplate template = new SmsTemplate();
		template.setOrganizationId(user.getOrganization().getId());
		template.setCreatedBy(user.getId());
		apply(template, input);
		template.setUpdatedBy(user.getId());
		return toDto(templateRepository.save(template));
	}

	@Transactional
	public SmsTemplateDto updateTemplate(HttpServletRequest request, Long templateId, SmsTemplateRequest input) {
		User user = getCurrentUser(request);
		SmsTemplate template = templateRepository.findByIdAndOrganizationId(templateId,
				user.getOrganization().getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SMS template not found."));
		validateUniqueName(user.getOrganization().getId(), templateId, input.name());
		apply(template, input);
		template.setUpdatedBy(user.getId());
		return toDto(templateRepository.save(template));
	}

	@Transactional
	public void deleteTemplate(HttpServletRequest request, Long templateId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		SmsTemplate template = templateRepository.findByIdAndOrganizationId(templateId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SMS template not found."));
		if (settingsRepository.existsByOrganizationIdAndBirthdayTemplateIdOrOrganizationIdAndPolicyExpiryTemplateId(
				organizationId, templateId, organizationId, templateId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"This template is used by automated reminders. Change the reminder settings before deleting it.");
		}
		templateRepository.delete(template);
	}

	private void apply(SmsTemplate template, SmsTemplateRequest input) {
		template.setName(input.name().trim());
		template.setMessage(input.message().trim());
		template.setCategory(input.category().trim());
	}

	private void validateUniqueName(Long organizationId, Long templateId, String name) {
		String normalizedName = name.trim();
		boolean duplicate = templateId == null
				? templateRepository.existsByOrganizationIdAndNameIgnoreCase(organizationId, normalizedName)
				: templateRepository.existsByOrganizationIdAndNameIgnoreCaseAndIdNot(
						organizationId, normalizedName, templateId);
		if (duplicate) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"An SMS template with this name already exists.");
		}
	}

	private SmsTemplateDto toDto(SmsTemplate template) {
		return new SmsTemplateDto(template.getId(), template.getName(), template.getMessage(),
				template.getCategory(), template.getCreatedAt(), template.getUpdatedAt());
	}

	private User getCurrentUser(HttpServletRequest request) {
		return contextService.getCurrentUser(request);
	}
}
