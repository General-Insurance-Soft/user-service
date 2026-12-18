package app.g_agent.user_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.BusinessCalendar;

public interface BusinessCalendarRepository extends JpaRepository<BusinessCalendar, Long> {

	List<BusinessCalendar> findByOrganizationIdOrderByCountryCode(Long organizationId);

	List<BusinessCalendar> findByOrganizationIdAndDefaultCalendarTrueOrderByCountryCode(Long organizationId);

	Optional<BusinessCalendar> findByIdAndOrganizationId(Long id, Long organizationId);

	boolean existsByOrganizationIdAndCountryCode(Long organizationId, String countryCode);
}
