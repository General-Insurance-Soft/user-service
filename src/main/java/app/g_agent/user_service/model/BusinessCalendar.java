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
@Table(name = "business_calendar", uniqueConstraints = {
		@UniqueConstraint(name = "uk_calendar_org_country", columnNames = { "organization_id", "country_code" })
})
@EntityListeners(AuditingEntityListener.class)
public class BusinessCalendar {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "organization_id", nullable = false)
	private Long organizationId;

	@Column(name = "country_code", nullable = false, length = 2)
	private String countryCode;

	@Column(name = "time_zone", nullable = false, length = 64)
	private String timeZone;

	@Column(name = "is_default", nullable = false)
	private boolean defaultCalendar;

	@Column(name = "public_holidays_enabled", nullable = false)
	private boolean publicHolidaysEnabled;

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

	public String getCountryCode() {
		return countryCode;
	}

	public void setCountryCode(String countryCode) {
		this.countryCode = countryCode;
	}

	public String getTimeZone() {
		return timeZone;
	}

	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}

	public boolean isDefaultCalendar() {
		return defaultCalendar;
	}

	public void setDefaultCalendar(boolean defaultCalendar) {
		this.defaultCalendar = defaultCalendar;
	}

	public boolean isPublicHolidaysEnabled() {
		return publicHolidaysEnabled;
	}

	public void setPublicHolidaysEnabled(boolean publicHolidaysEnabled) {
		this.publicHolidaysEnabled = publicHolidaysEnabled;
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
