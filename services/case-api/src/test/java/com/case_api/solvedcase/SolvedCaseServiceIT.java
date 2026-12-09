package com.case_api.solvedcase;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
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
 * Live MySQL IT — import a report and read it back by rack.
 */
@SpringBootTest
@Testcontainers
class SolvedCaseServiceIT {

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
	private SolvedCaseService solvedCaseService;

	@Test
	void importReport_happyPath_storesAndFindsByRack() {
		SolvedCaseEntity report = new SolvedCaseEntity();
		report.setRackId("BCM-EOL-RACK-1");
		report.setFixtureId("BCM-EOL-FIX-1");
		report.setNestNumber(1);
		report.setPhenomena("switch-open");
		report.setRootCause("pin head rusting");
		report.setFixedMeasures("Replace the pin");
		report.setFixedAt(LocalDateTime.of(2025, 7, 15, 16, 5, 0));

		SolvedCaseEntity saved = solvedCaseService.importReport(report);
		assertThat(saved.getId()).isNotNull();
		assertThat(saved.getSpikeId()).isNull();

		List<SolvedCaseEntity> found = solvedCaseService.findReports(
				new SolvedCaseFilter("BCM-EOL-RACK-1", null, null, null, null, null, null, null));
		assertThat(found).isNotEmpty();
		assertThat(found.stream().anyMatch(r -> r.getId().equals(saved.getId()))).isTrue();
	}
}
