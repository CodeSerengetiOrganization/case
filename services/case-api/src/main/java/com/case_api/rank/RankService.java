package com.case_api.rank;

import com.case_api.llm.LlmClient;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.NoFailedManufacturingResult;
import com.case_api.packet.RankPacketBuildResult;
import com.case_api.packet.RankPacketBuilder;
import org.springframework.stereotype.Service;

/**
 * Spike id in → build or skip → optional {@link LlmClient#generate} → {@link RankResponse}.
 */
@Service
public class RankService {

	private final RankPacketBuilder rankPacketBuilder;
	private final LlmClient llmClient;

	public RankService(RankPacketBuilder rankPacketBuilder, LlmClient llmClient) {
		this.rankPacketBuilder = rankPacketBuilder;
		this.llmClient = llmClient;
	}

	public RankResponse rank(Long spikeId) {
		RankPacketBuildResult built;
		try {
			built = rankPacketBuilder.build(spikeId);
		}
		catch (NoFailedManufacturingResult ex) {
			return RankResponse.skipped();
		}
		String packet = built.packet();
		if (packet == null || packet.isBlank()) {
			throw new BlankPacketException("The packet builder returned a blank packet.");
		}
		if (!built.usableSolvedCaseCites()) {
			return RankResponse.skipped();
		}
		String modelText = llmClient.generate(packet);
		return RankResponse.ranked(modelText);
	}
}
