package com.case_api.llm;

/**
 * Port for a rented model call. One packet in, model text out.
 * Vendor adapters implement this. Call sites must not name the vendor.
 */
public interface LlmClient {

	/**
	 * Send one packet string to the rented model. Return the model text.
	 *
	 * @throws GeminiApiKeyMissingException if the API key is missing
	 * @throws ModelTimeoutException if the model call times out
	 * @throws ModelMaxTokensException if the reply stops at the output token limit
	 * @throws LlmClientException if the model call fails for any other reason
	 * @throws com.case_api.packet.BlankPacketException if the packet is blank
	 */
	String generate(String packet);
}
