package app.g_agent.user_service.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsCampaignRecipient;

public interface SmsCampaignRepository extends JpaRepository<SmsCampaign, Long> {
	List<SmsCampaign> findTop100ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
	@Query("""
			SELECT DISTINCT c FROM SmsCampaign c WHERE c.organizationId = :organizationId AND (
				(c.status = 'SCHEDULED' AND c.nextRunAt <= :until)
				OR c.status = 'SENDING'
				OR (c.updatedAt >= :failureCutoff AND (
					c.status IN ('FAILED', 'PARTIAL')
					OR EXISTS (SELECT r.id FROM SmsCampaignRecipient r
						WHERE r.campaign = c AND r.status = 'FAILED'))))
			ORDER BY c.createdAt DESC
			""")
	List<SmsCampaign> findNotificationCampaigns(@Param("organizationId") Long organizationId,
			@Param("until") Instant until, @Param("failureCutoff") LocalDateTime failureCutoff);
	Optional<SmsCampaign> findByIdAndOrganizationId(Long id, Long organizationId);
	List<SmsCampaign> findByOrganizationIdAndNameAndType(Long organizationId, String name, String type);
	@Query("""
			SELECT recipient FROM SmsCampaignRecipient recipient JOIN recipient.campaign campaign
			WHERE campaign.organizationId = :organizationId AND campaign.type = 'AUTOMATED'
				AND recipient.reminderEventKey IN :eventKeys
			""")
	List<SmsCampaignRecipient> findReminderRecipientsByEventKeys(@Param("organizationId") Long organizationId,
			@Param("eventKeys") List<String> eventKeys);
	void deleteByOrganizationIdAndCreatedAtBeforeAndStatusNotIn(
			Long organizationId, LocalDateTime createdAt, List<String> statuses);

	@Query("""
			SELECT COUNT(recipient) FROM SmsCampaignRecipient recipient
			JOIN recipient.campaign campaign
			WHERE campaign.organizationId = :organizationId
				AND recipient.status = 'SENT'
				AND (
					(recipient.sentAt >= :from AND recipient.sentAt < :to)
					OR (recipient.sentAt IS NULL AND campaign.updatedAt >= :from AND campaign.updatedAt < :to)
				)
			""")
	long countSentRecipientsByOrganizationAndSentAt(
			@Param("organizationId") Long organizationId,
			@Param("from") LocalDateTime from,
			@Param("to") LocalDateTime to);

	@Query("""
			SELECT COUNT(recipient) FROM SmsCampaignRecipient recipient
			JOIN recipient.campaign campaign
			WHERE campaign.organizationId = :organizationId
				AND recipient.status = 'SENT'
			""")
	long countSentRecipientsByOrganization(@Param("organizationId") Long organizationId);

	@Query("""
			SELECT campaign.id FROM SmsCampaign campaign
			WHERE campaign.status = 'SCHEDULED'
				AND campaign.nextRunAt <= :now
			ORDER BY campaign.nextRunAt
			""")
	List<Long> findDueCampaignIds(@Param("now") Instant now);

	@Query("""
			SELECT campaign.id FROM SmsCampaign campaign
			WHERE campaign.organizationId = :organizationId
				AND campaign.status = 'SCHEDULED'
				AND campaign.nextRunAt <= :now
			ORDER BY campaign.nextRunAt
			""")
	List<Long> findDueCampaignIdsForOrganization(@Param("organizationId") Long organizationId,
			@Param("now") Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT campaign FROM SmsCampaign campaign WHERE campaign.id = :id")
	Optional<SmsCampaign> findByIdForUpdate(@Param("id") Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			SELECT campaign FROM SmsCampaign campaign
			WHERE campaign.organizationId = :organizationId
				AND campaign.type = 'SCHEDULED'
				AND campaign.status IN ('FAILED', 'PARTIAL', 'SCHEDULED')
				AND EXISTS (SELECT recipient.id FROM SmsCampaignRecipient recipient
					WHERE recipient.campaign = campaign AND recipient.providerRejected = true)
			""")
	List<SmsCampaign> findScheduledWithRejectedRecipientsForUpdate(@Param("organizationId") Long organizationId);
}
