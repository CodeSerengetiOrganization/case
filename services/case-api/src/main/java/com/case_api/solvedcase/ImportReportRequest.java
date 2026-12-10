package com.case_api.solvedcase;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;

/**
 * POST /apis/solved-cases/imports — old report body.
 * Every field may be null or empty.
 */
public class ImportReportRequest {

	@JsonProperty("rack_id")
	private String rackId;

	@JsonProperty("fixture_id")
	private String fixtureId;

	@JsonProperty("nest_number")
	private Integer nestNumber;

	@JsonProperty("product_code")
	private String productCode;

	@JsonProperty("phenomena")
	private String phenomena;

	@JsonProperty("root_cause")
	private String rootCause;

	@JsonProperty("fixed_measures")
	private String fixedMeasures;

	@JsonProperty("fixed_at")
	private LocalDateTime fixedAt;

	public String getRackId() {
		return rackId;
	}

	public void setRackId(String rackId) {
		this.rackId = rackId;
	}

	public String getFixtureId() {
		return fixtureId;
	}

	public void setFixtureId(String fixtureId) {
		this.fixtureId = fixtureId;
	}

	public Integer getNestNumber() {
		return nestNumber;
	}

	public void setNestNumber(Integer nestNumber) {
		this.nestNumber = nestNumber;
	}

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public String getPhenomena() {
		return phenomena;
	}

	public void setPhenomena(String phenomena) {
		this.phenomena = phenomena;
	}

	public String getRootCause() {
		return rootCause;
	}

	public void setRootCause(String rootCause) {
		this.rootCause = rootCause;
	}

	public String getFixedMeasures() {
		return fixedMeasures;
	}

	public void setFixedMeasures(String fixedMeasures) {
		this.fixedMeasures = fixedMeasures;
	}

	public LocalDateTime getFixedAt() {
		return fixedAt;
	}

	public void setFixedAt(LocalDateTime fixedAt) {
		this.fixedAt = fixedAt;
	}
}
