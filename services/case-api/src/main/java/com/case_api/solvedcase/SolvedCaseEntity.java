package com.case_api.solvedcase;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "solved_case")
public class SolvedCaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Null on paper import. Set when the report belongs to a CASE spike. */
	@Column(name = "spike_id")
	private Long spikeId;

	@Embedded
	private RackFixtureNest rackFixtureNest = new RackFixtureNest();

	@Column(name = "product_code", length = 128)
	private String productCode;

	@Column(name = "phenomena", length = 128)
	private String phenomena;

	@Column(name = "root_cause", length = 256)
	private String rootCause;

	@Column(name = "fixed_measures", length = 256)
	private String fixedMeasures;

	@Column(name = "fixed_at")
	private LocalDateTime fixedAt;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getSpikeId() {
		return spikeId;
	}

	public void setSpikeId(Long spikeId) {
		this.spikeId = spikeId;
	}

	public RackFixtureNest getRackFixtureNest() {
		return rackFixtureNest;
	}

	public void setRackFixtureNest(RackFixtureNest rackFixtureNest) {
		this.rackFixtureNest = rackFixtureNest;
	}

	public String getRackId() {
		return rackFixtureNest == null ? null : rackFixtureNest.getRackId();
	}

	public void setRackId(String rackId) {
		if (rackFixtureNest == null) {
			rackFixtureNest = new RackFixtureNest();
		}
		rackFixtureNest.setRackId(rackId);
	}

	public String getFixtureId() {
		return rackFixtureNest == null ? null : rackFixtureNest.getFixtureId();
	}

	public void setFixtureId(String fixtureId) {
		if (rackFixtureNest == null) {
			rackFixtureNest = new RackFixtureNest();
		}
		rackFixtureNest.setFixtureId(fixtureId);
	}

	public Integer getNestNumber() {
		return rackFixtureNest == null ? null : rackFixtureNest.getNestNumber();
	}

	public void setNestNumber(Integer nestNumber) {
		if (rackFixtureNest == null) {
			rackFixtureNest = new RackFixtureNest();
		}
		rackFixtureNest.setNestNumber(nestNumber);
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
