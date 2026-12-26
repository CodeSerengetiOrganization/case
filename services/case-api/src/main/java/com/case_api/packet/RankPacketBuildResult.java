package com.case_api.packet;

import java.util.Set;

/**
 * Built rank packet. {@code usableSolvedCaseCites} is false when cite gather finds no rows.
 * {@code packetEvidenceIds} is the solved case cite ids in this packet.
 */
public record RankPacketBuildResult(
		String packet,
		boolean usableSolvedCaseCites,
		Set<Long> packetEvidenceIds) {
}
