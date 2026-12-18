package com.case_api.packet;

/**
 * Spike has no failed manufacturing results. Rank service turns this into {@code skipped}.
 */
public class NoFailedManufacturingResult extends RuntimeException {

	public NoFailedManufacturingResult(Long spikeId) {
		super("spike has no failed results: " + spikeId);
	}
}
