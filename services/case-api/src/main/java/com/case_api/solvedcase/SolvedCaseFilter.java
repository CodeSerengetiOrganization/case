package com.case_api.solvedcase;

import java.time.LocalDateTime;

/**
 * Optional AND filters for {@code solved_case}. Null fields are not applied.
 * Does not filter by {@code id}.
 */
public record SolvedCaseFilter(
		String rackId,
		String fixtureId,
		Integer nestNumber,
		String productCode,
		String phenomena,
		String rootCause,
		String fixedMeasures,
		LocalDateTime fixedAt) {
}
