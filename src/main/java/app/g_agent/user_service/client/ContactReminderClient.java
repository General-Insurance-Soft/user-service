package app.g_agent.user_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import app.g_agent.user_service.dto.ContactReminderListDto;
import app.g_agent.user_service.dto.ContactReminderPageDto;

@FeignClient(name = "contact-service", path = "/contact-service/api/v1/contact")
public interface ContactReminderClient {

	@GetMapping("/get-contacts")
	ContactReminderPageDto getContacts(
			@RequestHeader("Authorization") String authorization,
			@RequestParam("page") int page,
			@RequestParam("size") int size);

	@GetMapping("/get-contacts-by-ids")
	ContactReminderListDto getContactsByIds(
			@RequestHeader("Authorization") String authorization,
			@RequestParam("contactIds") String contactIds);
}
