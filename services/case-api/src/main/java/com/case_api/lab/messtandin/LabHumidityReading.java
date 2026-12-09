package com.case_api.lab.messtandin;

import java.time.Instant;

/**
 * One {@code line_humidity_log} row. Lab stand-in only.
 */
public record LabHumidityReading(
		long id,
		int humiditySensorId,
		int humidityPercent,
		Instant recordedOn) {
}
