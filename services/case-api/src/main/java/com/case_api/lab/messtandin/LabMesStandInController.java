package com.case_api.lab.messtandin;

import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * LAB / TECH-DEBT: dirty Postman reads only. Not a MES product API.
 */
@RestController
@RequestMapping("/lab/mes-standin")
public class LabMesStandInController {

	private final LabMesStandInReader reader;

	public LabMesStandInController(LabMesStandInReader reader) {
		this.reader = reader;
	}

	@GetMapping("/humidity")
	public ResponseEntity<List<LabHumidityReading>> findHumidity(
			@RequestParam(name = "humidity_sensor_id") int humiditySensorId,
			@RequestParam(name = "from")
			@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromInclusive,
			@RequestParam(name = "to")
			@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toExclusive) {
		return ResponseEntity.ok(reader.findHumidity(humiditySensorId, fromInclusive, toExclusive));
	}
}
