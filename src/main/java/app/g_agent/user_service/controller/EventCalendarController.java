package app.g_agent.user_service.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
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

import app.g_agent.user_service.dto.BusinessCalendarDto;
import app.g_agent.user_service.dto.BusinessCalendarRequest;
import app.g_agent.user_service.dto.CalendarCountryDto;
import app.g_agent.user_service.dto.CalendarEventDto;
import app.g_agent.user_service.dto.CalendarEventRequest;
import app.g_agent.user_service.service.EventCalendarService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/event-calendar")
@Validated
public class EventCalendarController {

	private final EventCalendarService eventCalendarService;

	public EventCalendarController(EventCalendarService eventCalendarService) {
		this.eventCalendarService = eventCalendarService;
	}

	@GetMapping("/countries")
	public List<CalendarCountryDto> getCountries() {
		return eventCalendarService.getCountries();
	}

	@GetMapping("/calendars")
	public List<BusinessCalendarDto> getCalendars(HttpServletRequest request) {
		return eventCalendarService.getCalendars(request);
	}

	@GetMapping("/calendars/{calendarId}")
	public BusinessCalendarDto getCalendar(HttpServletRequest request, @PathVariable Long calendarId) {
		return eventCalendarService.getCalendar(request, calendarId);
	}

	@PostMapping("/calendars")
	public ResponseEntity<BusinessCalendarDto> createCalendar(HttpServletRequest request,
			@Valid @RequestBody BusinessCalendarRequest calendarRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(eventCalendarService.createCalendar(request, calendarRequest));
	}

	@PutMapping("/calendars/{calendarId}")
	public BusinessCalendarDto updateCalendar(HttpServletRequest request, @PathVariable Long calendarId,
			@Valid @RequestBody BusinessCalendarRequest calendarRequest) {
		return eventCalendarService.updateCalendar(request, calendarId, calendarRequest);
	}

	@DeleteMapping("/calendars/{calendarId}")
	public Map<String, String> deleteCalendar(HttpServletRequest request, @PathVariable Long calendarId) {
		eventCalendarService.deleteCalendar(request, calendarId);
		return Map.of("message", "Calendar deleted successfully.");
	}

	@GetMapping("/events")
	public List<CalendarEventDto> getEvents(
			HttpServletRequest request,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) Long calendarId) {
		return eventCalendarService.getEvents(request, from, to, calendarId);
	}

	@GetMapping("/events/{eventId}")
	public CalendarEventDto getEvent(HttpServletRequest request, @PathVariable Long eventId) {
		return eventCalendarService.getEvent(request, eventId);
	}

	@PostMapping("/events")
	public ResponseEntity<CalendarEventDto> createEvent(HttpServletRequest request,
			@Valid @RequestBody CalendarEventRequest eventRequest) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(eventCalendarService.createEvent(request, eventRequest));
	}

	@PutMapping("/events/{eventId}")
	public CalendarEventDto updateEvent(HttpServletRequest request, @PathVariable Long eventId,
			@Valid @RequestBody CalendarEventRequest eventRequest) {
		return eventCalendarService.updateEvent(request, eventId, eventRequest);
	}

	@DeleteMapping("/events/{eventId}")
	public Map<String, String> deleteEvent(HttpServletRequest request, @PathVariable Long eventId) {
		eventCalendarService.deleteEvent(request, eventId);
		return Map.of("message", "Event deleted successfully.");
	}
}
