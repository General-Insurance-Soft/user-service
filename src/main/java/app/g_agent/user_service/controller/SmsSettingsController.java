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

import app.g_agent.user_service.dto.SmsSettingsDto;
import app.g_agent.user_service.dto.SmsSettingsRequest;
import app.g_agent.user_service.service.SmsSettingsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/sms-settings")
@Validated
public class SmsSettingsController {

	private final SmsSettingsService smsSettingsService;

	public SmsSettingsController(SmsSettingsService smsSettingsService) {
		this.smsSettingsService = smsSettingsService;
	}

	@GetMapping
	public List<SmsSettingsDto> getSettings(HttpServletRequest request) {
		return smsSettingsService.getSettings(request);
	}

	@PostMapping
	public ResponseEntity<SmsSettingsDto> createSettings(HttpServletRequest request,
			@Valid @RequestBody SmsSettingsRequest settingsRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(smsSettingsService.createSettings(request, settingsRequest));
	}

	@PutMapping("/{settingsId}")
	public SmsSettingsDto updateSettings(HttpServletRequest request, @PathVariable Long settingsId,
			@Valid @RequestBody SmsSettingsRequest settingsRequest) {
		return smsSettingsService.updateSettings(request, settingsId, settingsRequest);
	}

	@DeleteMapping("/{settingsId}")
	public Map<String, String> deleteSettings(HttpServletRequest request, @PathVariable Long settingsId) {
		smsSettingsService.deleteSettings(request, settingsId);
		return Map.of("message", "SMS settings deleted successfully.");
	}
}
