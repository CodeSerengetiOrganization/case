package com.case_api.packet;

/**
 * Humidity sensor row is missing, or {@code work_center_id} is blank.
 */
public class HumidityWorkCenterMissingException extends RuntimeException {

	public HumidityWorkCenterMissingException(int humiditySensorId) {
		super("humidity_sensor work_center_id missing for sensor id " + humiditySensorId);
	}
}
