package app.g_agent.user_service.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.SmsSettings;

public interface SmsSettingsRepository extends JpaRepository<SmsSettings, Long> {

	List<SmsSettings> findByOrganizationIdOrderById(Long organizationId);

	Optional<SmsSettings> findByIdAndOrganizationId(Long id, Long organizationId);

	boolean existsByOrganizationId(Long organizationId);

	boolean existsByOrganizationIdAndBirthdayTemplateIdOrOrganizationIdAndPolicyExpiryTemplateId(
			Long birthdayOrganizationId, Long birthdayTemplateId, Long expiryOrganizationId, Long expiryTemplateId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT settings FROM SmsSettings settings WHERE settings.organizationId = :organizationId")
	Optional<SmsSettings> findByOrganizationIdForUpdate(@Param("organizationId") Long organizationId);
}
