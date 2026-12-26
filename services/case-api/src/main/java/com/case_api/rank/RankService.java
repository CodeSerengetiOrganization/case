package com.case_api.rank;

import com.case_api.llm.LlmClient;
import com.case_api.packet.BlankPacketException;
import com.case_api.packet.NoFailedManufacturingResult;
import com.case_api.packet.RankPacketBuildResult;
import com.case_api.packet.RankPacketBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Spike id in → build or skip → optional {@link LlmClient#generate} → {@link RankResponse}.
 */
@Service
public class RankService {

	private static final String UNKNOWN_REPLY =
			"unknown. Ask a senior field engineer to take the case.";

	private static final Pattern DOC_ID_PATTERN = Pattern.compile("Doc\\s+(\\d+)");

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
		String checkedText = checkPacketEvidence(modelText, built.packetEvidenceIds());
		return RankResponse.ranked(checkedText);
	}

	private String checkPacketEvidence(String modelText, Set<Long> packetEvidenceIds) {
		String[] blocks = modelText.split("\\n\\n+");
		List<String> keptBlocks = new ArrayList<>();

		for (String block : blocks) {
			String[] lines = block.split("\\n", -1);
			int matchingDocsLineIndex = -1;
			for (int i = 0; i < lines.length; i++) {
				if (lines[i].contains("Matching Docs:")) {
					matchingDocsLineIndex = i;
					break;
				}
			}
			if (matchingDocsLineIndex < 0) {
				continue;
			}

			String matchingDocsLine = lines[matchingDocsLineIndex];
			Matcher matcher = DOC_ID_PATTERN.matcher(matchingDocsLine);
			List<String> validDocs = new ArrayList<>();
			List<String> fakeDocs = new ArrayList<>();

			while (matcher.find()) {
				String docId = matcher.group(1);
				String docLabel = "Doc " + docId;
				if (isPacketEvidenceId(docId, packetEvidenceIds)) {
					validDocs.add(docLabel);
				}
				else {
					fakeDocs.add(docLabel);
				}
			}

			if (validDocs.isEmpty()) {
				continue;
			}

			String keptBlock = String.join("\n", lines);
			if (!fakeDocs.isEmpty()) {
				int colonIndex = matchingDocsLine.indexOf("Matching Docs:");
				String prefix = matchingDocsLine.substring(0, colonIndex + "Matching Docs:".length());
				String rest = matchingDocsLine.substring(colonIndex + "Matching Docs:".length());
				if (rest.startsWith("**")) {
					prefix = prefix + "**";
				}
				lines[matchingDocsLineIndex] = prefix + " " + String.join(", ", validDocs);
				keptBlock = String.join("\n", lines)
						+ "\n   - Warning: CASE removed ids that were not in this packet: "
						+ String.join(", ", fakeDocs)
						+ ".";
			}

			keptBlocks.add(keptBlock);
		}

		if (keptBlocks.isEmpty()) {
			return UNKNOWN_REPLY;
		}

		return String.join("\n\n", renumberKeptBlocks(keptBlocks));
	}

	/** The model can invent an id that is too large for a {@code long}. That id is a fake id. */
	private static boolean isPacketEvidenceId(String docId, Set<Long> packetEvidenceIds) {
		try {
			return packetEvidenceIds.contains(Long.parseLong(docId));
		}
		catch (NumberFormatException ex) {
			return false;
		}
	}

	private List<String> renumberKeptBlocks(List<String> keptBlocks) {
		List<String> numberedBlocks = new ArrayList<>();
		int rank = 1;
		for (String block : keptBlocks) {
			String[] lines = block.split("\\n", -1);
			if (lines.length > 0) {
				lines[0] = lines[0].replaceFirst("^\\d+\\.", rank + ".");
			}
			numberedBlocks.add(String.join("\n", lines));
			rank++;
		}
		return numberedBlocks;
	}
}
