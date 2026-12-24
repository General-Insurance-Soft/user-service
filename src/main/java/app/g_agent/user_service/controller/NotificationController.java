package app.g_agent.user_service.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import app.g_agent.user_service.dto.NotificationInboxDto;
import app.g_agent.user_service.dto.NotificationReadRequest;
import app.g_agent.user_service.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
	private final NotificationService service;

	public NotificationController(NotificationService service) {
		this.service = service;
	}

	@GetMapping
	public NotificationInboxDto getNotifications(HttpServletRequest request) {
		return service.getNotifications(request);
	}

	@PostMapping("/read")
	public Map<String, String> markRead(HttpServletRequest request, @Valid @RequestBody NotificationReadRequest input) {
		service.markRead(request, input.keys());
		return Map.of("message", "Notifications marked as read.");
	}
}
