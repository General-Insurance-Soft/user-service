package app.g_agent.user_service.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Index;

@Entity
@Table(name = "sms_campaign_recipient", indexes = {
		@Index(name = "idx_sms_recipient_campaign", columnList = "campaign_id")
})
public class SmsCampaignRecipient {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "campaign_id", nullable = false)
	private SmsCampaign campaign;

	@Column(name = "first_name", length = 100)
	private String firstName;

	@Column(name = "last_name", length = 100)
	private String lastName;

	@Column(name = "middle_name", length = 100)
	private String middleName;

	@Column(name = "policy_number", length = 512)
	private String policyNumber;

	@Column(nullable = false, length = 20)
	private String mobile;

	@Column(nullable = false, length = 16)
	private String status;

	@Column(name = "provider_message_id", length = 80)
	private String providerMessageId;

	@Column(name = "error", length = 255)
	private String error;

	@Column(name = "sent_at")
	private LocalDateTime sentAt;

	@Column(name = "reminder_event_key", length = 100)
	private String reminderEventKey;

	@Column(name = "provider_rejected")
	private Boolean providerRejected;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public SmsCampaign getCampaign() { return campaign; }
	public void setCampaign(SmsCampaign campaign) { this.campaign = campaign; }
	public String getFirstName() { return firstName; }
	public void setFirstName(String firstName) { this.firstName = firstName; }
	public String getLastName() { return lastName; }
	public void setLastName(String lastName) { this.lastName = lastName; }
	public String getMiddleName() { return middleName; }
	public void setMiddleName(String middleName) { this.middleName = middleName; }
	public String getPolicyNumber() { return policyNumber; }
	public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }
	public String getMobile() { return mobile; }
	public void setMobile(String mobile) { this.mobile = mobile; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getProviderMessageId() { return providerMessageId; }
	public void setProviderMessageId(String providerMessageId) { this.providerMessageId = providerMessageId; }
	public String getError() { return error; }
	public void setError(String error) { this.error = error; }
	public LocalDateTime getSentAt() { return sentAt; }
	public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
	public String getReminderEventKey() { return reminderEventKey; }
	public void setReminderEventKey(String reminderEventKey) { this.reminderEventKey = reminderEventKey; }
	public Boolean getProviderRejected() { return providerRejected; }
	public void setProviderRejected(Boolean providerRejected) { this.providerRejected = providerRejected; }
}
