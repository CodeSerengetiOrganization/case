package com.case_api.lab.llm;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.case_api.llm.GeminiApiKeyMissingException;
import com.case_api.llm.LlmClient;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class LabLlmControllerTest {

	private MockMvc mockMvc;
	private final AtomicReference<String> capturedPacket = new AtomicReference<>();

	@BeforeEach
	void setUp() {
		LabPacketClasspathReader reader = new LabPacketClasspathReader();
		LlmClient llmClient = packet -> {
			capturedPacket.set(packet);
			return "1) probe / pin icing\nMatching Docs: SC-0601-1\nReason: Wet day with icing cites.";
		};
		mockMvc = MockMvcBuilders.standaloneSetup(new LabLlmController(reader, llmClient)).build();
	}

	@Test
	void rankFromFile_passesGoldenPacketAndReturnsReason() throws Exception {
		mockMvc.perform(post("/lab/llm/rank-from-file"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.packet").value(LabPacketClasspathReader.DEFAULT_PACKET))
				.andExpect(jsonPath("$.modelText").value(org.hamcrest.Matchers.containsString("Reason")));

		assertTrue(capturedPacket.get().contains("WO-BCM-20261124"));
		assertTrue(capturedPacket.get().contains("Reason"));
	}

	@Test
	void rankFromFile_missingKey_returns503() throws Exception {
		LabPacketClasspathReader reader = new LabPacketClasspathReader();
		LlmClient llmClient = packet -> {
			throw new GeminiApiKeyMissingException();
		};
		MockMvc missingKeyMvc =
				MockMvcBuilders.standaloneSetup(new LabLlmController(reader, llmClient)).build();

		missingKeyMvc.perform(post("/lab/llm/rank-from-file"))
				.andExpect(status().isServiceUnavailable());
	}
}
