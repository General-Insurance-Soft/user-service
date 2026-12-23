package app.g_agent.user_service.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "sms_settings", uniqueConstraints = {
		@UniqueConstraint(name = "uk_sms_settings_organization", columnNames = "organization_id")
})
@EntityListeners(AuditingEntityListener.class)
public class SmsSettings {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "organization_id", nullable = false)
	private Long organizationId;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "time_zone", nullable = false, length = 64)
	private String timeZone;

	@Column(name = "send_window_start", nullable = false)
	private LocalTime sendWindowStart;

	@Column(name = "send_window_end", nullable = false)
	private LocalTime sendWindowEnd;

	@Column(name = "blocked_days", nullable = false, length = 64)
	private String blockedDays;

	@Column(name = "birthday_messages_enabled", nullable = false)
	private boolean birthdayMessagesEnabled;

	@Column(name = "birthday_template_id")
	private Long birthdayTemplateId;

	@Column(name = "policy_expiry_reminders_enabled", nullable = false)
	private boolean policyExpiryRemindersEnabled;

	@Column(name = "policy_expiry_template_id")
	private Long policyExpiryTemplateId;

	@Column(name = "policy_expiry_days_before", nullable = false)
	private int policyExpiryDaysBefore;

	@Column(name = "last_birthday_reminder_date")
	private LocalDate lastBirthdayReminderDate;

	@Column(name = "last_policy_expiry_reminder_date")
	private LocalDate lastPolicyExpiryReminderDate;

	@Column(name = "low_credit_alerts_enabled", nullable = false)
	private boolean lowCreditAlertsEnabled;

	@Column(name = "low_credit_threshold", nullable = false)
	private int lowCreditThreshold;

	@Column(name = "credit_alert_phone", length = 20)
	private String creditAlertPhone;

	@Column(name = "retention_days")
	private Integer retentionDays;

	@Column(name = "created_by", nullable = false)
	private Long createdBy;

	@Column(name = "updated_by", nullable = false)
	private Long updatedBy;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getOrganizationId() {
		return organizationId;
	}

	public void setOrganizationId(Long organizationId) {
		this.organizationId = organizationId;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getTimeZone() {
		return timeZone;
	}

	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}

	public LocalTime getSendWindowStart() {
		return sendWindowStart;
	}

	public void setSendWindowStart(LocalTime sendWindowStart) {
		this.sendWindowStart = sendWindowStart;
	}

	public LocalTime getSendWindowEnd() {
		return sendWindowEnd;
	}

	public void setSendWindowEnd(LocalTime sendWindowEnd) {
		this.sendWindowEnd = sendWindowEnd;
	}

	public String getBlockedDays() {
		return blockedDays;
	}

	public void setBlockedDays(String blockedDays) {
		this.blockedDays = blockedDays;
	}

	public boolean isBirthdayMessagesEnabled() {
		return birthdayMessagesEnabled;
	}

	public void setBirthdayMessagesEnabled(boolean birthdayMessagesEnabled) {
		this.birthdayMessagesEnabled = birthdayMessagesEnabled;
	}

	public Long getBirthdayTemplateId() {
		return birthdayTemplateId;
	}

	public void setBirthdayTemplateId(Long birthdayTemplateId) {
		this.birthdayTemplateId = birthdayTemplateId;
	}

	public boolean isPolicyExpiryRemindersEnabled() {
		return policyExpiryRemindersEnabled;
	}

	public void setPolicyExpiryRemindersEnabled(boolean policyExpiryRemindersEnabled) {
		this.policyExpiryRemindersEnabled = policyExpiryRemindersEnabled;
	}

	public Long getPolicyExpiryTemplateId() {
		return policyExpiryTemplateId;
	}

	public void setPolicyExpiryTemplateId(Long policyExpiryTemplateId) {
		this.policyExpiryTemplateId = policyExpiryTemplateId;
	}

	public int getPolicyExpiryDaysBefore() {
		return policyExpiryDaysBefore;
	}

	public void setPolicyExpiryDaysBefore(int policyExpiryDaysBefore) {
		this.policyExpiryDaysBefore = policyExpiryDaysBefore;
	}

	public LocalDate getLastBirthdayReminderDate() {
		return lastBirthdayReminderDate;
	}

	public void setLastBirthdayReminderDate(LocalDate lastBirthdayReminderDate) {
		this.lastBirthdayReminderDate = lastBirthdayReminderDate;
	}

	public LocalDate getLastPolicyExpiryReminderDate() {
		return lastPolicyExpiryReminderDate;
	}

	public void setLastPolicyExpiryReminderDate(LocalDate lastPolicyExpiryReminderDate) {
		this.lastPolicyExpiryReminderDate = lastPolicyExpiryReminderDate;
	}

	public boolean isLowCreditAlertsEnabled() {
		return lowCreditAlertsEnabled;
	}

	public void setLowCreditAlertsEnabled(boolean lowCreditAlertsEnabled) {
		this.lowCreditAlertsEnabled = lowCreditAlertsEnabled;
	}

	public int getLowCreditThreshold() {
		return lowCreditThreshold;
	}

	public void setLowCreditThreshold(int lowCreditThreshold) {
		this.lowCreditThreshold = lowCreditThreshold;
	}

	public String getCreditAlertPhone() {
		return creditAlertPhone;
	}

	public void setCreditAlertPhone(String creditAlertPhone) {
		this.creditAlertPhone = creditAlertPhone;
	}

	public Integer getRetentionDays() {
		return retentionDays;
	}

	public void setRetentionDays(Integer retentionDays) {
		this.retentionDays = retentionDays;
	}

	public Long getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(Long createdBy) {
		this.createdBy = createdBy;
	}

	public Long getUpdatedBy() {
		return updatedBy;
	}

	public void setUpdatedBy(Long updatedBy) {
		this.updatedBy = updatedBy;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
