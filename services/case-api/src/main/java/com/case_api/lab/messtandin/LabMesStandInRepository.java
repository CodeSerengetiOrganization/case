package com.case_api.lab.messtandin;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * LAB / TECH-DEBT: JDBC reads against the case DB. No public MES HTTP surface.
 */
@Repository
public class LabMesStandInRepository {

	private static final RowMapper<LabHumidityReading> HUMIDITY_ROW = (rs, rowNum) -> new LabHumidityReading(
			rs.getLong("id"),
			rs.getInt("humidity_sensor_id"),
			rs.getInt("humidity"),
			rs.getTimestamp("recorded_on").toInstant());

	private final JdbcTemplate jdbc;

	public LabMesStandInRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Humidity rows for one sensor in {@code [fromInclusive, toExclusive)}.
	 */
	public List<LabHumidityReading> findHumidityBySensorAndTimeRange(
			int humiditySensorId,
			Instant fromInclusive,
			Instant toExclusive) {
		Objects.requireNonNull(fromInclusive, "fromInclusive");
		Objects.requireNonNull(toExclusive, "toExclusive");
		return jdbc.query(
				"""
				SELECT id, humidity_sensor_id, humidity, recorded_on
				FROM line_humidity_log
				WHERE humidity_sensor_id = ?
				  AND recorded_on >= ?
				  AND recorded_on < ?
				ORDER BY recorded_on
				""",
				HUMIDITY_ROW,
				humiditySensorId,
				Timestamp.from(fromInclusive),
				Timestamp.from(toExclusive));
	}

	/**
	 * Work Center id for one humidity sensor. Empty when the sensor row is missing.
	 */
	public Optional<String> findWorkCenterIdBySensorId(int humiditySensorId) {
		List<String> rows = jdbc.query(
				"""
				SELECT work_center_id
				FROM humidity_sensor
				WHERE id = ?
				""",
				(rs, rowNum) -> rs.getString("work_center_id"),
				humiditySensorId);
		if (rows.isEmpty()) {
			return Optional.empty();
		}
		return Optional.ofNullable(rows.getFirst());
	}
}
