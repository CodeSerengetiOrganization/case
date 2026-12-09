package com.case_api.lab.icing;

import static org.assertj.core.api.Assertions.assertThat;

import com.case_api.repository.SpikeEntity;
import com.case_api.repository.SpikeFailedResultRepository;
import com.case_api.repository.SpikeRepository;
import com.case_api.repository.SpikeStatus;
import com.case_api.solvedcase.SolvedCaseEntity;
import com.case_api.solvedcase.SolvedCaseFilter;
import com.case_api.solvedcase.SolvedCaseService;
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
 * Live MySQL IT — Jun icing pack seed counts (03-03 eng shape).
 */
@SpringBootTest
@Testcontainers
class IcingMockSeedIT {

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
	private SpikeRepository spikeRepository;

	@Autowired
	private SpikeFailedResultRepository spikeFailedResultRepository;

	@Autowired
	private SolvedCaseService solvedCaseService;

	@Test
	void icingSeed_landsSolvedStationSpikesFailsAndCites() {
		List<SpikeEntity> solved = spikeRepository.findAll().stream()
				.filter(s -> s.getStatus() == SpikeStatus.SOLVED)
				.toList();
		assertThat(solved).hasSize(12);

		assertThat(spikeFailedResultRepository.count()).isEqualTo(360);

		List<SolvedCaseEntity> cites = solvedCaseService.findReports(
				new SolvedCaseFilter(null, null, null, "GM-BCM-01", null, "probe / pin icing", null, null));
		assertThat(cites).hasSize(16);
		assertThat(cites).allMatch(c -> c.getSpikeId() != null);
		assertThat(cites).allMatch(c -> {
			LocalDateTime at = c.getFixedAt();
			return at.getHour() == 16 && at.getMinute() == 5 && at.getSecond() == 0;
		});
		assertThat(cites.stream().map(SolvedCaseEntity::getFixtureId).toList())
				.doesNotContain("BCM-EOL-FIX-1-A", "BCM-EOL-FIX-1-B")
				.contains("BCM-EOL-FIX-1", "BCM-EOL-FIX-2", "BCM-EOL-FIX-3");
	}
}
