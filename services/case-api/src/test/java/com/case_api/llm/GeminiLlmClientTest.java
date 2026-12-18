package com.case_api.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.case_api.packet.BlankPacketException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

class GeminiLlmClientTest {

	private HttpServer server;
	private String baseUrl;
	private final AtomicReference<String> lastMethod = new AtomicReference<>();
	private final AtomicReference<String> lastPath = new AtomicReference<>();
	private final AtomicReference<String> lastApiKey = new AtomicReference<>();
	private final AtomicReference<String> lastBody = new AtomicReference<>();
	private String stubResponse =
			"""
			{
			  "candidates": [
			    {
			      "content": {
			        "parts": [ { "text": "1) probe / pin icing\\nMatching Docs: SC-0601-1\\nReason: High RH with icing cites." } ]
			      }
			    }
			  ]
			}
			""";

	@BeforeEach
	void startStub() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			lastMethod.set(exchange.getRequestMethod());
			lastPath.set(exchange.getRequestURI().getPath());
			lastApiKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
			lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] bytes = stubResponse.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, bytes.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(bytes);
			}
		});
		server.start();
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void stopStub() {
		if (server != null) {
			server.stop(0);
		}
	}

	private LlmClient client(String key) {
		GeminiLlmProperties properties = new GeminiLlmProperties();
		properties.setBaseUrl(baseUrl);
		properties.setModel("gemini-3.5-flash-lite");
		properties.setMaxOutputTokens(2048);
		return new GeminiLlmClient(properties, JsonMapper.shared(), new GeminiApiKey(key));
	}

	private GeminiLlmClient clientWithTimeouts(String key, Duration connect, Duration read) {
		GeminiLlmProperties properties = new GeminiLlmProperties();
		properties.setBaseUrl(baseUrl);
		properties.setModel("gemini-3.5-flash-lite");
		properties.setMaxOutputTokens(2048);
		return new GeminiLlmClient(properties, JsonMapper.shared(), new GeminiApiKey(key), connect, read);
	}

	@Test
	void generate_sendsGoldenPacketAndReturnsReason() throws IOException {
		String packet = Files.readString(
				Path.of(new ClassPathResource("lab/4a-icing-20261124-packet.txt").getURI()),
				StandardCharsets.UTF_8);
		LlmClient llm = client("test-key");

		String text = llm.generate(packet);

		assertTrue(text.contains("Reason"));
		assertEquals("POST", lastMethod.get());
		assertTrue(lastPath.get().contains("gemini-3.5-flash-lite"));
		assertTrue(lastPath.get().contains("generateContent"));
		assertEquals("test-key", lastApiKey.get());
		var requestJson = JsonMapper.shared().readTree(lastBody.get());
		assertEquals(packet, requestJson.path("contents").path(0).path("parts").path(0).path("text").asString());
		assertEquals(2048, requestJson.path("generationConfig").path("maxOutputTokens").asInt());
	}

	@Test
	void generate_missingKey_refusesWithoutHttp() {
		LlmClient llm = client("  ");
		GeminiApiKeyMissingException ex =
				assertThrows(GeminiApiKeyMissingException.class, () -> llm.generate("packet"));
		assertTrue(ex.getMessage().contains("GEMINI_API_KEY"));
		assertEquals(null, lastMethod.get());
	}

	@Test
	void generate_blankPacket_throwsBlankPacketException() {
		LlmClient llm = client("test-key");
		assertThrows(BlankPacketException.class, () -> llm.generate("  "));
		assertEquals(null, lastMethod.get());
	}

	@Test
	void extractText_errorObject_fails() {
		GeminiLlmClient llm = (GeminiLlmClient) client("k");
		LlmClientException ex = assertThrows(LlmClientException.class,
				() -> llm.extractText("{ \"error\": { \"code\": 503, \"message\": \"high demand\" } }"));
		assertTrue(ex.getMessage().contains("Gemini error"));
	}

	@Test
	void extractText_maxTokens_fails() {
		GeminiLlmClient llm = (GeminiLlmClient) client("k");
		String raw = """
				{
				  "candidates": [
				    {
				      "finishReason": "MAX_TOKENS",
				      "content": { "parts": [ { "text": "Based on the provided packet," } ] }
				    }
				  ]
				}
				""";
		ModelMaxTokensException ex = assertThrows(ModelMaxTokensException.class, () -> llm.extractText(raw));
		assertTrue(ex.getMessage().contains("MAX_TOKENS"));
	}

	@Test
	void extractText_noCandidate_fails() {
		GeminiLlmClient llm = (GeminiLlmClient) client("k");
		LlmClientException ex = assertThrows(LlmClientException.class,
				() -> llm.extractText("{ \"candidates\": [] }"));
		assertTrue(ex.getMessage().contains("no candidates"));
	}

	@Test
	void extractText_noText_fails() {
		GeminiLlmClient llm = (GeminiLlmClient) client("k");
		String raw = """
				{
				  "candidates": [
				    { "content": { "parts": [ { "text": "" } ] } }
				  ]
				}
				""";
		LlmClientException ex = assertThrows(LlmClientException.class, () -> llm.extractText(raw));
		assertTrue(ex.getMessage().contains("no text"));
	}

	@Test
	void generate_httpError_wrapsAsLlmClientException() {
		stubResponse = "upstream failed";
		server.stop(0);
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			server.createContext("/", exchange -> {
				byte[] bytes = "nope".getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(503, bytes.length);
				try (OutputStream os = exchange.getResponseBody()) {
					os.write(bytes);
				}
			});
			server.start();
			baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
			LlmClient llm = client("k");
			LlmClientException ex = assertThrows(LlmClientException.class, () -> llm.generate("packet"));
			assertTrue(ex.getCause() != null);
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

	@Test
	void generate_readTimeout_throwsModelTimeoutException() throws IOException {
		server.stop(0);
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			try {
				Thread.sleep(3_000);
			}
			catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			}
			byte[] bytes = stubResponse.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(200, bytes.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(bytes);
			}
		});
		server.start();
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

		GeminiLlmClient llm = clientWithTimeouts("k", Duration.ofSeconds(2), Duration.ofMillis(200));
		ModelTimeoutException ex = assertThrows(ModelTimeoutException.class, () -> llm.generate("packet"));
		assertTrue(ex.getCause() != null);
	}

	@Test
	void gitTrackedConfig_hasNoApiKeyProperty() throws IOException {
		String props = Files.readString(
				Path.of(new ClassPathResource("application.properties").getURI()),
				StandardCharsets.UTF_8);
		assertFalse(props.contains("case.gemini.api-key"));
		assertFalse(props.matches("(?s).*GEMINI_API_KEY\\s*=.*"));
	}

	@Test
	void goldenPacket_followsNameScrub() throws IOException {
		String packet = Files.readString(
				Path.of(new ClassPathResource("lab/4a-icing-20261124-packet.txt").getURI()),
				StandardCharsets.UTF_8);
		assertFalse(packet.contains("WO-ICING"));
		assertFalse(packet.contains("SC-ICE-"));
		assertFalse(packet.contains("SC-RUST-"));
		assertFalse(packet.contains("EOL-COLD-"));
		assertFalse(packet.contains("EOL-HOT-"));
		assertFalse(packet.contains("FIXTURE-HOT-RUST"));
		assertFalse(packet.contains("(heavy)"));
		assertTrue(packet.contains("WO-BCM-20261124"));
		assertTrue(packet.contains("Reason"));
		String task = Files.readString(Path.of(new ClassPathResource("packet/task.txt").getURI()));
		assertTrue(task.contains("{wo}"));
		assertTrue(task.contains("Reason"));
		assertTrue(Files.readString(Path.of(new ClassPathResource("packet/preamble.txt").getURI()))
				.length() > 0);
		assertTrue(Files.readString(Path.of(new ClassPathResource("packet/candidates.txt").getURI()))
				.contains("probe / pin icing"));
	}
}
