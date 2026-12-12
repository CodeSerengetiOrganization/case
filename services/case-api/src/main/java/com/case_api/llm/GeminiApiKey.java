package com.case_api.llm;

/**
 * Production source of {@code GEMINI_API_KEY}. Read at generate time, not at bean create.
 */
public class GeminiApiKey {

	public static final String ENV_NAME = "GEMINI_API_KEY";

	private final String value;

	public GeminiApiKey(String value) {
		this.value = value;
	}

	public static GeminiApiKey fromEnvironment() {
		return new GeminiApiKey(System.getenv(ENV_NAME));
	}

	public String value() {
		return value;
	}
}
