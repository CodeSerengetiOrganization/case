package com.case_api.rank;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.case_api.llm.GeminiApiKeyMissingException;
import com.case_api.llm.LlmClientException;
import com.case_api.llm.ModelMaxTokensException;
import com.case_api.llm.ModelTimeoutException;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.HumidityWorkCenterMissingException;
import com.case_api.packet.SpikeNotFoundException;
import com.case_api.packet.SpikeNotOpenException;
import com.case_api.packet.SpikeProductCodeBlankException;
import com.case_api.packet.SpikeWorkingOrdersEmptyException;
import com.case_api.web.RankExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class RankExceptionAdviceTest {

	@Mock
	private RankService rankService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new RankController(rankService))
				.setControllerAdvice(new RankExceptionAdvice())
				.build();
	}

	@Test
	void badSpikeId_returns400() throws Exception {
		mockMvc.perform(post("/apis/spikes/abc/rankings"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("The spike id is not valid."));
	}

	@Test
	void mapsSpikeNotFound() throws Exception {
		when(rankService.rank(any())).thenThrow(new SpikeNotFoundException(99L));

		mockMvc.perform(post("/apis/spikes/99/rankings"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("The spike does not exist."));
	}

	@Test
	void mapsSpikeNotOpen() throws Exception {
		when(rankService.rank(any())).thenThrow(new SpikeNotOpenException(28L));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("The spike is not open."));
	}

	@Test
	void mapsSpikeProductCodeBlank() throws Exception {
		when(rankService.rank(any())).thenThrow(new SpikeProductCodeBlankException());

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.message").value("The spike product code is blank."));
	}

	@Test
	void mapsSpikeWorkingOrdersEmpty() throws Exception {
		when(rankService.rank(any())).thenThrow(new SpikeWorkingOrdersEmptyException());

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.message").value("The spike working orders are empty."));
	}

	@Test
	void mapsHumidityWorkCenterMissing() throws Exception {
		when(rankService.rank(any())).thenThrow(new HumidityWorkCenterMissingException(1));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.message").value("The humidity sensor has no work center id."));
	}

	@Test
	void mapsGeminiApiKeyMissing() throws Exception {
		when(rankService.rank(any())).thenThrow(new GeminiApiKeyMissingException());

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.message").value("The model API key is not configured."));
	}

	@Test
	void mapsModelTimeout() throws Exception {
		when(rankService.rank(any())).thenThrow(new ModelTimeoutException("timed out", new RuntimeException()));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isGatewayTimeout())
				.andExpect(jsonPath("$.message").value("The model did not reply in time."));
	}

	@Test
	void mapsModelMaxTokens() throws Exception {
		when(rankService.rank(any())).thenThrow(new ModelMaxTokensException("MAX_TOKENS partial"));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value("The model reply stopped at the output token limit."));
	}

	@Test
	void mapsLlmClientException_hidesRawReply() throws Exception {
		when(rankService.rank(any())).thenThrow(new LlmClientException("raw model reply SECRET"));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value("CASE could not get a model reply."))
				.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("SECRET"))));
	}

	@Test
	void mapsBlankPacket() throws Exception {
		when(rankService.rank(any())).thenThrow(new BlankPacketException("The packet builder returned a blank packet."));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value("The packet is blank."));
	}

	@Test
	void mapsUnexpected_hidesSecret() throws Exception {
		when(rankService.rank(any())).thenThrow(new RuntimeException("secret-token-xyz"));

		mockMvc.perform(post("/apis/spikes/28/rankings"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value("CASE could not complete the request."))
				.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret-token"))));
	}
}
