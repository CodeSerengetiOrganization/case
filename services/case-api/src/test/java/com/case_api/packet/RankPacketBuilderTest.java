package com.case_api.packet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.case_api.lab.messtandin.LabHumidityReading;
import com.case_api.lab.messtandin.LabMesStandInReader;
import com.case_api.repository.SpikeEntity;
import com.case_api.repository.SpikeFailedResultEntity;
import com.case_api.repository.SpikeFailedResultRepository;
import com.case_api.repository.SpikeRepository;
import com.case_api.repository.SpikeStatus;
import com.case_api.solvedcase.SolvedCaseEntity;
import com.case_api.solvedcase.SolvedCaseRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RankPacketBuilderTest {

	private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

	/** Ban substrings from design 03-07 / AC2 (packet-bound id lines only). */
	private static final List<String> BAN_SUBSTRINGS = List.of("ICING", "ICE", "RUST", "COLD", "HOT");

	/** Packet lines that carry WO / station / rack / fixture / cite ids (not allowlist or root_cause). */
	private static final Pattern PACKET_BOUND_ID_LINE = Pattern.compile(
			"^(- WO:|- Stations in fails:|- Racks include:|- Fixtures include:|- rack/fixture:|Doc \\d+:).*");

	@Mock
	private SpikeRepository spikeRepository;

	@Mock
	private SpikeFailedResultRepository spikeFailedResultRepository;

	@Mock
	private SolvedCaseRepository solvedCaseRepository;

	@Mock
	private LabMesStandInReader labMesStandInReader;

	private RankPacketBuilder packetBuilder;

	@BeforeEach
	void setUp() {
		packetBuilder = new RankPacketBuilder(
				spikeRepository, spikeFailedResultRepository, solvedCaseRepository, labMesStandInReader);
	}

	/** AC1: 4a section order, RH shape, store facts — not the golden lab packet file. */
	@Test
	void build_whenOpenSpikeWithFailsAndCites_returns4aSectionsThroughTask() {
		SpikeEntity spike = openSpike(
				42L,
				"BCM",
				"GM-BCM-01",
				List.of("WO-BCM-20261124"),
				"90 failed EOL test results: switch-open, switch-close",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(42L)).thenReturn(Optional.of(spike));

		Instant failMorning = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		Instant failAfternoon = LocalDateTime.of(2026, 11, 24, 14, 0, 0).atZone(TORONTO).toInstant();
		SpikeFailedResultEntity fail1 = fail(42L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
				Map.of("switch-open", "0010"), failMorning);
		SpikeFailedResultEntity fail2 = fail(42L, 2L, "BCM-EOL-2", "BCM-EOL-RACK-2", "BCM-EOL-FIX-2",
				Map.of("switch-close", "0001"), failAfternoon);
		SpikeFailedResultEntity fail3 = fail(42L, 3L, "BCM-EOL-3", "BCM-EOL-RACK-3", "BCM-EOL-FIX-3",
				Map.of("switch-open", "0010"), failAfternoon);
		when(spikeFailedResultRepository.findBySpikeId(42L)).thenReturn(List.of(fail1, fail2, fail3));
		SolvedCaseEntity icingCite = solvedCase(
				101L, "GM-BCM-01", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
				"switch-open", "probe / pin icing", "Replace the fixture probe",
				LocalDateTime.of(2026, 6, 1, 16, 5, 0));
		SolvedCaseEntity rustCite = solvedCase(
				202L, "GM-BCM-01", "BCM-EOL-RACK-4", "BCM-EOL-FIX-4",
				"switch-tilt", "pin head rusting", "Replace the probe",
				LocalDateTime.of(2026, 6, 5, 16, 5, 0));
		when(solvedCaseRepository.findByFilters(
				isNull(), isNull(), isNull(), eq("GM-BCM-01"), isNull(), isNull(), isNull(), isNull()))
				.thenReturn(List.of(rustCite, icingCite));

		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		Instant rh10 = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		Instant rh12 = LocalDateTime.of(2026, 11, 24, 12, 0, 0).atZone(TORONTO).toInstant();
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of(
						new LabHumidityReading(1L, 1, 82, rh10),
						new LabHumidityReading(2L, 1, 78, rh12)));

		RankPacketBuildResult result = packetBuilder.build(42L);

		assertTrue(result.usableSolvedCaseCites());
		assertEquals(Set.of(101L, 202L), result.packetEvidenceIds());
		String packet = result.packet();
		assertTrue(packet.startsWith("You are a plant helper for C.A.S.E."));
		assertTrue(packet.contains("## Open spike (status=open — no solved conclusion on this day)"));
		assertTrue(packet.contains("- WO: WO-BCM-20261124"));
		assertTrue(packet.contains("- Stations in fails: BCM-EOL-1, BCM-EOL-2, BCM-EOL-3"));
		assertTrue(packet.contains("- Racks include: BCM-EOL-RACK-1, BCM-EOL-RACK-2, BCM-EOL-RACK-3"));
		assertTrue(packet.contains("- Fixtures include: BCM-EOL-FIX-1, BCM-EOL-FIX-2, BCM-EOL-FIX-3"));
		assertTrue(packet.contains("- Phenomena mix: switch-open, switch-close"));
		assertTrue(packet.indexOf("- Stations in fails:") < packet.indexOf("- Racks include:"));
		assertTrue(packet.indexOf("- Racks include:") < packet.indexOf("- Fixtures include:"));
		assertTrue(packet.indexOf("## Open spike") < packet.indexOf("## Work Center humidity"));
		assertTrue(packet.indexOf("## Work Center humidity") < packet.indexOf("## Candidate causes"));
		assertTrue(packet.indexOf("## Candidate causes")
				< packet.indexOf("## Lookup — fixed solved_case cites"));
		assertTrue(packet.indexOf("## Lookup — fixed solved_case cites") < packet.indexOf("## Task"));
		assertTrue(packet.contains("## Work Center humidity (AEL-02) on 2026-11-24"));
		assertTrue(packet.contains("- 10:00 RH=82"));
		assertTrue(packet.contains("- 12:00 RH=78"));
		assertFalse(packet.contains("(heavy)"));
		assertTrue(packet.contains("## Candidate causes (rank these; do not add new names)"));
		assertTrue(packet.contains("## Task"));
		assertTrue(packet.contains("Rank the candidate causes for open spike WO-BCM-20261124."));
		assertFalse(packet.contains("{wo}"));
		assertFalse(packet.contains("0010"));

		// Store path — not Slice A golden lab packet.
		verify(spikeRepository).findById(42L);
		verify(spikeFailedResultRepository).findBySpikeId(42L);
		assertFalse(packet.contains("lab/4a-icing-20261124-packet.txt"));
		assertFalse(packet.contains("WO-ICING-"));

		ArgumentCaptor<Instant> fromCap = ArgumentCaptor.forClass(Instant.class);
		ArgumentCaptor<Instant> toCap = ArgumentCaptor.forClass(Instant.class);
		verify(labMesStandInReader).findHumidity(
				eq(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID), fromCap.capture(), toCap.capture());
		assertEquals(failMorning.minus(Duration.ofHours(4)), fromCap.getValue());
		assertEquals(failAfternoon.plus(Duration.ofHours(4)).plusMillis(1), toCap.getValue());
	}

	/**
	 * AC2: scrubbed store ids → no ban in id fields; allowlist / root_cause may keep plant cause names.
	 * Dirty store ids are not scrubbed on E2 (tech-debt 08); this check gates the scrubbed-fixture path.
	 */
	@Test
	void build_whenScrubbedFixtures_packetBoundIdLinesHaveNoBanSubstrings() {
		SpikeEntity spike = openSpike(
				42L,
				"BCM",
				"GM-BCM-01",
				List.of("WO-BCM-20261124"),
				"pack day open spike",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(42L)).thenReturn(Optional.of(spike));
		Instant failAt = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		when(spikeFailedResultRepository.findBySpikeId(42L)).thenReturn(List.of(
				fail(42L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						Map.of("switch-open", "0010"), failAt)));
		when(solvedCaseRepository.findByFilters(
				isNull(), isNull(), isNull(), eq("GM-BCM-01"), isNull(), isNull(), isNull(), isNull()))
				.thenReturn(List.of(solvedCase(
						101L, "GM-BCM-01", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						"switch-open", "probe / pin icing", "Replace the fixture probe",
						LocalDateTime.of(2026, 6, 1, 16, 5, 0))));
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of());

		String packet = packetBuilder.build(42L).packet();

		assertTrue(packet.contains("1) probe / pin icing"));
		assertTrue(packet.contains("2) pin head rusting"));
		assertTrue(packet.contains("- root_cause: probe / pin icing"));
		assertNoBanInPacketBoundIdLines(packet);
		assertTrue(
				packetBoundIdLines(packet).stream()
						.noneMatch(line -> line.contains("icing") || line.contains("rusting")),
				"packet-bound id lines must not carry cause words from allowlist / root_cause");
	}

	/**
	 * AC2 companion: dirty store ids copy into the packet (E2 does not scrub). Proves scan would catch them.
	 */
	@Test
	void build_whenStoreIdsContainBanWords_packetBoundIdLinesCarryThem() {
		SpikeEntity spike = openSpike(
				42L,
				"BCM",
				"GM-BCM-01",
				List.of("WO-ICING-20261124"),
				"dirty id probe",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(42L)).thenReturn(Optional.of(spike));
		Instant failAt = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		when(spikeFailedResultRepository.findBySpikeId(42L)).thenReturn(List.of(
				fail(42L, 1L, "EOL-COLD-1", "EOL-COLD-1-RACK", "EOL-COLD-1-FIX",
						Map.of("switch-open", "0010"), failAt)));
		when(solvedCaseRepository.findByFilters(
				isNull(), isNull(), isNull(), eq("GM-BCM-01"), isNull(), isNull(), isNull(), isNull()))
				.thenReturn(List.of(solvedCase(
						101L, "GM-BCM-01", "EOL-HOT-1-RACK", "FIXTURE-HOT-RUST-01",
						"switch-open", "probe / pin icing", "Replace the fixture probe",
						LocalDateTime.of(2026, 6, 1, 16, 5, 0))));
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of());

		String packet = packetBuilder.build(42L).packet();

		assertTrue(packet.contains("- WO: WO-ICING-20261124"));
		assertTrue(packet.contains("- Stations in fails: EOL-COLD-1"));
		assertTrue(packet.contains("- rack/fixture: EOL-HOT-1-RACK / FIXTURE-HOT-RUST-01"));
		assertTrue(
				packetBoundIdLines(packet).stream()
						.anyMatch(line -> line.toUpperCase(Locale.ROOT).contains("COLD")),
				"dirty store ids must appear in packet-bound id lines until tech-debt 08 scrub");
	}

	/** AC5: cite headers use real solved_case.id as Doc <id>:; no SC-ICE- / SC-RUST- labels. */
	@Test
	void build_whenCiteRowsExist_headersUseRealDocIds() {
		SpikeEntity spike = openSpike(
				42L,
				"BCM",
				"GM-BCM-01",
				List.of("WO-BCM-20261124"),
				"cite header check",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(42L)).thenReturn(Optional.of(spike));
		Instant failAt = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		when(spikeFailedResultRepository.findBySpikeId(42L)).thenReturn(List.of(
				fail(42L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						Map.of("switch-open", "0010"), failAt)));
		when(solvedCaseRepository.findByFilters(
				isNull(), isNull(), isNull(), eq("GM-BCM-01"), isNull(), isNull(), isNull(), isNull()))
				.thenReturn(List.of(
						solvedCase(
								101L, "GM-BCM-01", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
								"switch-open", "probe / pin icing", "Replace the fixture probe",
								LocalDateTime.of(2026, 6, 1, 16, 5, 0)),
						solvedCase(
								202L, "GM-BCM-01", "BCM-EOL-RACK-4", "BCM-EOL-FIX-4",
								"switch-tilt", "pin head rusting", "Replace the probe",
								LocalDateTime.of(2026, 6, 5, 16, 5, 0))));
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of());

		RankPacketBuildResult result = packetBuilder.build(42L);
		String packet = result.packet();

		assertTrue(packet.contains("Doc 101:"));
		assertTrue(packet.contains("Doc 202:"));
		assertTrue(packet.indexOf("Doc 101:") < packet.indexOf("Doc 202:"));
		assertEquals(Set.of(101L, 202L), result.packetEvidenceIds());
		assertFalse(packet.contains("SC-ICE-"));
		assertFalse(packet.contains("SC-RUST-"));
		assertFalse(packet.contains("Doc SC-"));
	}

	/** Empty cites → lookup heading only; usableSolvedCaseCites false. */
	@Test
	void build_whenNoCiteRows_usableSolvedCaseCitesFalseAndLookupHeadingOnly() {
		SpikeEntity spike = openSpike(50L, "BCM", "GM-BCM-01", List.of("WO-BCM-20261124"), "desc",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(50L)).thenReturn(Optional.of(spike));
		Instant failAt = LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant();
		when(spikeFailedResultRepository.findBySpikeId(50L))
				.thenReturn(List.of(fail(50L, 1L, "BCM-EOL-1", null, "BCM-EOL-FIX-1",
						Map.of("switch-open", "1"), failAt)));
		when(solvedCaseRepository.findByFilters(
				isNull(), isNull(), isNull(), eq("GM-BCM-01"), isNull(), isNull(), isNull(), isNull()))
				.thenReturn(List.of());
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of());

		RankPacketBuildResult result = packetBuilder.build(50L);

		assertFalse(result.usableSolvedCaseCites());
		assertTrue(result.packetEvidenceIds().isEmpty());
		assertTrue(result.packet().contains("- Racks include: \n"));
		assertTrue(result.packet().contains("## Lookup — fixed solved_case cites"));
		assertFalse(result.packet().contains("Doc "));
	}

	/** Design build sequence 1: null spikeId refuses; no packet returned. */
	@Test
	void build_whenSpikeIdNull_throwsAndNamesRequired() {
		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		IllegalArgumentException ex = assertThrows(
				IllegalArgumentException.class,
				() -> held.set(packetBuilder.build(null)));
		assertTrue(ex.getMessage().contains("spikeId is required"));
		assertNull(held.get());
	}

	/** Design build sequence 2: missing spike refuses; no packet returned. */
	@Test
	void build_whenSpikeMissing_throwsAndNamesNotFound() {
		when(spikeRepository.findById(99L)).thenReturn(Optional.empty());

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		SpikeNotFoundException ex = assertThrows(
				SpikeNotFoundException.class,
				() -> held.set(packetBuilder.build(99L)));
		assertTrue(ex.getMessage().contains("spike not found"));
		assertNull(held.get());
	}

	/** AC3: non-open spike refuses; message names not open; no packet returned. */
	@Test
	void build_whenSpikeNotOpen_throwsAndNamesNotOpen() {
		SpikeEntity spike = openSpike(7L, "BCM", "GM-BCM-01", List.of("WO-BCM-20260601"), "desc",
				LocalDateTime.of(2026, 6, 1, 12, 0, 0));
		spike.setStatus(SpikeStatus.SOLVED);
		when(spikeRepository.findById(7L)).thenReturn(Optional.of(spike));

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		SpikeNotOpenException ex = assertThrows(
				SpikeNotOpenException.class,
				() -> held.set(packetBuilder.build(7L)));
		assertTrue(ex.getMessage().contains("not open"));
		assertNull(held.get());
	}

	/** Empty fails → NoFailedManufacturingResult (rank service maps to skipped). */
	@Test
	void build_whenFailsEmpty_throwsNoFailedManufacturingResult() {
		SpikeEntity spike = openSpike(8L, "BCM", "GM-BCM-01", List.of("WO-BCM-20261124"), "desc",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(8L)).thenReturn(Optional.of(spike));
		when(spikeFailedResultRepository.findBySpikeId(8L)).thenReturn(List.of());

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		NoFailedManufacturingResult ex = assertThrows(
				NoFailedManufacturingResult.class,
				() -> held.set(packetBuilder.build(8L)));
		assertTrue(ex.getMessage().contains("no failed results"));
		assertNull(held.get());
	}

	/** Blank working orders refuse before packet compose. */
	@Test
	void build_whenWorkingOrdersEmpty_throws() {
		SpikeEntity spike = openSpike(9L, "BCM", "GM-BCM-01", List.of(), "desc",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(9L)).thenReturn(Optional.of(spike));
		when(spikeFailedResultRepository.findBySpikeId(9L))
				.thenReturn(List.of(fail(9L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						Map.of("switch-open", "1"),
						LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant())));

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		SpikeWorkingOrdersEmptyException ex = assertThrows(
				SpikeWorkingOrdersEmptyException.class,
				() -> held.set(packetBuilder.build(9L)));
		assertTrue(ex.getMessage().contains("working_orders"));
		assertNull(held.get());
	}

	/** AC9: blank product code refuses before cite gather; no packet returned. */
	@Test
	void build_whenProductCodeBlank_throwsSpikeProductCodeBlankException() {
		SpikeEntity spike = openSpike(10L, "BCM", "  ", List.of("WO-BCM-20261124"), "desc",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(10L)).thenReturn(Optional.of(spike));
		when(spikeFailedResultRepository.findBySpikeId(10L))
				.thenReturn(List.of(fail(10L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						Map.of("switch-open", "1"),
						LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant())));
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.of("AEL-02"));
		when(labMesStandInReader.findHumidity(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(List.of());

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		assertThrows(
				SpikeProductCodeBlankException.class,
				() -> held.set(packetBuilder.build(10L)));
		assertNull(held.get());
	}

	/** AC10: humidity sensor without work_center_id refuses; no packet returned. */
	@Test
	void build_whenHumidityWorkCenterMissing_throwsHumidityWorkCenterMissingException() {
		SpikeEntity spike = openSpike(11L, "BCM", "GM-BCM-01", List.of("WO-BCM-20261124"), "desc",
				LocalDateTime.of(2026, 11, 24, 17, 5, 0));
		when(spikeRepository.findById(11L)).thenReturn(Optional.of(spike));
		when(spikeFailedResultRepository.findBySpikeId(11L))
				.thenReturn(List.of(fail(11L, 1L, "BCM-EOL-1", "BCM-EOL-RACK-1", "BCM-EOL-FIX-1",
						Map.of("switch-open", "1"),
						LocalDateTime.of(2026, 11, 24, 10, 0, 0).atZone(TORONTO).toInstant())));
		when(labMesStandInReader.findWorkCenterId(LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID))
				.thenReturn(Optional.empty());

		AtomicReference<RankPacketBuildResult> held = new AtomicReference<>();
		assertThrows(
				HumidityWorkCenterMissingException.class,
				() -> held.set(packetBuilder.build(11L)));
		assertNull(held.get());
	}

	/** firstWo keeps the first working-order element. */
	@Test
	void firstWo_whenMultipleOrders_returnsFirstElement() {
		assertEquals("WO-A", RankPacketBuilder.firstWo(List.of("WO-A", "WO-B")));
	}

	private static List<String> packetBoundIdLines(String packet) {
		return Arrays.stream(packet.split("\n"))
				.filter(line -> PACKET_BOUND_ID_LINE.matcher(line).matches())
				.toList();
	}

	private static void assertNoBanInPacketBoundIdLines(String packet) {
		for (String line : packetBoundIdLines(packet)) {
			String upper = line.toUpperCase(Locale.ROOT);
			for (String ban : BAN_SUBSTRINGS) {
				assertFalse(
						upper.contains(ban),
						() -> "ban substring " + ban + " in packet-bound id line: " + line);
			}
		}
	}

	private static SpikeEntity openSpike(
			long id,
			String productName,
			String productCode,
			List<String> workingOrders,
			String description,
			LocalDateTime torontoWall) {
		SpikeEntity spike = new SpikeEntity();
		spike.setId(id);
		spike.setProductName(productName);
		spike.setProductCode(productCode);
		spike.setWorkingOrders(workingOrders);
		spike.setDescription(description);
		spike.setStatus(SpikeStatus.OPEN);
		spike.setCreatedAt(torontoWall.atZone(TORONTO).toInstant());
		return spike;
	}

	private static SpikeFailedResultEntity fail(
			long spikeId,
			long id,
			String stationId,
			String rackId,
			String fixtureId,
			Object failedTestItems,
			Instant createdAt) {
		SpikeFailedResultEntity row = new SpikeFailedResultEntity();
		row.setSpikeId(spikeId);
		row.setId(id);
		row.setStationId(stationId);
		row.setRackId(rackId);
		row.setFixtureId(fixtureId);
		row.setFailedTestItems(failedTestItems);
		row.setCreatedAt(createdAt);
		return row;
	}

	private static SolvedCaseEntity solvedCase(
			long id,
			String productCode,
			String rackId,
			String fixtureId,
			String phenomena,
			String rootCause,
			String fixedMeasures,
			LocalDateTime fixedAt) {
		SolvedCaseEntity row = new SolvedCaseEntity();
		row.setId(id);
		row.setProductCode(productCode);
		row.setRackId(rackId);
		row.setFixtureId(fixtureId);
		row.setPhenomena(phenomena);
		row.setRootCause(rootCause);
		row.setFixedMeasures(fixedMeasures);
		row.setFixedAt(fixedAt);
		return row;
	}
}
