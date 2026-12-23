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

public interface SmsCampaignRepository extends JpaRepository<SmsCampaign, Long> {
	List<SmsCampaign> findTop100ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
	Optional<SmsCampaign> findByIdAndOrganizationId(Long id, Long organizationId);
	boolean existsByOrganizationIdAndNameAndType(Long organizationId, String name, String type);
	void deleteByOrganizationIdAndCreatedAtBeforeAndStatusNot(
			Long organizationId, LocalDateTime createdAt, String status);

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

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			SELECT campaign FROM SmsCampaign campaign
			WHERE campaign.status = 'SCHEDULED'
				AND campaign.nextRunAt <= :now
			ORDER BY campaign.nextRunAt
			""")
	List<SmsCampaign> findDueCampaigns(@Param("now") Instant now,
			org.springframework.data.domain.Pageable pageable);
}
