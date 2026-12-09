package com.case_api.lab.messtandin;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * LAB only. Packet builders and {@link LabMesStandInController} use this.
 * Lab packs use sensor id 1 for Work Center AEL-02.
 */
@Service
public class LabMesStandInReader {

	/** Lab packs: AEL-02 sensor. Product path must resolve by work_center_id later. */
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
}
