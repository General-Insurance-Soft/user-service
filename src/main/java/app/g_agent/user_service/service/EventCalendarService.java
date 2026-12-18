package app.g_agent.user_service.service;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import app.g_agent.user_service.dto.BusinessCalendarDto;
import app.g_agent.user_service.dto.BusinessCalendarRequest;
import app.g_agent.user_service.dto.CalendarCountryDto;
import app.g_agent.user_service.dto.CalendarEventCategory;
import app.g_agent.user_service.dto.CalendarEventDto;
import app.g_agent.user_service.dto.CalendarEventRequest;
import app.g_agent.user_service.model.BusinessCalendar;
import app.g_agent.user_service.model.CalendarEvent;
import app.g_agent.user_service.model.User;
import app.g_agent.user_service.repository.BusinessCalendarRepository;
import app.g_agent.user_service.repository.CalendarEventRepository;
import net.fortuna.ical4j.model.DateTime;
import net.fortuna.ical4j.model.Recur;
import net.fortuna.ical4j.model.parameter.Value;
import de.focus_shift.jollyday.core.Holiday;
import de.focus_shift.jollyday.core.HolidayCalendar;
import de.focus_shift.jollyday.core.HolidayManager;
import de.focus_shift.jollyday.core.ManagerParameters;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class EventCalendarService {

	private static final int MAX_RANGE_DAYS = 366;
	private static final int MAX_OCCURRENCES_PER_SERIES = 5000;
	private static final DateTimeFormatter ICAL_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

	private final BusinessCalendarRepository calendarRepository;
	private final CalendarEventRepository eventRepository;
	private final ContextService contextService;

	public EventCalendarService(BusinessCalendarRepository calendarRepository,
			CalendarEventRepository eventRepository, ContextService contextService) {
		this.calendarRepository = calendarRepository;
		this.eventRepository = eventRepository;
		this.contextService = contextService;
	}

	@Transactional(readOnly = true)
	public List<CalendarCountryDto> getCountries() {
		Set<String> supportedCodes = HolidayCalendar.getSupportedCalendarCodes().stream()
				.filter(code -> code.matches("[A-Z]{2}"))
				.collect(Collectors.toSet());
		return supportedCodes.stream()
				.map(code -> new CalendarCountryDto(code, new Locale("", code).getDisplayCountry(Locale.ENGLISH), true))
				.sorted(Comparator.comparing(CalendarCountryDto::name))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<BusinessCalendarDto> getCalendars(HttpServletRequest request) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		return calendarRepository.findByOrganizationIdOrderByCountryCode(organizationId).stream()
				.map(this::toCalendarDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public BusinessCalendarDto getCalendar(HttpServletRequest request, Long calendarId) {
		User user = getCurrentUser(request);
		return toCalendarDto(requireCalendar(calendarId, user.getOrganization().getId()));
	}

	@Transactional
	public BusinessCalendarDto createCalendar(HttpServletRequest request, BusinessCalendarRequest requestDto) {
		User user = getCurrentUser(request);
		String countryCode = normalizeCountryCode(requestDto.countryCode());
		validateCountry(countryCode);
		validateTimeZone(requestDto.timeZone());
		Long organizationId = user.getOrganization().getId();
		if (calendarRepository.existsByOrganizationIdAndCountryCode(organizationId, countryCode)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"A calendar already exists for this country.");
		}

		BusinessCalendar calendar = new BusinessCalendar();
		calendar.setOrganizationId(organizationId);
		calendar.setCountryCode(countryCode);
		calendar.setTimeZone(requestDto.timeZone());
		calendar.setDefaultCalendar(requestDto.defaultCalendar());
		calendar.setPublicHolidaysEnabled(requestDto.publicHolidaysEnabled());
		calendar.setCreatedBy(user.getId());
		calendar.setUpdatedBy(user.getId());
		return toCalendarDto(calendarRepository.save(calendar));
	}

	@Transactional
	public BusinessCalendarDto updateCalendar(HttpServletRequest request, Long calendarId,
			BusinessCalendarRequest requestDto) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		String countryCode = normalizeCountryCode(requestDto.countryCode());
		validateCountry(countryCode);
		validateTimeZone(requestDto.timeZone());

		BusinessCalendar calendar = requireCalendar(calendarId, organizationId);
		if (!calendar.getCountryCode().equals(countryCode)
				&& calendarRepository.existsByOrganizationIdAndCountryCode(organizationId, countryCode)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"A calendar already exists for this country.");
		}
		calendar.setCountryCode(countryCode);
		calendar.setTimeZone(requestDto.timeZone());
		calendar.setDefaultCalendar(requestDto.defaultCalendar());
		calendar.setPublicHolidaysEnabled(requestDto.publicHolidaysEnabled());
		calendar.setUpdatedBy(user.getId());
		return toCalendarDto(calendarRepository.save(calendar));
	}

	@Transactional
	public void deleteCalendar(HttpServletRequest request, Long calendarId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		BusinessCalendar calendar = requireCalendar(calendarId, organizationId);
		eventRepository.deleteByOrganizationIdAndCalendar_Id(organizationId, calendarId);
		calendarRepository.delete(calendar);
	}

	@Transactional(readOnly = true)
	public List<CalendarEventDto> getEvents(HttpServletRequest request, LocalDate from, LocalDate to,
			Long requestedCalendarId) {
		validateRange(from, to);
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		List<BusinessCalendar> calendars = requestedCalendarId == null
				? calendarRepository.findByOrganizationIdAndDefaultCalendarTrueOrderByCountryCode(organizationId)
				: List.of(requireCalendar(requestedCalendarId, organizationId));
		if (calendars.isEmpty()) {
			return List.of();
		}

		List<Long> calendarIds = calendars.stream().map(BusinessCalendar::getId).toList();
		LocalDateTime rangeStart = from.atStartOfDay();
		LocalDateTime rangeEnd = to.plusDays(1).atStartOfDay();
		List<CalendarEventDto> events = new ArrayList<>();
		for (CalendarEvent event : eventRepository.findEventsInRange(organizationId, calendarIds, rangeStart,
				rangeEnd)) {
			if (event.getRecurrenceRule() == null) {
				events.add(toEventDto(event));
			} else {
				events.addAll(getRecurringEvents(event, rangeStart, rangeEnd));
			}
		}

		for (BusinessCalendar calendar : calendars) {
			if (calendar.isPublicHolidaysEnabled()) {
				events.addAll(getPublicHolidays(calendar, from, to));
			}
		}
		events.sort(Comparator.comparing(CalendarEventDto::startAt).thenComparing(CalendarEventDto::title));
		return events;
	}

	@Transactional(readOnly = true)
	public CalendarEventDto getEvent(HttpServletRequest request, Long eventId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		CalendarEvent event = eventRepository.findByIdAndOrganizationId(eventId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
		return toEventDto(event);
	}

	@Transactional
	public CalendarEventDto createEvent(HttpServletRequest request, CalendarEventRequest requestDto) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		BusinessCalendar calendar = requireCalendar(requestDto.calendarId(), organizationId);
		validateEventTimes(requestDto.startAt(), requestDto.endAt());

		CalendarEvent event = new CalendarEvent();
		event.setOrganizationId(organizationId);
		event.setCalendar(calendar);
		event.setTitle(requestDto.title().trim());
		event.setDescription(normalizeDescription(requestDto.description()));
		event.setCategory(requestDto.category());
		event.setStartAt(requestDto.startAt());
		event.setEndAt(requestDto.endAt());
		event.setAllDay(requestDto.allDay());
		event.setRecurrenceRule(normalizeRecurrenceRule(requestDto.recurrenceRule()));
		event.setCreatedBy(user.getId());
		event.setUpdatedBy(user.getId());
		return toEventDto(eventRepository.save(event));
	}

	@Transactional
	public CalendarEventDto updateEvent(HttpServletRequest request, Long eventId,
			CalendarEventRequest requestDto) {
		User user = getCurrentUser(request);
		Long organizationId = user.getOrganization().getId();
		CalendarEvent event = eventRepository.findByIdAndOrganizationId(eventId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
		BusinessCalendar calendar = requireCalendar(requestDto.calendarId(), organizationId);
		validateEventTimes(requestDto.startAt(), requestDto.endAt());

		event.setCalendar(calendar);
		event.setTitle(requestDto.title().trim());
		event.setDescription(normalizeDescription(requestDto.description()));
		event.setCategory(requestDto.category());
		event.setStartAt(requestDto.startAt());
		event.setEndAt(requestDto.endAt());
		event.setAllDay(requestDto.allDay());
		event.setRecurrenceRule(normalizeRecurrenceRule(requestDto.recurrenceRule()));
		event.setUpdatedBy(user.getId());
		return toEventDto(eventRepository.save(event));
	}

	@Transactional
	public void deleteEvent(HttpServletRequest request, Long eventId) {
		Long organizationId = getCurrentUser(request).getOrganization().getId();
		CalendarEvent event = eventRepository.findByIdAndOrganizationId(eventId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
		eventRepository.delete(event);
	}

	private List<CalendarEventDto> getPublicHolidays(BusinessCalendar calendar, LocalDate from, LocalDate to) {
		HolidayManager holidayManager = HolidayManager.getInstance(
				ManagerParameters.create(calendar.getCountryCode().toLowerCase(Locale.ROOT)));
		return holidayManager.getHolidays(from, to).stream()
				.map(holiday -> toHolidayDto(calendar, holiday))
				.toList();
	}

	private CalendarEventDto toHolidayDto(BusinessCalendar calendar, Holiday holiday) {
		LocalDate date = holiday.getDate();
		String title = holiday.getDescription();
		String id = "holiday-" + calendar.getCountryCode() + "-" + date + "-"
				+ Integer.toUnsignedString(title.hashCode(), 36);
		return new CalendarEventDto(id, calendar.getId(), calendar.getCountryCode(),
				getCountryName(calendar.getCountryCode()), title, null, CalendarEventCategory.PUBLIC_HOLIDAY,
				date.atStartOfDay(), date.atTime(LocalTime.MAX), date.atStartOfDay(), date.atTime(LocalTime.MAX),
				null, calendar.getTimeZone(), true, true, null);
	}

	private BusinessCalendarDto toCalendarDto(BusinessCalendar calendar) {
		return new BusinessCalendarDto(calendar.getId(), calendar.getCountryCode(),
				getCountryName(calendar.getCountryCode()), calendar.getTimeZone(), calendar.isDefaultCalendar(),
				calendar.isPublicHolidaysEnabled(), calendar.getUpdatedAt());
	}

	private CalendarEventDto toEventDto(CalendarEvent event) {
		return toOccurrenceDto(event, event.getStartAt(), event.getEndAt());
	}

	private CalendarEventDto toOccurrenceDto(CalendarEvent event, LocalDateTime occurrenceStart,
			LocalDateTime occurrenceEnd) {
		BusinessCalendar calendar = event.getCalendar();
		return new CalendarEventDto(event.getId().toString(), calendar.getId(), calendar.getCountryCode(),
				getCountryName(calendar.getCountryCode()), event.getTitle(), event.getDescription(),
				event.getCategory(), occurrenceStart, occurrenceEnd, event.getStartAt(), event.getEndAt(),
				event.getRecurrenceRule(), calendar.getTimeZone(), event.isAllDay(), false, event.getUpdatedAt());
	}

	private List<CalendarEventDto> getRecurringEvents(CalendarEvent event, LocalDateTime rangeStart,
			LocalDateTime rangeEnd) {
		Recur recurrence;
		try {
			recurrence = new Recur(event.getRecurrenceRule());
		} catch (ParseException | IllegalArgumentException exception) {
			throw new IllegalStateException("Stored calendar recurrence rule is invalid.", exception);
		}

		Duration duration = Duration.between(event.getStartAt(), event.getEndAt());
		LocalDateTime occurrenceRangeStart = rangeStart.minus(duration);
		if (occurrenceRangeStart.isBefore(event.getStartAt())) {
			occurrenceRangeStart = event.getStartAt();
		}
		DateTime seed = toIcalDateTime(event.getStartAt());
		DateTime periodStart = toIcalDateTime(occurrenceRangeStart);
		DateTime periodEnd = toIcalDateTime(rangeEnd.minusSeconds(1));
		var occurrenceDates = recurrence.getDates(seed, periodStart, periodEnd, Value.DATE_TIME,
				MAX_OCCURRENCES_PER_SERIES + 1);
		if (occurrenceDates.size() > MAX_OCCURRENCES_PER_SERIES) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
					"An event recurrence produces too many occurrences for this date range.");
		}

		List<CalendarEventDto> occurrences = new ArrayList<>(occurrenceDates.size());
		for (Date occurrenceDate : occurrenceDates) {
			LocalDateTime occurrenceStart = LocalDateTime.parse(new DateTime(occurrenceDate).toString(),
					ICAL_DATE_TIME_FORMAT);
			LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
			if (occurrenceStart.isBefore(rangeEnd) && !occurrenceEnd.isBefore(rangeStart)) {
				occurrences.add(toOccurrenceDto(event, occurrenceStart, occurrenceEnd));
			}
		}
		return occurrences;
	}

	private DateTime toIcalDateTime(LocalDateTime dateTime) {
		try {
			return new DateTime(dateTime.format(ICAL_DATE_TIME_FORMAT));
		} catch (ParseException exception) {
			throw new IllegalStateException("Could not format calendar date for recurrence expansion.", exception);
		}
	}

	private String normalizeRecurrenceRule(String recurrenceRule) {
		if (recurrenceRule == null || recurrenceRule.isBlank()) {
			return null;
		}
		String normalizedRule = recurrenceRule.trim();
		if (normalizedRule.regionMatches(true, 0, "RRULE:", 0, "RRULE:".length())) {
			normalizedRule = normalizedRule.substring("RRULE:".length()).trim();
		}
		try {
			Recur parsedRule = new Recur(normalizedRule);
			if (parsedRule.getFrequency() == null || parsedRule.getCount() == 0 || parsedRule.getInterval() == 0
					|| (parsedRule.getCount() > 0 && parsedRule.getUntil() != null)) {
				throw new IllegalArgumentException("The recurrence rule contains invalid frequency limits.");
			}
		} catch (ParseException | IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Use a valid RFC 5545 recurrence rule with a FREQ value.");
		}
		return normalizedRule;
	}

	private BusinessCalendar requireCalendar(Long calendarId, Long organizationId) {
		return calendarRepository.findByIdAndOrganizationId(calendarId, organizationId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Calendar not found."));
	}

	private User getCurrentUser(HttpServletRequest request) {
		return contextService.getCurrentUser(request);
	}

	private void validateCountry(String countryCode) {
		if (!HolidayCalendar.getSupportedCalendarCodes().contains(countryCode)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Public holiday calendars are not available for this country.");
		}
	}

	private String normalizeCountryCode(String countryCode) {
		return countryCode.trim().toUpperCase(Locale.ROOT);
	}

	private String getCountryName(String countryCode) {
		return new Locale("", countryCode).getDisplayCountry(Locale.ENGLISH);
	}

	private void validateTimeZone(String timeZone) {
		try {
			ZoneId.of(timeZone);
		} catch (DateTimeException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a valid IANA time zone.");
		}
	}

	private void validateEventTimes(LocalDateTime startAt, LocalDateTime endAt) {
		if (endAt.isBefore(startAt)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Event end date and time must be on or after the start.");
		}
	}

	private void validateRange(LocalDate from, LocalDate to) {
		if (to.isBefore(from)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end date must not be before the start date.");
		}
		if (to.toEpochDay() - from.toEpochDay() > MAX_RANGE_DAYS) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Calendar queries can cover at most 367 days.");
		}
	}

	private String normalizeDescription(String description) {
		return description == null || description.isBlank() ? null : description.trim();
	}
}
