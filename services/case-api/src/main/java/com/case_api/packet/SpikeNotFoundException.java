package com.case_api.packet;

/**
 * No spike row for the requested id.
 */
public class SpikeNotFoundException extends RuntimeException {

	public SpikeNotFoundException(Long spikeId) {
		super("spike not found: " + spikeId);
	}
}
