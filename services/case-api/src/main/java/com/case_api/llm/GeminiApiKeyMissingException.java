package com.case_api.llm;

/**
 * Thrown when {@code GEMINI_API_KEY} is missing or blank at generate time.
 */
public class GeminiApiKeyMissingException extends IllegalStateException {

	public GeminiApiKeyMissingException() {
		super("GEMINI_API_KEY is missing. Set it in the process environment.");
	}
}
