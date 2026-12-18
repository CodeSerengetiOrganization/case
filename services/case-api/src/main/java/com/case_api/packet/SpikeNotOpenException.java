package com.case_api.packet;

/**
 * The spike exists but is not open.
 */
public class SpikeNotOpenException extends RuntimeException {

	public SpikeNotOpenException(Long spikeId) {
		super("spike is not open: " + spikeId);
	}
}
