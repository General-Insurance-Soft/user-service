package app.g_agent.user_service.model;

import java.time.LocalDateTime;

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
@Table(name = "organization_workflow_settings", uniqueConstraints = {
		@UniqueConstraint(name = "uk_workflow_settings_organization", columnNames = "organization_id")
})
@EntityListeners(AuditingEntityListener.class)
public class OrganizationWorkflowSettings {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "organization_id", nullable = false)
	private Long organizationId;

	@Column(name = "proposal_configured", nullable = false)
	private boolean proposalConfigured;

	@Column(name = "proposal_retention_days")
	private Integer proposalRetentionDays;

	@Column(name = "policy_configured", nullable = false)
	private boolean policyConfigured;

	@Column(name = "policy_expiry_enabled", nullable = false)
	private boolean policyExpiryRemindersEnabled;

	@Column(name = "policy_first_alert_days", nullable = false)
	private int policyFirstAlertDaysBefore;

	@Column(name = "policy_reminder_interval_days", nullable = false)
	private int policyReminderIntervalDays;

	@Column(name = "policy_maximum_alerts", nullable = false)
	private int policyMaximumAlerts;

	@Column(name = "policy_sms_enabled", nullable = false)
	private boolean policySmsEnabled;

	@Column(name = "policy_retention_days")
	private Integer policyRetentionDays;

	@Column(name = "claim_configured", nullable = false)
	private boolean claimConfigured;

	@Column(name = "claim_reminders_enabled", nullable = false)
	private boolean claimRemindersEnabled;

	@Column(name = "claim_reminder_after_days", nullable = false)
	private int claimReminderAfterDays;

	@Column(name = "claim_retention_days")
	private Integer claimRetentionDays;

	@Column(name = "payment_configured", nullable = false)
	private boolean paymentConfigured;

	@Column(name = "payment_received_sms_enabled", nullable = false)
	private boolean paymentReceivedSmsEnabled;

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

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public Long getOrganizationId() { return organizationId; }
	public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
	public boolean isProposalConfigured() { return proposalConfigured; }
	public void setProposalConfigured(boolean proposalConfigured) { this.proposalConfigured = proposalConfigured; }
	public Integer getProposalRetentionDays() { return proposalRetentionDays; }
	public void setProposalRetentionDays(Integer proposalRetentionDays) { this.proposalRetentionDays = proposalRetentionDays; }
	public boolean isPolicyConfigured() { return policyConfigured; }
	public void setPolicyConfigured(boolean policyConfigured) { this.policyConfigured = policyConfigured; }
	public boolean isPolicyExpiryRemindersEnabled() { return policyExpiryRemindersEnabled; }
	public void setPolicyExpiryRemindersEnabled(boolean value) { this.policyExpiryRemindersEnabled = value; }
	public int getPolicyFirstAlertDaysBefore() { return policyFirstAlertDaysBefore; }
	public void setPolicyFirstAlertDaysBefore(int value) { this.policyFirstAlertDaysBefore = value; }
	public int getPolicyReminderIntervalDays() { return policyReminderIntervalDays; }
	public void setPolicyReminderIntervalDays(int value) { this.policyReminderIntervalDays = value; }
	public int getPolicyMaximumAlerts() { return policyMaximumAlerts; }
	public void setPolicyMaximumAlerts(int value) { this.policyMaximumAlerts = value; }
	public boolean isPolicySmsEnabled() { return policySmsEnabled; }
	public void setPolicySmsEnabled(boolean policySmsEnabled) { this.policySmsEnabled = policySmsEnabled; }
	public Integer getPolicyRetentionDays() { return policyRetentionDays; }
	public void setPolicyRetentionDays(Integer policyRetentionDays) { this.policyRetentionDays = policyRetentionDays; }
	public boolean isClaimConfigured() { return claimConfigured; }
	public void setClaimConfigured(boolean claimConfigured) { this.claimConfigured = claimConfigured; }
	public boolean isClaimRemindersEnabled() { return claimRemindersEnabled; }
	public void setClaimRemindersEnabled(boolean claimRemindersEnabled) { this.claimRemindersEnabled = claimRemindersEnabled; }
	public int getClaimReminderAfterDays() { return claimReminderAfterDays; }
	public void setClaimReminderAfterDays(int claimReminderAfterDays) { this.claimReminderAfterDays = claimReminderAfterDays; }
	public Integer getClaimRetentionDays() { return claimRetentionDays; }
	public void setClaimRetentionDays(Integer claimRetentionDays) { this.claimRetentionDays = claimRetentionDays; }
	public boolean isPaymentConfigured() { return paymentConfigured; }
	public void setPaymentConfigured(boolean paymentConfigured) { this.paymentConfigured = paymentConfigured; }
	public boolean isPaymentReceivedSmsEnabled() { return paymentReceivedSmsEnabled; }
	public void setPaymentReceivedSmsEnabled(boolean paymentReceivedSmsEnabled) { this.paymentReceivedSmsEnabled = paymentReceivedSmsEnabled; }
	public Long getCreatedBy() { return createdBy; }
	public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
	public Long getUpdatedBy() { return updatedBy; }
	public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
	public LocalDateTime getCreatedAt() { return createdAt; }
	public LocalDateTime getUpdatedAt() { return updatedAt; }
}
