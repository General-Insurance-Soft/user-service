package app.g_agent.user_service.controller;

import java.util.List;
import java.util.Map;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;

import app.g_agent.user_service.dto.SmsCampaignDto;
import app.g_agent.user_service.dto.SmsCampaignRequest;
import app.g_agent.user_service.dto.SmsTemplateDto;
import app.g_agent.user_service.dto.SmsTemplateRequest;
import app.g_agent.user_service.service.SmsCampaignService;
import app.g_agent.user_service.service.SmsTemplateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/sms")
@Validated
public class SmsController {

	private final SmsCampaignService campaignService;
	private final SmsTemplateService templateService;

	public SmsController(SmsCampaignService campaignService, SmsTemplateService templateService) {
		this.campaignService = campaignService;
		this.templateService = templateService;
	}

	@GetMapping("/templates")
	public List<SmsTemplateDto> getTemplates(HttpServletRequest request) {
		return templateService.getTemplates(request);
	}

	@PostMapping("/templates")
	public ResponseEntity<SmsTemplateDto> createTemplate(HttpServletRequest request,
			@Valid @RequestBody SmsTemplateRequest input) {
		return ResponseEntity.status(HttpStatus.CREATED).body(templateService.createTemplate(request, input));
	}

	@PutMapping("/templates/{templateId}")
	public SmsTemplateDto updateTemplate(HttpServletRequest request, @PathVariable Long templateId,
			@Valid @RequestBody SmsTemplateRequest input) {
		return templateService.updateTemplate(request, templateId, input);
	}

	@DeleteMapping("/templates/{templateId}")
	public Map<String, String> deleteTemplate(HttpServletRequest request, @PathVariable Long templateId) {
		templateService.deleteTemplate(request, templateId);
		return Map.of("message", "SMS template deleted successfully.");
	}

	@GetMapping("/campaigns")
	public List<SmsCampaignDto> getCampaigns(HttpServletRequest request) {
		return campaignService.getCampaigns(request);
	}

	@GetMapping("/campaigns/sent-count")
	public long getSentCount(HttpServletRequest request,
			@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to) {
		return campaignService.getSentCount(request, from, to);
	}

	@PostMapping("/campaigns/send")
	public ResponseEntity<SmsCampaignDto> sendNow(HttpServletRequest request,
			@Valid @RequestBody SmsCampaignRequest input) {
		return ResponseEntity.status(HttpStatus.CREATED).body(campaignService.sendNow(request, input));
	}

	@PostMapping("/campaigns/scheduled")
	public ResponseEntity<SmsCampaignDto> schedule(HttpServletRequest request,
			@Valid @RequestBody SmsCampaignRequest input) {
		return ResponseEntity.status(HttpStatus.CREATED).body(campaignService.schedule(request, input));
	}

	@PostMapping("/scheduler/run")
	public Map<String, String> runScheduler(HttpServletRequest request) {
		campaignService.runScheduler(request);
		return Map.of("message", "SMS scheduler run completed. Check campaign history for delivery results.");
	}

	@DeleteMapping("/campaigns/{campaignId}")
	public Map<String, String> cancelCampaign(HttpServletRequest request, @PathVariable Long campaignId) {
		campaignService.cancel(request, campaignId);
		return Map.of("message", "Scheduled SMS campaign cancelled.");
	}

	@GetMapping("/balance")
	public JsonNode getBalance(HttpServletRequest request) {
		return campaignService.getBalance(request);
	}
}
