package app.g_agent.user_service.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import app.g_agent.user_service.model.CalendarEvent;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

	@Query("""
			SELECT event FROM CalendarEvent event
			WHERE event.organizationId = :organizationId
				AND event.calendar.id IN :calendarIds
				AND event.startAt < :rangeEnd
				AND (event.endAt >= :rangeStart OR event.recurrenceRule IS NOT NULL)
			ORDER BY event.startAt
			""")
	List<CalendarEvent> findEventsInRange(
			@Param("organizationId") Long organizationId,
			@Param("calendarIds") List<Long> calendarIds,
			@Param("rangeStart") LocalDateTime rangeStart,
			@Param("rangeEnd") LocalDateTime rangeEnd);

	Optional<CalendarEvent> findByIdAndOrganizationId(Long id, Long organizationId);

	void deleteByOrganizationIdAndCalendar_Id(Long organizationId, Long calendarId);
}
