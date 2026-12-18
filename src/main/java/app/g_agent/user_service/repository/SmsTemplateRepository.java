package app.g_agent.user_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.SmsTemplate;

public interface SmsTemplateRepository extends JpaRepository<SmsTemplate, Long> {
	List<SmsTemplate> findTop100ByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
	Optional<SmsTemplate> findByIdAndOrganizationId(Long id, Long organizationId);
	boolean existsByOrganizationIdAndNameIgnoreCase(Long organizationId, String name);
	boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(Long organizationId, String name, Long id);
}
