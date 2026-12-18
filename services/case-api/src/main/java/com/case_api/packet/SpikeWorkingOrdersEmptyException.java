package com.case_api.packet;

/**
 * Spike {@code working_orders} is empty or the first element is blank.
 */
public class SpikeWorkingOrdersEmptyException extends RuntimeException {

	public SpikeWorkingOrdersEmptyException() {
		super("working_orders is empty");
	}
}
