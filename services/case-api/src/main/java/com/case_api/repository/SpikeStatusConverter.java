package com.case_api.repository;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persists {@link SpikeStatus} as {@code open} / {@code solved} (not {@code OPEN} / {@code SOLVED}).
 */
@Converter(autoApply = true)
public class SpikeStatusConverter implements AttributeConverter<SpikeStatus, String> {

	@Override
	public String convertToDatabaseColumn(SpikeStatus status) {
		return status == null ? null : status.getValue();
	}

	@Override
	public SpikeStatus convertToEntityAttribute(String dbValue) {
		return SpikeStatus.fromValue(dbValue);
	}
}
