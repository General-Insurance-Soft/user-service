package app.g_agent.user_service.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import app.g_agent.user_service.model.NotificationRead;

public interface NotificationReadRepository extends JpaRepository<NotificationRead, Long> {
	List<NotificationRead> findByOrganizationIdAndUserIdAndNotificationKeyIn(
			Long organizationId, Long userId, List<String> keys);
}
