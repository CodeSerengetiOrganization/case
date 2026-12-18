package com.case_api.llm;

/**
 * The model reply stopped at the output token limit. Partial text stays in the log only.
 */
public class ModelMaxTokensException extends LlmClientException {

	public ModelMaxTokensException(String message) {
		super(message);
	}
}
