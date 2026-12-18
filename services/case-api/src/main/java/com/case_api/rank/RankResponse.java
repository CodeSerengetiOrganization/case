package com.case_api.rank;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Product rank reply. {@code status} is {@code ranked} or {@code skipped}.
 */
public record RankResponse(
		@JsonProperty("status") String status,
		@JsonProperty("model_text") String modelText) {

	public static RankResponse ranked(String modelText) {
		return new RankResponse("ranked", modelText == null ? "" : modelText);
	}

	public static RankResponse skipped() {
		return new RankResponse("skipped", "");
	}
}
