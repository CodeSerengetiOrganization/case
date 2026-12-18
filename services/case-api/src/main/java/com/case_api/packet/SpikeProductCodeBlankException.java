package com.case_api.packet;

/**
 * Spike {@code product_code} is null or blank.
 */
public class SpikeProductCodeBlankException extends RuntimeException {

	public SpikeProductCodeBlankException() {
		super("spike product_code is blank");
	}
}
