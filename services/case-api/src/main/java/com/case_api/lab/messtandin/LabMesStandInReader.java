package com.case_api.lab.messtandin;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * LAB only. Packet builders and {@link LabMesStandInController} use this.
 * Lab packs use sensor id 1. Work Center id comes from {@code humidity_sensor}.
 */
@Service
public class LabMesStandInReader {

	/** Lab packs: sensor id 1. Resolve Work Center from {@code humidity_sensor}. */
	public static final int LAB_HUMIDITY_SENSOR_ID = 1;

	private final LabMesStandInRepository repository;

	public LabMesStandInReader(LabMesStandInRepository repository) {
		this.repository = repository;
	}

	public List<LabHumidityReading> findHumidity(
			int humiditySensorId,
			Instant fromInclusive,
			Instant toExclusive) {
		return repository.findHumidityBySensorAndTimeRange(humiditySensorId, fromInclusive, toExclusive);
	}

	/**
	 * Work Center id from {@code humidity_sensor}. Empty when the sensor row is missing.
	 */
	public Optional<String> findWorkCenterId(int humiditySensorId) {
		return repository.findWorkCenterIdBySensorId(humiditySensorId);
	}
}
