package com.case_api.rank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.case_api.llm.LlmClient;
import com.case_api.repository.SpikeEntity;
import com.case_api.repository.SpikeFailedResultEntity;
import com.case_api.repository.SpikeFailedResultRepository;
import com.case_api.repository.SpikeRepository;
import com.case_api.repository.SpikeStatus;
import com.case_api.solvedcase.SolvedCaseEntity;
import com.case_api.solvedcase.SolvedCaseRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Product rank HTTP IT — seed MySQL + stubbed {@link LlmClient}. No Spring profile {@code lab}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class RankControllerIT {

	private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

	@Container
	@SuppressWarnings("resource")
	static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0.21");

	@DynamicPropertySource
	static void datasourceProps(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
		registry.add("spring.datasource.username", MYSQL::getUsername);
		registry.add("spring.datasource.password", MYSQL::getPassword);
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private SpikeRepository spikeRepository;

	@Autowired
	private SpikeFailedResultRepository spikeFailedResultRepository;

	@Autowired
	private SolvedCaseRepository solvedCaseRepository;

	@MockitoBean
	private LlmClient llmClient;

	// Ranks an open spike that has usable solved_case cites and returns 200 with checked model_text.
	@Test
	void ranksOpenSpike_withUsableSolvedCaseCites() throws Exception {
		SpikeEntity open = seededOpenSpike();
		Long packetDocId = solvedCaseRepository.findByFilters(
						null, null, null, "GM-BCM-01", null, null, null, null)
				.stream()
				.map(SolvedCaseEntity::getId)
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("seed solved_case cite missing"));
		String modelReply = "1. **probe / pin icing**\n"
				+ "   - **Matching Docs:** Doc " + packetDocId + "\n"
				+ "   - **Reason:** Packet cites support icing.";
		when(llmClient.generate(anyString())).thenReturn(modelReply);

		mockMvc.perform(post("/apis/spikes/{id}/rankings", open.getId())
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ranked"))
				.andExpect(jsonPath("$.model_text").value(modelReply));

		verify(llmClient, times(1)).generate(anyString());
	}

	// Returns 200 with the unknown reply when every ranked cause has Matching Docs none.
	@Test
	@Tag("TC-06")
	@Tag("AC-03")
	void returnsUnknown_whenEveryCauseHasMatchingDocsNone() throws Exception {
		SpikeEntity open = seededOpenSpike();
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** (None)
				   - **Reason:** Wet day humidity.

				2. **pin head rusting**
				   - **Matching Docs:** (None)
				   - **Reason:** No matching docs.""";
		when(llmClient.generate(anyString())).thenReturn(modelReply);

		mockMvc.perform(post("/apis/spikes/{id}/rankings", open.getId())
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ranked"))
				.andExpect(jsonPath("$.model_text")
						.value("unknown. Ask a senior field engineer to take the case."));

		verify(llmClient, times(1)).generate(anyString());
	}

	// Skips an open spike with no usable solved_case cites, returns 200 skipped, and does not call the LLM.
	@Test
	void skipsSpike_withNoUsableSolvedCaseCites() throws Exception {
		SpikeEntity spike = new SpikeEntity();
		spike.setProductName("NO-CITE");
		spike.setProductCode("NO-CITE-PRODUCT");
		spike.setWorkingOrders(List.of("WO-NO-CITE-1"));
		spike.setDescription("open spike with no solved_case cites");
		spike.setFailedTestItemsAbnormal(false);
		spike.setStatus(SpikeStatus.OPEN);
		Instant failAt = LocalDateTime.of(2026, 11, 24, 12, 0, 0).atZone(TORONTO).toInstant();
		spike.setCreatedAt(failAt.plusSeconds(3600));
		spike = spikeRepository.save(spike);

		SpikeFailedResultEntity fail = new SpikeFailedResultEntity();
		fail.setSpikeId(spike.getId());
		fail.setId(1L);
		fail.setStationId("BCM-EOL-1");
		fail.setRackId("BCM-EOL-RACK-1");
		fail.setFixtureId("BCM-EOL-FIX-1");
		fail.setFailedTestItems(Map.of("switch-open", "fail"));
		fail.setCreatedAt(failAt);
		spikeFailedResultRepository.save(fail);

		mockMvc.perform(post("/apis/spikes/{id}/rankings", spike.getId())
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("skipped"))
				.andExpect(jsonPath("$.model_text").value(""));

		verify(llmClient, never()).generate(anyString());
	}

	// Skips an open spike with no failed results, returns 200 skipped, and does not call the LLM.
	@Test
	void skipsSpike_withNoFailedResults() throws Exception {
		SpikeEntity spike = new SpikeEntity();
		spike.setProductName("NO-FAILS");
		spike.setProductCode("GM-BCM-01");
		spike.setWorkingOrders(List.of("WO-NO-FAILS-1"));
		spike.setDescription("open spike with no spike_failed_result rows");
		spike.setFailedTestItemsAbnormal(false);
		spike.setStatus(SpikeStatus.OPEN);
		spike.setCreatedAt(LocalDateTime.of(2026, 11, 24, 17, 5, 0).atZone(TORONTO).toInstant());
		spike = spikeRepository.save(spike);

		mockMvc.perform(post("/apis/spikes/{id}/rankings", spike.getId())
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("skipped"))
				.andExpect(jsonPath("$.model_text").value(""));

		verify(llmClient, never()).generate(anyString());
	}

	// Rejects an unknown spike id with 404 and does not call the LLM.
	@Test
	void rejectsUnknownSpike() throws Exception {
		mockMvc.perform(post("/apis/spikes/{id}/rankings", 9_999_999L)
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("The spike does not exist."));

		verify(llmClient, never()).generate(anyString());
	}

	// Rejects a closed (solved) spike with 409 and does not call the LLM.
	@Test
	void rejectsClosedSpike() throws Exception {
		List<SpikeEntity> closed = spikeRepository.findByStatus(SpikeStatus.SOLVED);
		assertThat(closed).as("seed must include a solved (closed) spike").isNotEmpty();
		Long closedId = closed.getFirst().getId();

		mockMvc.perform(post("/apis/spikes/{id}/rankings", closedId)
						.contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("The spike is not open."));

		verify(llmClient, never()).generate(anyString());
	}

	private SpikeEntity seededOpenSpike() {
		return spikeRepository.findByStatus(SpikeStatus.OPEN).stream()
				.filter(s -> "GM-BCM-01".equals(s.getProductCode()))
				.filter(s -> s.getWorkingOrders() != null && s.getWorkingOrders().contains("WO-BCM-20261124"))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("seed open icing spike missing"));
	}
}
