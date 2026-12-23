package app.g_agent.user_service.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Index;

@Entity
@Table(name = "sms_campaign", indexes = {
		@Index(name = "idx_sms_campaign_org_created", columnList = "organization_id, created_at"),
		@Index(name = "idx_sms_campaign_due", columnList = "status, next_run_at")
})
@EntityListeners(AuditingEntityListener.class)
public class SmsCampaign {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "organization_id", nullable = false)
	private Long organizationId;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(nullable = false, length = 1600)
	private String message;

	@Column(nullable = false, length = 16)
	private String type;

	@Column(nullable = false, length = 16)
	private String status;

	@Column(name = "scheduled_at")
	private LocalDateTime scheduledAt;

	@Column(name = "last_attempt_scheduled_at")
	private LocalDateTime lastAttemptScheduledAt;

	@Column(name = "recurrence_seed_at")
	private LocalDateTime recurrenceSeedAt;

	@Column(name = "next_run_at")
	private Instant nextRunAt;

	@Column(name = "time_zone", length = 64)
	private String timeZone;

	@Column(name = "recurrence_rule", length = 1024)
	private String recurrenceRule;

	@Column(name = "calendar_event_id")
	private Long calendarEventId;

	@Column(name = "calendar_event_title", length = 160)
	private String calendarEventTitle;

	@Column(name = "created_by", nullable = false)
	private Long createdBy;

	@Column(name = "updated_by", nullable = false)
	private Long updatedBy;

	@OneToMany(mappedBy = "campaign", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@OrderBy("id ASC")
	private List<SmsCampaignRecipient> recipients = new ArrayList<>();

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public void addRecipient(SmsCampaignRecipient recipient) {
		recipients.add(recipient);
		recipient.setCampaign(this);
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public Long getOrganizationId() { return organizationId; }
	public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public LocalDateTime getScheduledAt() { return scheduledAt; }
	public void setScheduledAt(LocalDateTime scheduledAt) { this.scheduledAt = scheduledAt; }
	public LocalDateTime getLastAttemptScheduledAt() { return lastAttemptScheduledAt; }
	public void setLastAttemptScheduledAt(LocalDateTime lastAttemptScheduledAt) { this.lastAttemptScheduledAt = lastAttemptScheduledAt; }
	public LocalDateTime getRecurrenceSeedAt() { return recurrenceSeedAt; }
	public void setRecurrenceSeedAt(LocalDateTime recurrenceSeedAt) { this.recurrenceSeedAt = recurrenceSeedAt; }
	public Instant getNextRunAt() { return nextRunAt; }
	public void setNextRunAt(Instant nextRunAt) { this.nextRunAt = nextRunAt; }
	public String getTimeZone() { return timeZone; }
	public void setTimeZone(String timeZone) { this.timeZone = timeZone; }
	public String getRecurrenceRule() { return recurrenceRule; }
	public void setRecurrenceRule(String recurrenceRule) { this.recurrenceRule = recurrenceRule; }
	public Long getCalendarEventId() { return calendarEventId; }
	public void setCalendarEventId(Long calendarEventId) { this.calendarEventId = calendarEventId; }
	public String getCalendarEventTitle() { return calendarEventTitle; }
	public void setCalendarEventTitle(String calendarEventTitle) { this.calendarEventTitle = calendarEventTitle; }
	public Long getCreatedBy() { return createdBy; }
	public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
	public Long getUpdatedBy() { return updatedBy; }
	public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
	public List<SmsCampaignRecipient> getRecipients() { return recipients; }
	public LocalDateTime getCreatedAt() { return createdAt; }
	public LocalDateTime getUpdatedAt() { return updatedAt; }
}
