package com.case_api;

import com.case_api.lab.messtandin.LabMesStandInRepository;
import com.case_api.repository.SpikeFailedResultRepository;
import com.case_api.repository.SpikeProductLockRepository;
import com.case_api.repository.SpikeRepository;
import com.case_api.solvedcase.SolvedCaseRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Scaffold smoke test — no live MySQL required.
 * Persistence beans are mocked because this test excludes DataSource, JPA, and Flyway.
 */
@SpringBootTest(properties = {
		"spring.autoconfigure.exclude="
				+ "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
				+ "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
				+ "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
})
class CaseApiApplicationTests {

	@MockitoBean
	private SpikeRepository spikeRepository;

	@MockitoBean
	private SpikeFailedResultRepository spikeFailedResultRepository;

	@MockitoBean
	private SpikeProductLockRepository spikeProductLockRepository;

	@MockitoBean
	private EntityManager entityManager;

	@MockitoBean
	private SolvedCaseRepository solvedCaseRepository;

	@MockitoBean
	private LabMesStandInRepository labMesStandInRepository;

	@Test
	void contextLoads() {
	}

}
