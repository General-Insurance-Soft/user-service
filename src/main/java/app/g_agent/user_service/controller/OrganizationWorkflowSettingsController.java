package app.g_agent.user_service.controller;

import java.util.List;
import java.util.Map;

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
import org.springframework.web.bind.annotation.RestController;

import app.g_agent.user_service.dto.ClaimSettingsDto;
import app.g_agent.user_service.dto.ClaimSettingsRequest;
import app.g_agent.user_service.dto.PaymentSettingsDto;
import app.g_agent.user_service.dto.PaymentSettingsRequest;
import app.g_agent.user_service.dto.PolicySettingsDto;
import app.g_agent.user_service.dto.PolicySettingsRequest;
import app.g_agent.user_service.dto.ProposalSettingsDto;
import app.g_agent.user_service.dto.ProposalSettingsRequest;
import app.g_agent.user_service.service.OrganizationWorkflowSettingsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/general-settings")
@Validated
public class OrganizationWorkflowSettingsController {

	private final OrganizationWorkflowSettingsService settingsService;

	public OrganizationWorkflowSettingsController(OrganizationWorkflowSettingsService settingsService) {
		this.settingsService = settingsService;
	}

	@GetMapping("/proposal")
	public List<ProposalSettingsDto> getProposalSettings(HttpServletRequest request) {
		return settingsService.getProposalSettings(request);
	}

	@PostMapping("/proposal")
	public ResponseEntity<ProposalSettingsDto> createProposalSettings(HttpServletRequest request,
			@Valid @RequestBody ProposalSettingsRequest settingsRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(settingsService.createProposalSettings(request, settingsRequest));
	}

	@PutMapping("/proposal/{settingsId}")
	public ProposalSettingsDto updateProposalSettings(HttpServletRequest request, @PathVariable Long settingsId,
			@Valid @RequestBody ProposalSettingsRequest settingsRequest) {
		return settingsService.updateProposalSettings(request, settingsId, settingsRequest);
	}

	@DeleteMapping("/proposal/{settingsId}")
	public Map<String, String> deleteProposalSettings(HttpServletRequest request, @PathVariable Long settingsId) {
		settingsService.deleteProposalSettings(request, settingsId);
		return Map.of("message", "Proposal settings deleted successfully.");
	}

	@GetMapping("/policy")
	public List<PolicySettingsDto> getPolicySettings(HttpServletRequest request) {
		return settingsService.getPolicySettings(request);
	}

	@PostMapping("/policy")
	public ResponseEntity<PolicySettingsDto> createPolicySettings(HttpServletRequest request,
			@Valid @RequestBody PolicySettingsRequest settingsRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(settingsService.createPolicySettings(request, settingsRequest));
	}

	@PutMapping("/policy/{settingsId}")
	public PolicySettingsDto updatePolicySettings(HttpServletRequest request, @PathVariable Long settingsId,
			@Valid @RequestBody PolicySettingsRequest settingsRequest) {
		return settingsService.updatePolicySettings(request, settingsId, settingsRequest);
	}

	@DeleteMapping("/policy/{settingsId}")
	public Map<String, String> deletePolicySettings(HttpServletRequest request, @PathVariable Long settingsId) {
		settingsService.deletePolicySettings(request, settingsId);
		return Map.of("message", "Policy settings deleted successfully.");
	}

	@GetMapping("/claim")
	public List<ClaimSettingsDto> getClaimSettings(HttpServletRequest request) {
		return settingsService.getClaimSettings(request);
	}

	@PostMapping("/claim")
	public ResponseEntity<ClaimSettingsDto> createClaimSettings(HttpServletRequest request,
			@Valid @RequestBody ClaimSettingsRequest settingsRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(settingsService.createClaimSettings(request, settingsRequest));
	}

	@PutMapping("/claim/{settingsId}")
	public ClaimSettingsDto updateClaimSettings(HttpServletRequest request, @PathVariable Long settingsId,
			@Valid @RequestBody ClaimSettingsRequest settingsRequest) {
		return settingsService.updateClaimSettings(request, settingsId, settingsRequest);
	}

	@DeleteMapping("/claim/{settingsId}")
	public Map<String, String> deleteClaimSettings(HttpServletRequest request, @PathVariable Long settingsId) {
		settingsService.deleteClaimSettings(request, settingsId);
		return Map.of("message", "Claim settings deleted successfully.");
	}

	@GetMapping("/payment")
	public List<PaymentSettingsDto> getPaymentSettings(HttpServletRequest request) {
		return settingsService.getPaymentSettings(request);
	}

	@PostMapping("/payment")
	public ResponseEntity<PaymentSettingsDto> createPaymentSettings(HttpServletRequest request,
			@Valid @RequestBody PaymentSettingsRequest settingsRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(settingsService.createPaymentSettings(request, settingsRequest));
	}

	@PutMapping("/payment/{settingsId}")
	public PaymentSettingsDto updatePaymentSettings(HttpServletRequest request, @PathVariable Long settingsId,
			@Valid @RequestBody PaymentSettingsRequest settingsRequest) {
		return settingsService.updatePaymentSettings(request, settingsId, settingsRequest);
	}

	@DeleteMapping("/payment/{settingsId}")
	public Map<String, String> deletePaymentSettings(HttpServletRequest request, @PathVariable Long settingsId) {
		settingsService.deletePaymentSettings(request, settingsId);
		return Map.of("message", "Payment settings deleted successfully.");
	}
}
