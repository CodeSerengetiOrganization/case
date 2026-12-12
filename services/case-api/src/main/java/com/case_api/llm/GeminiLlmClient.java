package com.case_api.llm;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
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

	public GeminiLlmClient(GeminiLlmProperties properties, ObjectMapper objectMapper, GeminiApiKey apiKey) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.apiKey = apiKey;
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(10))
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(Duration.ofSeconds(60));
		this.restClient = RestClient.builder()
				.baseUrl(trimTrailingSlash(properties.getBaseUrl()))
				.requestFactory(requestFactory)
				.build();
	}

	@Override
	public String generate(String packet) {
		if (packet == null || packet.isBlank()) {
			throw new IllegalArgumentException("packet must not be blank");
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

		String raw = restClient
				.post()
				.uri("/models/{model}:generateContent", properties.getModel())
				.header("x-goog-api-key", key)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.body(String.class);

		return extractText(raw);
	}

	String extractText(String rawJson) {
		if (rawJson == null || rawJson.isBlank()) {
			throw new IllegalStateException("Gemini returned an empty body");
		}
		try {
			JsonNode root = objectMapper.readTree(rawJson);
			if (root.has("error")) {
				throw new IllegalStateException("Gemini error: " + root.get("error").toString());
			}
			JsonNode candidate = root.path("candidates").path(0);
			if (candidate.isMissingNode()) {
				throw new IllegalStateException("Gemini reply had no candidates[0]: " + rawJson);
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
				throw new IllegalStateException("Gemini reply had no text parts: " + rawJson);
			}
			if ("MAX_TOKENS".equals(finishReason)) {
				throw new IllegalStateException(
						"Gemini stopped at MAX_TOKENS (raise case.gemini.max-output-tokens). Partial text: "
								+ text);
			}
			return text.toString();
		}
		catch (IllegalStateException ex) {
			throw ex;
		}
		catch (Exception ex) {
			throw new IllegalStateException("Failed to parse Gemini reply", ex);
		}
	}

	private static String trimTrailingSlash(String baseUrl) {
		if (baseUrl == null || baseUrl.isBlank()) {
			return "https://generativelanguage.googleapis.com/v1beta";
		}
		return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
	}
}
