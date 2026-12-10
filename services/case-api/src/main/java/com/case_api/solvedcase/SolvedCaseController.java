package com.case_api.solvedcase;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Import and read solved-case reports.
 */
@RestController
@RequestMapping("/apis/solved-cases")
public class SolvedCaseController {

	private final SolvedCaseService solvedCaseService;

	public SolvedCaseController(SolvedCaseService solvedCaseService) {
		this.solvedCaseService = solvedCaseService;
	}

	@GetMapping
	public ResponseEntity<List<ImportReportResponse>> findReports(
			@RequestParam(name = "rack_id", required = false) String rackId,
			@RequestParam(name = "fixture_id", required = false) String fixtureId,
			@RequestParam(name = "nest_number", required = false) Integer nestNumber,
			@RequestParam(name = "product_code", required = false) String productCode,
			@RequestParam(name = "phenomena", required = false) String phenomena,
			@RequestParam(name = "root_cause", required = false) String rootCause,
			@RequestParam(name = "fixed_measures", required = false) String fixedMeasures,
			@RequestParam(name = "fixed_at", required = false)
			@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fixedAt) {
		SolvedCaseFilter filter = new SolvedCaseFilter(
				rackId,
				fixtureId,
				nestNumber,
				productCode,
				phenomena,
				rootCause,
				fixedMeasures,
				fixedAt);
		List<ImportReportResponse> body = solvedCaseService
				.findReports(filter)
				.stream()
				.map(ImportReportResponse::from)
				.toList();
		return ResponseEntity.ok(body);
	}

	@PostMapping("/imports")
	public ResponseEntity<ImportReportResponse> importReport(@RequestBody ImportReportRequest request) {
		SolvedCaseEntity report = new SolvedCaseEntity();
		report.setRackId(request.getRackId());
		report.setFixtureId(request.getFixtureId());
		report.setNestNumber(request.getNestNumber());
		report.setProductCode(request.getProductCode());
		report.setPhenomena(request.getPhenomena());
		report.setRootCause(request.getRootCause());
		report.setFixedMeasures(request.getFixedMeasures());
		report.setFixedAt(request.getFixedAt());

		SolvedCaseEntity saved = solvedCaseService.importReport(report);
		return ResponseEntity.status(HttpStatus.CREATED).body(ImportReportResponse.from(saved));
	}
}
