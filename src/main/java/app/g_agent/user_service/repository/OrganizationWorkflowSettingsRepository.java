package app.g_agent.user_service.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.OrganizationWorkflowSettings;

public interface OrganizationWorkflowSettingsRepository
		extends JpaRepository<OrganizationWorkflowSettings, Long> {

	Optional<OrganizationWorkflowSettings> findByOrganizationId(Long organizationId);

	Optional<OrganizationWorkflowSettings> findByIdAndOrganizationId(Long id, Long organizationId);
}
