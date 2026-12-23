package app.g_agent.user_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CelcomSmsClientTest {

	@Test
	void sendsBulkSmsAndMapsTheProviderResponseToTheClientMessage() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo("https://sms.test/api/services/sendbulk"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().json("""
						{
						  "count": 1,
						  "smslist": [{
						    "partnerID": "partner-test",
						    "apikey": "test-key",
						    "pass_type": "plain",
						    "mobile": "254712345678",
						    "message": "Hello",
						    "shortcode": "TEST"
						  }]
						}
						""", false))
				.andRespond(withSuccess("""
						{"responses":[{"respose-code":200,"response-description":"Success",
						"mobile":"254712345678","messageid":321}]}
						""", MediaType.APPLICATION_JSON));

		CelcomSmsClient client = new CelcomSmsClient(builder.build(), "https://sms.test/api/services",
				"test-key", "partner-test", "TEST");
		var results = client.sendBulk(List.of(
				new CelcomSmsClient.SmsProviderMessage("recipient-1", "254712345678", "Hello")));

		assertTrue(results.get("recipient-1").accepted());
		assertEquals("321", results.get("recipient-1").messageId());
		server.verify();
	}

	@Test
	void reportsProviderRejectionWithoutTreatingItAsAccepted() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo("https://sms.test/api/services/sendbulk"))
				.andRespond(withSuccess("""
						{"responses":[{"respose-code":1004,"response-description":"Low bulk credits",
						"mobile":"254712345678"}]}
						""", MediaType.APPLICATION_JSON));

		CelcomSmsClient client = new CelcomSmsClient(builder.build(), "https://sms.test/api/services",
				"test-key", "partner-test", "TEST");
		var result = client.sendBulk(List.of(
				new CelcomSmsClient.SmsProviderMessage("recipient-1", "254712345678", "Hello"))
		).get("recipient-1");

		assertFalse(result.accepted());
		assertTrue(result.rejected());
		assertEquals("Low bulk credits", result.error());
		server.verify();
	}

	@Test
	void treatsUnmatchedProviderResultsAsUncertainWhenMobileIsShared() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo("https://sms.test/api/services/sendbulk"))
				.andRespond(withSuccess("""
						{"responses":[{"respose-code":200,"mobile":"254712345678"}]}
						""", MediaType.APPLICATION_JSON));
		CelcomSmsClient client = new CelcomSmsClient(builder.build(), "https://sms.test/api/services",
				"test-key", "partner-test", "TEST");
		var results = client.sendBulk(List.of(
				new CelcomSmsClient.SmsProviderMessage("a", "254712345678", "One"),
				new CelcomSmsClient.SmsProviderMessage("b", "254712345678", "Two")));
		assertFalse(results.get("a").accepted());
		assertFalse(results.get("a").rejected());
		assertFalse(results.get("b").rejected());
	}

	@Test
	void refusesToSendWhenProviderCredentialsAreNotConfigured() {
		CelcomSmsClient client = new CelcomSmsClient(RestClient.builder().build(),
				"https://sms.test/api/services", "", "", "");

		assertThrows(SmsProviderException.class, () -> client.sendBulk(List.of(
				new CelcomSmsClient.SmsProviderMessage("recipient-1", "254712345678", "Hello"))));
	}
}
