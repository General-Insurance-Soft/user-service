package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import app.g_agent.user_service.dto.BusinessCalendarRequest;
import app.g_agent.user_service.dto.CalendarEventRequest;
import app.g_agent.user_service.dto.CalendarEventCategory;
import app.g_agent.user_service.model.BusinessCalendar;
import app.g_agent.user_service.model.CalendarEvent;
import app.g_agent.user_service.model.Organization;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.BusinessCalendarRepository;
import app.g_agent.user_service.repository.CalendarEventRepository;
import jakarta.servlet.http.HttpServletRequest;

@ExtendWith(MockitoExtension.class)
class EventCalendarServiceTest {

	@Mock
	private BusinessCalendarRepository calendarRepository;
	@Mock
	private CalendarEventRepository eventRepository;
	@Mock
	private ContextService contextService;
	@Mock
	private HttpServletRequest request;

	private EventCalendarService service;
	private User user;

	@BeforeEach
	void setUp() {
		service = new EventCalendarService(calendarRepository, eventRepository, contextService);
		Organization organization = new Organization();
		organization.setId(42L);
		user = new User();
		user.setId(7L);
		user.setOrganization(organization);
	}

	@Test
	void exposesSupportedCountryCalendarsByIsoCode() {
		assertTrue(service.getCountries().stream().anyMatch(country -> country.code().equals("KE")
				&& country.name().equals("Kenya") && country.hasPublicHolidays()));
		assertTrue(service.getCountries().stream().allMatch(country -> country.code().matches("[A-Z]{2}")));
	}

	@Test
	void createsCalendarWithinCurrentOrganization() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		when(calendarRepository.existsByOrganizationIdAndCountryCode(42L, "KE")).thenReturn(false);
		when(calendarRepository.save(any(BusinessCalendar.class))).thenAnswer(invocation -> {
			BusinessCalendar calendar = invocation.getArgument(0);
			calendar.setId(11L);
			return calendar;
		});

		var result = service.createCalendar(request,
				new BusinessCalendarRequest("ke", "Africa/Nairobi", true, true));

		ArgumentCaptor<BusinessCalendar> calendarCaptor = ArgumentCaptor.forClass(BusinessCalendar.class);
		verify(calendarRepository).save(calendarCaptor.capture());
		assertEquals(42L, calendarCaptor.getValue().getOrganizationId());
		assertEquals(7L, calendarCaptor.getValue().getCreatedBy());
		assertEquals("KE", result.countryCode());
		assertEquals("Kenya", result.countryName());
	}

	@Test
	void includesBuiltInPublicHolidaysForDefaultCalendars() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setId(3L);
		calendar.setOrganizationId(42L);
		calendar.setCountryCode("US");
		calendar.setTimeZone("America/New_York");
		calendar.setDefaultCalendar(true);
		calendar.setPublicHolidaysEnabled(true);
		when(calendarRepository.findByOrganizationIdAndDefaultCalendarTrueOrderByCountryCode(42L))
				.thenReturn(List.of(calendar));
		when(eventRepository.findEventsInRange(eq(42L), anyList(), any(LocalDateTime.class),
				any(LocalDateTime.class))).thenReturn(List.of());

		var events = service.getEvents(request, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), null);

		assertTrue(events.stream().anyMatch(event -> event.category() == CalendarEventCategory.PUBLIC_HOLIDAY
				&& event.startAt().toLocalDate().equals(LocalDate.of(2026, 1, 1))
				&& event.builtIn()));
	}

	@Test
	void expandsRecurringEventsInRequestedDateRangeAndRetainsSeriesDetails() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setId(3L);
		calendar.setOrganizationId(42L);
		calendar.setCountryCode("KE");
		calendar.setTimeZone("Africa/Nairobi");
		calendar.setPublicHolidaysEnabled(false);
		when(calendarRepository.findByIdAndOrganizationId(3L, 42L)).thenReturn(Optional.of(calendar));

		CalendarEvent recurringEvent = new CalendarEvent();
		recurringEvent.setId(19L);
		recurringEvent.setOrganizationId(42L);
		recurringEvent.setCalendar(calendar);
		recurringEvent.setTitle("Weekly meeting");
		recurringEvent.setCategory(CalendarEventCategory.MEETING);
		recurringEvent.setStartAt(LocalDateTime.of(2010, 1, 4, 9, 0));
		recurringEvent.setEndAt(LocalDateTime.of(2010, 1, 4, 10, 0));
		recurringEvent.setRecurrenceRule("FREQ=WEEKLY;BYDAY=MO");
		when(eventRepository.findEventsInRange(eq(42L), anyList(), any(LocalDateTime.class),
				any(LocalDateTime.class))).thenReturn(List.of(recurringEvent));

		var events = service.getEvents(request, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 3L);

		assertEquals(4, events.size());
		assertEquals(LocalDateTime.of(2026, 1, 5, 9, 0), events.get(0).startAt());
		assertEquals(LocalDateTime.of(2010, 1, 4, 9, 0), events.get(0).seriesStartAt());
		assertEquals("FREQ=WEEKLY;BYDAY=MO", events.get(0).recurrenceRule());
		assertTrue(events.stream().allMatch(event -> event.id().equals("19")));
	}

	@Test
	void dailyRecurringEventKeepsItsScheduledTimeForEachOccurrence() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setId(3L);
		calendar.setOrganizationId(42L);
		calendar.setCountryCode("KE");
		calendar.setTimeZone("Africa/Nairobi");
		calendar.setPublicHolidaysEnabled(false);
		when(calendarRepository.findByIdAndOrganizationId(3L, 42L)).thenReturn(Optional.of(calendar));

		CalendarEvent recurringEvent = new CalendarEvent();
		recurringEvent.setId(20L);
		recurringEvent.setOrganizationId(42L);
		recurringEvent.setCalendar(calendar);
		recurringEvent.setTitle("Daily promotion");
		recurringEvent.setCategory(CalendarEventCategory.PROMOTION);
		recurringEvent.setStartAt(LocalDateTime.of(2026, 1, 1, 17, 0));
		recurringEvent.setEndAt(LocalDateTime.of(2026, 1, 1, 17, 15));
		recurringEvent.setRecurrenceRule("FREQ=DAILY;COUNT=3");
		when(eventRepository.findEventsInRange(eq(42L), anyList(), any(LocalDateTime.class),
				any(LocalDateTime.class))).thenReturn(List.of(recurringEvent));

		var events = service.getEvents(request, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3), 3L);

		assertEquals(3, events.size());
		assertTrue(events.stream().allMatch(event -> event.startAt().toLocalTime().equals(LocalTime.of(17, 0))));
	}

	@Test
	void rejectsMalformedRecurrenceRules() {
		when(contextService.getCurrentUser(request)).thenReturn(user);
		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setId(3L);
		calendar.setOrganizationId(42L);
		when(calendarRepository.findByIdAndOrganizationId(3L, 42L)).thenReturn(Optional.of(calendar));

		org.springframework.web.server.ResponseStatusException exception = org.junit.jupiter.api.Assertions
				.assertThrows(org.springframework.web.server.ResponseStatusException.class,
						() -> service.createEvent(request, new CalendarEventRequest(3L, "Bad recurrence", null,
								CalendarEventCategory.OTHER, LocalDateTime.of(2026, 1, 1, 9, 0),
								LocalDateTime.of(2026, 1, 1, 10, 0), false, "NOT_A_RULE")));

		assertEquals(400, exception.getStatusCode().value());
	}
}
