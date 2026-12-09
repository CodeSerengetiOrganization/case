package com.case_api.solvedcase;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * The rack, the fixture, and the nest on one solved-case row.
 */
@Embeddable
public class RackFixtureNest {

	@Column(name = "rack_id", length = 128)
	private String rackId;

	@Column(name = "fixture_id", length = 128)
	private String fixtureId;

	@Column(name = "nest_number")
	private Integer nestNumber;

	public RackFixtureNest() {
	}

	public RackFixtureNest(String rackId, String fixtureId, Integer nestNumber) {
		this.rackId = rackId;
		this.fixtureId = fixtureId;
		this.nestNumber = nestNumber;
	}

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

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof RackFixtureNest that)) {
			return false;
		}
		return Objects.equals(rackId, that.rackId)
				&& Objects.equals(fixtureId, that.fixtureId)
				&& Objects.equals(nestNumber, that.nestNumber);
	}

	@Override
	public int hashCode() {
		return Objects.hash(rackId, fixtureId, nestNumber);
	}
}
