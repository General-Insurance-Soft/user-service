package app.g_agent.user_service.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "notification_read", uniqueConstraints = @UniqueConstraint(
		name = "uk_notification_read_user_key", columnNames = { "organization_id", "user_id", "notification_key" }))
public class NotificationRead {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "organization_id", nullable = false)
	private Long organizationId;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "notification_key", nullable = false, length = 200)
	private String notificationKey;

	@Column(name = "read_at", nullable = false)
	private Instant readAt;

	protected NotificationRead() {
	}

	public NotificationRead(Long organizationId, Long userId, String notificationKey) {
		this.organizationId = organizationId;
		this.userId = userId;
		this.notificationKey = notificationKey;
		this.readAt = Instant.now();
	}

	public String getNotificationKey() { return notificationKey; }
}
