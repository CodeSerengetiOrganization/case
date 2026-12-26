package com.case_api.rank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.case_api.llm.LlmClient;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.NoFailedManufacturingResult;
import com.case_api.packet.RankPacketBuildResult;
import com.case_api.packet.RankPacketBuilder;
import java.util.Set;
import org.junit.jupiter.api.Tag;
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
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** Doc 1, Doc 2
				   - **Reason:** Supported by packet cites.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(1L, 2L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertEquals(modelReply, response.modelText());
		verify(llmClient).generate("packet-body");
	}

	// Returns skipped and does not call the model when the packet has no usable solved_case cites.
	@Test
	void rank_whenNoUsableSolvedCaseCites_skipsModel() {
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", false, Set.of()));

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
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("  ", true, Set.of(1L)));

		assertThrows(BlankPacketException.class, () -> rankService.rank(28L));
		verify(llmClient, never()).generate(anyString());
	}

	// Keeps both #1 and #2 when both cite solved case cite ids from this packet.
	@Test
	@Tag("TC-01")
	@Tag("AC-01")
	void rank_whenTopTwoCausesCitePacketIds_keepsBothCauses() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** Doc 1, Doc 2
				   - **Reason:** Icing cases match.

				2. **pin head rusting**
				   - **Matching Docs:** Doc 32, Doc 33
				   - **Reason:** Rust cases match.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(1L, 2L, 32L, 33L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertTrue(response.modelText().contains("probe / pin icing"));
		assertTrue(response.modelText().contains("pin head rusting"));
		String[] candidates = response.modelText().split("\\n\\n+");
		assertEquals(2, candidates.length);
		assertTrue(candidates[0].contains("probe / pin icing"));
		assertTrue(candidates[0].contains("Matching Docs:** Doc 1, Doc 2"));
		assertTrue(candidates[1].contains("pin head rusting"));
		assertTrue(candidates[1].contains("Matching Docs:** Doc 32, Doc 33"));
	}

	// Drops #1 icing with Matching Docs none and promotes #2 rusting.
	@Test
	@Tag("TC-02")
	@Tag("AC-02")
	void rank_whenTopCauseHasNoPacketEvidence_promotesNextCause() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** (None)
				   - **Reason:** Wet day humidity.

				2. **pin head rusting**
				   - **Matching Docs:** Doc 32, Doc 33
				   - **Reason:** Rust cases match.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(32L, 33L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertFalse(response.modelText().contains("probe / pin icing"));
		assertTrue(response.modelText().contains("pin head rusting"));
		String[] candidates = response.modelText().split("\\n\\n+");
		assertEquals(1, candidates.length);
		assertTrue(candidates[0].contains("1. **pin head rusting**"));
		assertFalse(candidates[0].contains("2. **pin head rusting**"));
		assertTrue(candidates[0].contains("Matching Docs:** Doc 32, Doc 33"));
		assertFalse(candidates[0].contains("Doc 1"));
	}

	// Returns unknown fallback when every ranked cause has Matching Docs none.
	@Test
	@Tag("TC-03")
	@Tag("AC-03")
	void rank_whenEveryCauseHasMatchingDocsNone_returnsUnknown() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** (None)
				   - **Reason:** Wet day humidity.

				2. **pin head rusting**
				   - **Matching Docs:** (None)
				   - **Reason:** No matching docs.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(32L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertEquals("unknown. Ask a senior field engineer to take the case.", response.modelText());
		assertFalse(response.modelText().contains("Doc "));
		assertFalse(response.modelText().contains("probe / pin icing"));
		assertFalse(response.modelText().contains("pin head rusting"));
	}

	// Drops #1 when it cites only fake ids and promotes #2.
	@Test
	@Tag("TC-04")
	@Tag("AC-04")
	void rank_whenTopCauseCitesOnlyFakeIds_promotesNextCause() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** Doc 999
				   - **Reason:** Fake cite.

				2. **pin head rusting**
				   - **Matching Docs:** Doc 32
				   - **Reason:** Real cite.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(32L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertFalse(response.modelText().contains("probe / pin icing"));
		assertFalse(response.modelText().contains("Doc 999"));
		assertTrue(response.modelText().contains("pin head rusting"));
		String[] candidates = response.modelText().split("\\n\\n+");
		assertEquals(1, candidates.length);
		assertTrue(candidates[0].contains("1. **pin head rusting**"));
		assertFalse(candidates[0].contains("2. **pin head rusting**"));
		assertTrue(candidates[0].contains("Matching Docs:** Doc 32"));
		assertFalse(candidates[0].contains("Doc 999"));
	}

	// Keeps #1, strips fake id, and adds warning under #1 when #1 cites mixed packet and fake ids.
	@Test
	@Tag("TC-05")
	@Tag("AC-05")
	void rank_whenCauseCitesMixedPacketAndFakeIds_keepsCauseAndStripsFakeIds() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** Doc 1, Doc 999
				   - **Reason:** Mixed cites.

				2. **pin head rusting**
				   - **Matching Docs:** Doc 32
				   - **Reason:** Real cite.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(1L, 32L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertTrue(response.modelText().contains("probe / pin icing"));
		assertTrue(response.modelText().contains("Matching Docs:** Doc 1"));
		assertFalse(response.modelText().contains("Doc 1, Doc 999"));
		assertTrue(response.modelText().contains("pin head rusting"));
		String[] candidates = response.modelText().split("\\n\\n+");
		assertEquals(2, candidates.length);
		assertTrue(candidates[0].contains("probe / pin icing"));
		assertTrue(candidates[0].contains("Matching Docs:** Doc 1"));
		assertFalse(candidates[0].contains("Matching Docs:** Doc 1, Doc 999"));
		assertTrue(candidates[0].contains(
				"Warning: CASE removed ids that were not in this packet: Doc 999."));
		assertTrue(candidates[1].contains("pin head rusting"));
		assertTrue(candidates[1].contains("Matching Docs:** Doc 32"));
		assertFalse(candidates[1].contains("Doc 999"));
	}

	// Drops #1 and promotes #2 when #1 cites a doc id that is too large for a long.
	@Test
	@Tag("TC-07")
	@Tag("AC-04")
	void rank_whenTopCauseCitesOversizedDocId_promotesNextCause() {
		String modelReply = """
				1. **probe / pin icing**
				   - **Matching Docs:** Doc 99999999999999999999
				   - **Reason:** Oversized fake cite.

				2. **pin head rusting**
				   - **Matching Docs:** Doc 32
				   - **Reason:** Real cite.""";
		String checkedReply = """
				1. **pin head rusting**
				   - **Matching Docs:** Doc 32
				   - **Reason:** Real cite.""";
		when(rankPacketBuilder.build(28L))
				.thenReturn(new RankPacketBuildResult("packet-body", true, Set.of(32L)));
		when(llmClient.generate("packet-body")).thenReturn(modelReply);

		RankResponse response = rankService.rank(28L);

		assertEquals("ranked", response.status());
		assertEquals(checkedReply, response.modelText());
	}
}
