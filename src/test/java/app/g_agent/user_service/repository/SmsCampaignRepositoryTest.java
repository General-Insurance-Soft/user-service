package app.g_agent.user_service.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import app.g_agent.user_service.client.ContactReminderClient;
import app.g_agent.user_service.client.PolicyReminderClient;
import app.g_agent.user_service.model.SmsCampaign;
import app.g_agent.user_service.model.SmsCampaignRecipient;
import app.g_agent.user_service.model.NotificationRead;
import app.g_agent.user_service.service.CelcomSmsClient;
import app.g_agent.user_service.service.ContextService;
import app.g_agent.user_service.service.JwtService;
import app.g_agent.user_service.service.SmsCampaignService;

@DataJpaTest(showSql = false, properties = {
		"spring.datasource.url=jdbc:h2:mem:sms_repository;MODE=MySQL;NON_KEYWORDS=USER;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
		"logging.level.org.hibernate=WARN"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SmsCampaignRepositoryTest {

	@Autowired
	private SmsCampaignRepository repository;
	@Autowired
	private SmsSettingsRepository settingsRepository;
	@Autowired
	private CalendarEventRepository eventRepository;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private NotificationReadRepository notificationReads;

	@Test
	void queriesDueAndRejectedCampaignsAndReminderKeysWithinOrganization() {
		SmsCampaign own = campaign(7L, "SCHEDULED", "SCHEDULED");
		own.setNextRunAt(Instant.now().minusSeconds(1));
		SmsCampaignRecipient rejected = recipient(null, true);
		own.addRecipient(rejected);
		repository.saveAndFlush(own);

		SmsCampaign other = campaign(8L, "SCHEDULED", "SCHEDULED");
		other.setNextRunAt(Instant.now().minusSeconds(1));
		other.addRecipient(recipient(null, true));
		repository.saveAndFlush(other);

		SmsCampaign reminder = campaign(7L, "AUTOMATED", "COMPLETED");
		SmsCampaignRecipient sent = recipient("policy:15:2026-12-19", false);
		sent.setStatus("SENT");
		reminder.addRecipient(sent);
		repository.saveAndFlush(reminder);

		assertEquals(List.of(own.getId()), repository.findDueCampaignIdsForOrganization(7L, Instant.now()));
		assertEquals(List.of(own.getId()), repository.findScheduledWithRejectedRecipientsForUpdate(7L)
				.stream().map(SmsCampaign::getId).toList());
		assertEquals(1, repository.findReminderRecipientsByEventKeys(7L, List.of("policy:15:2026-12-19")).size());
		assertEquals(0, repository.findReminderRecipientsByEventKeys(8L, List.of("policy:15:2026-12-19")).size());
		assertEquals(List.of(own.getId()), repository.findNotificationCampaigns(7L, Instant.now().plusSeconds(60),
				LocalDateTime.now().minusDays(7)).stream().map(SmsCampaign::getId).toList());
	}

	@Test
	void notificationReadsAreIsolatedByUserAndOrganization() {
		notificationReads.saveAll(List.of(new NotificationRead(7L, 5L, "event"),
				new NotificationRead(7L, 6L, "event"), new NotificationRead(8L, 5L, "other")));
		assertEquals(1, notificationReads.findByOrganizationIdAndUserIdAndNotificationKeyIn(
				7L, 5L, List.of("event", "other")).size());
		assertEquals(0, notificationReads.findByOrganizationIdAndUserIdAndNotificationKeyIn(
				8L, 5L, List.of("event")).size());
	}

	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void concurrentSchedulersClaimAnOccurrenceOnlyOnce() throws Exception {
		TransactionTemplate transactions = new TransactionTemplate(transactionManager);
		Long id = transactions.execute(status -> {
			SmsCampaign campaign = campaign(77L, "SCHEDULED", "SCHEDULED");
			campaign.setNextRunAt(Instant.now().minusSeconds(1));
			campaign.addRecipient(recipient(null, false));
			return repository.saveAndFlush(campaign).getId();
		});
		CelcomSmsClient client = mock(CelcomSmsClient.class);
		CountDownLatch sending = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		when(client.sendBulk(any())).thenAnswer(invocation -> {
			sending.countDown();
			if (!release.await(10, TimeUnit.SECONDS)) {
				throw new IllegalStateException("Timed out waiting for the concurrent scheduler.");
			}
			@SuppressWarnings("unchecked")
			List<CelcomSmsClient.SmsProviderMessage> messages = invocation.getArgument(0);
			return Map.of(messages.get(0).clientId(), new CelcomSmsClient.SmsProviderResult(true, "id", null));
		});
		SmsCampaignService service = new SmsCampaignService(repository, settingsRepository, eventRepository,
				client, mock(ContextService.class), mock(UserRepository.class), mock(JwtService.class),
				mock(ContactReminderClient.class), mock(PolicyReminderClient.class),
				mock(SmsTemplateRepository.class), transactionManager);
		var executor = Executors.newFixedThreadPool(2);
		try {
			var first = executor.submit(service::dispatchDueCampaigns);
			assertTrue(sending.await(10, TimeUnit.SECONDS));
			var second = executor.submit(service::dispatchDueCampaigns);
			second.get(10, TimeUnit.SECONDS);
			release.countDown();
			first.get(10, TimeUnit.SECONDS);
			verify(client).sendBulk(any());
			assertEquals("COMPLETED", transactions.execute(status -> repository.findById(id).orElseThrow().getStatus()));
		} finally {
			release.countDown();
			executor.shutdownNow();
		}
	}

	private SmsCampaign campaign(Long organizationId, String type, String status) {
		SmsCampaign campaign = new SmsCampaign();
		campaign.setOrganizationId(organizationId);
		campaign.setName("Test");
		campaign.setMessage("Hello");
		campaign.setType(type);
		campaign.setStatus(status);
		campaign.setTimeZone("UTC");
		campaign.setScheduledAt(LocalDateTime.now().minusDays(1));
		campaign.setCreatedBy(1L);
		campaign.setUpdatedBy(1L);
		return campaign;
	}

	private SmsCampaignRecipient recipient(String eventKey, boolean rejected) {
		SmsCampaignRecipient recipient = new SmsCampaignRecipient();
		recipient.setMobile("254799000111");
		recipient.setFirstName("");
		recipient.setMiddleName("");
		recipient.setLastName("");
		recipient.setStatus("FAILED");
		recipient.setReminderEventKey(eventKey);
		recipient.setProviderRejected(rejected);
		return recipient;
	}
}
