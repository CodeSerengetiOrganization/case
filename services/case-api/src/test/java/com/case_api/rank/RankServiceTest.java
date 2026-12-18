package com.case_api.rank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.case_api.llm.LlmClient;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.NoFailedManufacturingResult;
import com.case_api.packet.RankPacketBuildResult;
import com.case_api.packet.RankPacketBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RankServiceTest {

	@Mock
	private RankPacketBuilder rankPacketBuilder;

	@Mock
	private LlmClient llmClient;

	@InjectMocks
	private RankService rankService;

	// Calls the model once and returns ranked when the packet has usable solved_case cites.
	@Test
	void rank_whenUsableSolvedCaseCites_callsModelOnce() {
		when(rankPacketBuilder.build(28L)).thenReturn(new RankPacketBuildResult("packet-body", true));
		when(llmClient.generate("packet-body")).thenReturn("1) icing");

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertEquals("1) icing", response.modelText());
		verify(llmClient).generate("packet-body");
	}

	// Returns skipped and does not call the model when the packet has no usable solved_case cites.
	@Test
	void rank_whenNoUsableSolvedCaseCites_skipsModel() {
		when(rankPacketBuilder.build(28L)).thenReturn(new RankPacketBuildResult("packet-body", false));

		RankResponse response = rankService.rank(28L);

		assertEquals("skipped", response.status());
		assertEquals("", response.modelText());
		verify(llmClient, never()).generate(anyString());
	}

	// Returns skipped and does not call the model when the spike has no failed manufacturing results.
	@Test
	void rank_whenNoFailedResults_skipsModel() {
		when(rankPacketBuilder.build(28L)).thenThrow(new NoFailedManufacturingResult(28L));

		RankResponse response = rankService.rank(28L);

		assertEquals("skipped", response.status());
		assertEquals("", response.modelText());
		verify(llmClient, never()).generate(anyString());
	}

	// Throws BlankPacketException and does not call the model when a ranked-path packet is blank.
	@Test
	void rank_whenBlankPacketOnRankedPath_throwsBlankPacketException() {
		when(rankPacketBuilder.build(28L)).thenReturn(new RankPacketBuildResult("  ", true));

		assertThrows(BlankPacketException.class, () -> rankService.rank(28L));
		verify(llmClient, never()).generate(anyString());
	}
}
