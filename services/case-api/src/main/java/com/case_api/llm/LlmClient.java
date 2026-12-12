package com.case_api.llm;

/**
 * Port for a rented model call. One packet in, model text out.
 * Vendor adapters implement this. Call sites must not name the vendor.
 */
public interface LlmClient {

	/**
	 * Send one packet string to the rented model. Return the model text.
	 *
	 * @throws IllegalStateException if the API key is missing or the reply has no text
	 * @throws IllegalArgumentException if the packet is blank
	 */
	String generate(String packet);
}
