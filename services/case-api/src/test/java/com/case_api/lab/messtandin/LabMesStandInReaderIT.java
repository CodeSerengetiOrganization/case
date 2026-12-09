package com.case_api.lab.messtandin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Live MySQL IT — lab humidity stand-in reader (issue 03 check 3 shape).
 */
@SpringBootTest
@Testcontainers
class LabMesStandInReaderIT {

	@Container
	@SuppressWarnings("resource")
	static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0.21")
			.withDatabaseName("case")
			.withUsername("case-user")
			.withPassword("case");

	@DynamicPropertySource
	static void datasourceProps(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
		registry.add("spring.datasource.username", MYSQL::getUsername);
		registry.add("spring.datasource.password", MYSQL::getPassword);
	}

	@Autowired
	private LabMesStandInReader reader;

	@Test
	void findHumidity_windowIncluding1900Seed_returnsSeededReading() {
		Instant from = Instant.parse("1900-01-01T09:00:00Z");
		Instant to = Instant.parse("1900-01-01T18:00:00Z");

		List<LabHumidityReading> rows = reader.findHumidity(
				LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID, from, to);

		assertThat(rows).isNotEmpty();
		assertThat(rows.getFirst().humidityPercent()).isEqualTo(82);
		assertThat(rows.getFirst().humiditySensorId()).isEqualTo(1);
	}

	@Test
	void findHumidity_emptyWindow_returnsEmpty_doesNotInvent() {
		Instant from = Instant.parse("2020-01-01T00:00:00Z");
		Instant to = Instant.parse("2020-01-01T01:00:00Z");

		List<LabHumidityReading> rows = reader.findHumidity(
				LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID, from, to);

		assertThat(rows).isEmpty();
	}
}
