package app.g_agent.user_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.SmsSettings;

public interface SmsSettingsRepository extends JpaRepository<SmsSettings, Long> {

	List<SmsSettings> findByOrganizationIdOrderById(Long organizationId);

	Optional<SmsSettings> findByIdAndOrganizationId(Long id, Long organizationId);

	boolean existsByOrganizationId(Long organizationId);
}
