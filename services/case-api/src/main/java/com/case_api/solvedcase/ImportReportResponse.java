package com.case_api.solvedcase;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

public class ImportReportResponse {

	private final Long id;

	@JsonProperty("spike_id")
	private final Long spikeId;

	@JsonProperty("rack_id")
	private final String rackId;

	@JsonProperty("fixture_id")
	private final String fixtureId;

	@JsonProperty("nest_number")
	private final Integer nestNumber;

	@JsonProperty("product_code")
	private final String productCode;

	private final String phenomena;

	@JsonProperty("root_cause")
	private final String rootCause;

	@JsonProperty("fixed_measures")
	private final String fixedMeasures;

	@JsonProperty("fixed_at")
	private final LocalDateTime fixedAt;

	public ImportReportResponse(
			Long id,
			Long spikeId,
			String rackId,
			String fixtureId,
			Integer nestNumber,
			String productCode,
			String phenomena,
			String rootCause,
			String fixedMeasures,
			LocalDateTime fixedAt) {
		this.id = id;
		this.spikeId = spikeId;
		this.rackId = rackId;
		this.fixtureId = fixtureId;
		this.nestNumber = nestNumber;
		this.productCode = productCode;
		this.phenomena = phenomena;
		this.rootCause = rootCause;
		this.fixedMeasures = fixedMeasures;
		this.fixedAt = fixedAt;
	}

	static ImportReportResponse from(SolvedCaseEntity saved) {
		return new ImportReportResponse(
				saved.getId(),
				saved.getSpikeId(),
				saved.getRackId(),
				saved.getFixtureId(),
				saved.getNestNumber(),
				saved.getProductCode(),
				saved.getPhenomena(),
				saved.getRootCause(),
				saved.getFixedMeasures(),
				saved.getFixedAt());
	}

	public Long getId() {
		return id;
	}

	public Long getSpikeId() {
		return spikeId;
	}

	public String getRackId() {
		return rackId;
	}

	public String getFixtureId() {
		return fixtureId;
	}

	public Integer getNestNumber() {
		return nestNumber;
	}

	public String getProductCode() {
		return productCode;
	}

	public String getPhenomena() {
		return phenomena;
	}

	public String getRootCause() {
		return rootCause;
	}

	public String getFixedMeasures() {
		return fixedMeasures;
	}

	public LocalDateTime getFixedAt() {
		return fixedAt;
	}
}
