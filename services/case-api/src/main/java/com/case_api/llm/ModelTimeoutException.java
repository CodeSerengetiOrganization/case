package com.case_api.llm;

/**
 * The model HTTP call timed out (connect or read).
 */
public class ModelTimeoutException extends LlmClientException {

	public ModelTimeoutException(String message, Throwable cause) {
		super(message, cause);
	}
}
