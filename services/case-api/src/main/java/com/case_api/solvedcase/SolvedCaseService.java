package com.case_api.solvedcase;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SolvedCaseService {

	private final SolvedCaseRepository solvedCaseRepository;

	public SolvedCaseService(SolvedCaseRepository solvedCaseRepository) {
		this.solvedCaseRepository = solvedCaseRepository;
	}

	public SolvedCaseEntity importReport(SolvedCaseEntity report) {
		return solvedCaseRepository.save(report);
	}

	public List<SolvedCaseEntity> findReports(SolvedCaseFilter filter) {
		SolvedCaseFilter f = filter == null
				? new SolvedCaseFilter(null, null, null, null, null, null, null, null)
				: filter;
		return solvedCaseRepository.findByFilters(
				f.rackId(),
				f.fixtureId(),
				f.nestNumber(),
				f.productCode(),
				f.phenomena(),
				f.rootCause(),
				f.fixedMeasures(),
				f.fixedAt());
	}
}
