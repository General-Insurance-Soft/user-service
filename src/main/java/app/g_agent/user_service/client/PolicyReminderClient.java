package app.g_agent.user_service.client;

import java.time.LocalDate;
import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import app.g_agent.user_service.dto.PolicyExpiryReminderDto;

@FeignClient(name = "policy-service", path = "/policy-service/api/v1/policy")
public interface PolicyReminderClient {

	@GetMapping("/reminders/expiring")
	List<PolicyExpiryReminderDto> getPoliciesExpiringOn(
			@RequestHeader("Authorization") String authorization,
			@RequestParam("endDate") LocalDate endDate);

	@GetMapping("/reminders/expiring-count")
	long countExpiringPolicies(@RequestHeader("Authorization") String authorization,
			@RequestParam("from") String from, @RequestParam("to") String to);
}
