package com.case_api.solvedcase;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SolvedCaseRepository extends JpaRepository<SolvedCaseEntity, Long> {

	@Query("""
			select s from SolvedCaseEntity s
			where (:rackId is null or s.rackFixtureNest.rackId = :rackId)
			  and (:fixtureId is null or s.rackFixtureNest.fixtureId = :fixtureId)
			  and (:nestNumber is null or s.rackFixtureNest.nestNumber = :nestNumber)
			  and (:productCode is null or s.productCode = :productCode)
			  and (:phenomena is null or s.phenomena = :phenomena)
			  and (:rootCause is null or s.rootCause = :rootCause)
			  and (:fixedMeasures is null or s.fixedMeasures = :fixedMeasures)
			  and (:fixedAt is null or s.fixedAt = :fixedAt)
			""")
	List<SolvedCaseEntity> findByFilters(
			@Param("rackId") String rackId,
			@Param("fixtureId") String fixtureId,
			@Param("nestNumber") Integer nestNumber,
			@Param("productCode") String productCode,
			@Param("phenomena") String phenomena,
			@Param("rootCause") String rootCause,
			@Param("fixedMeasures") String fixedMeasures,
			@Param("fixedAt") LocalDateTime fixedAt);
}
