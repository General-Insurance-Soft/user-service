package app.g_agent.user_service.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.databind.JsonNode;

@Component
public class CelcomSmsClient {

	private final RestClient restClient;
	private final String baseUrl;
	private final String apiKey;
	private final String partnerId;
	private final String shortcode;

	public CelcomSmsClient(@Qualifier("celcomSmsRestClient") RestClient restClient,
			@Value("${celcom.api-base-url:https://isms.celcomafrica.com/api/services}") String baseUrl,
			@Value("${celcom.api-key:}") String apiKey,
			@Value("${celcom.partner-id:}") String partnerId,
			@Value("${celcom.shortcode:}") String shortcode) {
		this.restClient = restClient;
		this.baseUrl = baseUrl.replaceAll("/+$", "");
		this.apiKey = apiKey;
		this.partnerId = partnerId;
		this.shortcode = shortcode;
	}

	public Map<String, SmsProviderResult> sendBulk(List<SmsProviderMessage> messages) {
		requireConfiguration();
		if (messages.isEmpty()) {
			return Map.of();
		}

		List<Map<String, String>> smsList = new ArrayList<>();
		Map<String, String> correlationIds = new HashMap<>();
		for (SmsProviderMessage message : messages) {
			String clientSmsId = UUID.randomUUID().toString();
			correlationIds.put(clientSmsId, message.clientId());
			smsList.add(Map.of(
					"partnerID", partnerId,
					"apikey", apiKey,
					"pass_type", "plain",
					"clientsmsid", clientSmsId,
					"mobile", message.mobile(),
					"message", message.message(),
					"shortcode", shortcode));
		}

		JsonNode response;
		try {
			response = restClient.post()
					.uri(baseUrl + "/sendbulk")
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("count", smsList.size(), "smslist", smsList))
					.retrieve()
					.body(JsonNode.class);
		} catch (RestClientException exception) {
			throw new SmsProviderException("Celcom Africa could not process the SMS request.", exception);
		}

		Map<String, SmsProviderResult> results = new HashMap<>();
		JsonNode responses = response == null ? null : response.path("responses");
		if (responses != null && responses.isArray()) {
			for (JsonNode item : responses) {
				String providerCorrelationId = text(item, "clientsmsid");
				String clientId = correlationIds.get(providerCorrelationId);
				if (clientId == null) {
					String mobile = text(item, "mobile");
					List<SmsProviderMessage> matching = messages.stream()
							.filter(message -> message.mobile().equals(mobile))
							.toList();
					clientId = matching.size() == 1 ? matching.get(0).clientId() : null;
				}
				if (clientId != null) {
					int responseCode = numeric(item, "respose-code", numeric(item, "response-code", -1));
					results.put(clientId, new SmsProviderResult(responseCode == 200,
							text(item, "messageid"), responseCode == 200
									? null
									: responseCode > 0
											? text(item, "response-description", "Provider rejected this recipient.")
											: "The SMS provider returned an uncertain recipient result.",
							responseCode > 0 && responseCode != 200));
				}
			}
		}

		for (SmsProviderMessage message : messages) {
			results.putIfAbsent(message.clientId(),
					new SmsProviderResult(false, null, "Celcom Africa returned no result for this recipient."));
		}
		return results;
	}

	public JsonNode getBalance() {
		requireConfiguration();
		try {
			JsonNode response = restClient.post()
					.uri(baseUrl + "/getbalance/")
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("partnerID", partnerId, "apikey", apiKey))
					.retrieve()
					.body(JsonNode.class);
			if (response == null) {
				throw new SmsProviderException("Celcom Africa returned an empty balance response.");
			}
			return response;
		} catch (RestClientException exception) {
			throw new SmsProviderException("Celcom Africa balance lookup failed.", exception);
		}
	}

	private void requireConfiguration() {
		if (apiKey.isBlank() || partnerId.isBlank() || shortcode.isBlank()) {
			throw new SmsProviderException("SMS provider credentials are not configured.", true);
		}
	}

	private String text(JsonNode node, String key) {
		return text(node, key, null);
	}

	private String text(JsonNode node, String key, String fallback) {
		JsonNode value = node.get(key);
		return value == null || value.isNull() ? fallback : value.asText();
	}

	private int numeric(JsonNode node, String key, int fallback) {
		JsonNode value = node.get(key);
		if (value == null || value.isNull()) {
			return fallback;
		}
		return value.asInt(fallback);
	}

	public record SmsProviderMessage(String clientId, String mobile, String message) {
	}

	public record SmsProviderResult(boolean accepted, String messageId, String error, boolean rejected) {
		public SmsProviderResult(boolean accepted, String messageId, String error) {
			this(accepted, messageId, error, false);
		}
	}
}
