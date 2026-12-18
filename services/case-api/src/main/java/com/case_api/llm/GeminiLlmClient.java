package com.case_api.llm;

import com.case_api.packet.BlankPacketException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Gemini adapter for {@link LlmClient}.
 */
@Component
public class GeminiLlmClient implements LlmClient {

	private final GeminiLlmProperties properties;
	private final ObjectMapper objectMapper;
	private final GeminiApiKey apiKey;
	private final RestClient restClient;

	@Autowired
	public GeminiLlmClient(GeminiLlmProperties properties, ObjectMapper objectMapper, GeminiApiKey apiKey) {
		this(properties, objectMapper, apiKey, Duration.ofSeconds(10), Duration.ofSeconds(60));
	}

	/** Visible for tests that need a short timeout. */
	GeminiLlmClient(
			GeminiLlmProperties properties,
			ObjectMapper objectMapper,
			GeminiApiKey apiKey,
			Duration connectTimeout,
			Duration readTimeout) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.apiKey = apiKey;
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(connectTimeout)
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(readTimeout);
		this.restClient = RestClient.builder()
				.baseUrl(trimTrailingSlash(properties.getBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public String generate(String packet) {
		if (packet == null || packet.isBlank()) {
			throw new BlankPacketException("packet must not be blank");
		}
		String key = apiKey.value();
		if (key == null || key.isBlank()) {
			throw new GeminiApiKeyMissingException();
		}

		Map<String, Object> body = Map.of(
				"contents",
				List.of(Map.of("parts", List.of(Map.of("text", packet)))),
				"generationConfig",
				Map.of("maxOutputTokens", properties.getMaxOutputTokens()));
		String raw;
		try {
			raw = restClient
					.post()
					.uri("/models/{model}:generateContent", properties.getModel())
					.header("x-goog-api-key", key)
					.contentType(MediaType.APPLICATION_JSON)
					.body(body)
					.retrieve()
					.body(String.class);

		}catch (RestClientException ex) {
			if (isTimeout(ex)) {
				throw new ModelTimeoutException("Gemini call timed out", ex);
			}
			throw new LlmClientException("Gemini call failed", ex);
		}
		return extractText(raw);
	}

	String extractText(String rawJson) {
		if (rawJson == null || rawJson.isBlank()) {
			throw new LlmClientException("Gemini returned an empty body");
		}
		JsonNode root;
		try {
			root = objectMapper.readTree(rawJson);
		} catch (Exception ex) {
			throw new LlmClientException("Failed to parse Gemini reply", ex);
		}
		if (root.has("error")) {
			throw new LlmClientException("Gemini error: " + root.get("error").toString());
		}
		JsonNode candidate = root.path("candidates").path(0);
		if (candidate.isMissingNode()) {
			throw new LlmClientException("Gemini reply had no candidates[0]: " + rawJson);
		}
		String finishReason = candidate.path("finishReason").asString("");
		StringBuilder text = new StringBuilder();
		for (JsonNode part : candidate.path("content").path("parts")) {
			JsonNode partText = part.get("text");
			if (partText != null && !partText.isMissingNode() && !partText.asString().isBlank()) {
				text.append(partText.asString());
			}
		}
		if (text.isEmpty()) {
			throw new LlmClientException("Gemini reply had no text parts: " + rawJson);
		}
		if ("MAX_TOKENS".equals(finishReason)) {
			throw new ModelMaxTokensException(
					"Gemini stopped at MAX_TOKENS (raise case.gemini.max-output-tokens). Partial text: "
							+ text);
		}
		return text.toString();
	}

	private static boolean isTimeout(Throwable ex) {
		Throwable current = ex;
		while (current != null) {
			if (current instanceof TimeoutException) {
				return true;
			}
			String name = current.getClass().getName();
			if (name.contains("Timeout") || name.contains("SocketTimeout")) {
				return true;
			}
			String message = current.getMessage();
			if (message != null && message.toLowerCase().contains("timed out")) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}

	private static String trimTrailingSlash(String baseUrl) {
		if (baseUrl == null || baseUrl.isBlank()) {
			return "https://generativelanguage.googleapis.com/v1beta";
		}
		return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
	}
}
