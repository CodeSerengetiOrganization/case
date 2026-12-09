package com.case_api.repository;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Spike lifecycle. Wire and DB values are {@code open} / {@code solved}.
 */
public enum SpikeStatus {
	OPEN("open"),
	SOLVED("solved");

	private final String value;

	SpikeStatus(String value) {
		this.value = value;
	}

	@JsonValue
	public String getValue() {
		return value;
	}

	@JsonCreator
	public static SpikeStatus fromValue(String value) {
		if (value == null) {
			return null;
		}
		for (SpikeStatus status : values()) {
			if (status.value.equals(value)) {
				return status;
			}
		}
		throw new IllegalArgumentException("Unknown spike status: " + value);
	}
}
