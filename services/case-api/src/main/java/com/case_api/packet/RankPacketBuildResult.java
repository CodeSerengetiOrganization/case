package com.case_api.packet;

/**
 * Built rank packet. {@code usableSolvedCaseCites} is false when cite gather finds no rows.
 */
public record RankPacketBuildResult(String packet, boolean usableSolvedCaseCites) {
}
