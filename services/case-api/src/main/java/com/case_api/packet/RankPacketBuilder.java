package com.case_api.packet;

import com.case_api.lab.messtandin.LabHumidityReading;
import com.case_api.lab.messtandin.LabMesStandInReader;
import com.case_api.repository.SpikeEntity;
import com.case_api.repository.SpikeFailedResultEntity;
import com.case_api.repository.SpikeFailedResultRepository;
import com.case_api.repository.SpikeRepository;
import com.case_api.repository.SpikeStatus;
import com.case_api.solvedcase.SolvedCaseEntity;
import com.case_api.solvedcase.SolvedCaseRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Named gather + 4a section order.
 * preamble → open spike → humidity → candidates → cites → task.
 * Humidity via lab MES stand-in until mes-api client exists.
 */
@Service
public class RankPacketBuilder {

	static final ZoneId PACK_ZONE = ZoneId.of("America/Toronto");

	static final Duration PACK_MARGIN = Duration.ofHours(4);

	private static final DateTimeFormatter PACKET_CLOCK =
			DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(PACK_ZONE);

	private static final DateTimeFormatter PACKET_HM =
			DateTimeFormatter.ofPattern("HH:mm").withZone(PACK_ZONE);

	private static final String PREAMBLE_RESOURCE = "packet/preamble.txt";
	private static final String CANDIDATES_RESOURCE = "packet/candidates.txt";
	private static final String TASK_RESOURCE = "packet/task.txt";

	private final SpikeRepository spikeRepository;
	private final SpikeFailedResultRepository spikeFailedResultRepository;
	private final SolvedCaseRepository solvedCaseRepository;
	private final LabMesStandInReader labMesStandInReader;
	private final String preamble;
	private final String candidates;
	private final String taskTemplate;

	public RankPacketBuilder(
			SpikeRepository spikeRepository,
			SpikeFailedResultRepository spikeFailedResultRepository,
			SolvedCaseRepository solvedCaseRepository,
			LabMesStandInReader labMesStandInReader) {
		this.spikeRepository = spikeRepository;
		this.spikeFailedResultRepository = spikeFailedResultRepository;
		this.solvedCaseRepository = solvedCaseRepository;
		this.labMesStandInReader = labMesStandInReader;
		this.preamble = readClasspath(PREAMBLE_RESOURCE);
		this.candidates = readClasspath(CANDIDATES_RESOURCE);
		this.taskTemplate = readClasspath(TASK_RESOURCE);
	}

	/**
	 * Spike id in → 4a packet out. Gates: open status, non-empty fails, non-empty WO.
	 */
	public RankPacketBuildResult build(Long spikeId) {
		if (spikeId == null) {
			throw new IllegalArgumentException("spikeId is required");
		}
		SpikeEntity spike = spikeRepository.findById(spikeId)
				.orElseThrow(() -> new SpikeNotFoundException(spikeId));
		if (spike.getStatus() != SpikeStatus.OPEN) {
			throw new SpikeNotOpenException(spikeId);
		}
		List<SpikeFailedResultEntity> fails = spikeFailedResultRepository.findBySpikeId(spikeId);
		if (fails == null || fails.isEmpty()) {
			throw new NoFailedManufacturingResult(spikeId);
		}
		String wo = firstWo(spike.getWorkingOrders());

		FailTimeWindow window = failTimeWindow(fails);
		int humiditySensorId = LabMesStandInReader.LAB_HUMIDITY_SENSOR_ID;
		String workCenterId = labMesStandInReader.findWorkCenterId(humiditySensorId)
				.filter(id -> id != null && !id.isBlank())
				.orElseThrow(() -> new HumidityWorkCenterMissingException(humiditySensorId));
		List<LabHumidityReading> humidity = labMesStandInReader.findHumidity(
				humiditySensorId,
				window.fromInclusive(),
				window.toExclusive());

		List<SolvedCaseEntity> cites = loadCitesByProductCode(spike.getProductCode());
		boolean usableSolvedCaseCites = !cites.isEmpty();
		Set<Long> packetEvidenceIds = new LinkedHashSet<>();
		for (SolvedCaseEntity cite : cites) {
			if (cite.getId() != null) {
				packetEvidenceIds.add(cite.getId());
			}
		}

		String packet = preamble.trim()
				+ "\n\n"
				+ formatOpenSpike(spike, fails, wo)
				+ "\n"
				+ formatHumidity(workCenterId, packDay(window.minFailTime()), humidity)
				+ "\n"
				+ candidates.trim()
				+ "\n\n"
				+ formatCites(cites)
				+ "\n"
				+ formatTask(wo);
		return new RankPacketBuildResult(packet, usableSolvedCaseCites, packetEvidenceIds);
	}

	/**
	 * Thin gather: {@code product_code = spike.product_code}. No {@code root_cause} filter.
	 */
	List<SolvedCaseEntity> loadCitesByProductCode(String productCode) {
		if (productCode == null || productCode.isBlank()) {
			throw new SpikeProductCodeBlankException();
		}
		List<SolvedCaseEntity> rows = new ArrayList<>(solvedCaseRepository.findByFilters(
				null, null, null, productCode, null, null, null, null));
		rows.sort(Comparator
				.comparing(SolvedCaseEntity::getFixedAt, Comparator.nullsLast(Comparator.naturalOrder()))
				.thenComparing(SolvedCaseEntity::getId, Comparator.nullsLast(Comparator.naturalOrder())));
		return rows;
	}

	/**
	 * Lookup section. Cite labels = real {@code solved_case.id}. Empty list → heading only.
	 */
	String formatCites(List<SolvedCaseEntity> cites) {
		StringBuilder sb = new StringBuilder();
		sb.append("## Lookup — fixed solved_case cites\n\n");
		if (cites == null || cites.isEmpty()) {
			return sb.toString();
		}
		for (SolvedCaseEntity cite : cites) {
			sb.append("Doc ").append(cite.getId()).append(":\n");
			sb.append("- fixed_at: ").append(nullToEmpty(cite.getFixedAt())).append('\n');
			sb.append("- rack/fixture: ")
					.append(nullToEmpty(cite.getRackId()))
					.append(" / ")
					.append(nullToEmpty(cite.getFixtureId()))
					.append('\n');
			sb.append("- phenomena: ").append(nullToEmpty(cite.getPhenomena())).append('\n');
			sb.append("- root_cause: ").append(nullToEmpty(cite.getRootCause())).append('\n');
			sb.append("- fixed_measures: ").append(nullToEmpty(cite.getFixedMeasures())).append('\n');
			sb.append('\n');
		}
		return sb.toString();
	}

	String formatOpenSpike(
			SpikeEntity spike,
			List<SpikeFailedResultEntity> fails,
			String wo) {
		Set<String> stations = new LinkedHashSet<>();
		Set<String> racks = new LinkedHashSet<>();
		Set<String> fixtures = new LinkedHashSet<>();
		Set<String> phenomena = new LinkedHashSet<>();
		for (SpikeFailedResultEntity fail : fails) {
			if (fail.getStationId() != null && !fail.getStationId().isBlank()) {
				stations.add(fail.getStationId());
			}
			if (fail.getRackId() != null && !fail.getRackId().isBlank()) {
				racks.add(fail.getRackId());
			}
			if (fail.getFixtureId() != null && !fail.getFixtureId().isBlank()) {
				fixtures.add(fail.getFixtureId());
			}
			collectPairKeys(fail.getFailedTestItems(), phenomena);
		}

		StringBuilder sb = new StringBuilder();
		sb.append("## Open spike (status=")
				.append(spike.getStatus().getValue())
				.append(" — no solved conclusion on this day)\n\n");
		sb.append("- WO: ").append(wo).append('\n');
		sb.append("- Product: ")
				.append(spike.getProductName())
				.append(" / ")
				.append(spike.getProductCode())
				.append('\n');
		sb.append("- Spike created_at: ").append(formatPacketClock(spike.getCreatedAt())).append('\n');
		sb.append("- Description: ").append(spike.getDescription()).append('\n');
		sb.append("- Stations in fails: ").append(join(stations)).append('\n');
		sb.append("- Racks include: ").append(join(racks)).append('\n');
		sb.append("- Fixtures include: ").append(join(fixtures)).append('\n');
		sb.append("- Phenomena mix: ").append(join(phenomena)).append('\n');
		return sb.toString();
	}

	/**
	 * Humidity section. Empty window → heading only (no invented RH). No {@code (heavy)} tag.
	 */
	String formatHumidity(String workCenterId, LocalDate headingDay, List<LabHumidityReading> readings) {
		StringBuilder sb = new StringBuilder();
		sb.append("## Work Center humidity (")
				.append(workCenterId)
				.append(") on ")
				.append(headingDay)
				.append("\n\n");
		if (readings != null) {
			for (LabHumidityReading reading : readings) {
				sb.append("- ")
						.append(PACKET_HM.format(reading.recordedOn()))
						.append(" RH=")
						.append(reading.humidityPercent())
						.append('\n');
			}
		}
		return sb.toString();
	}

	String formatTask(String wo) {
		return taskTemplate.replace("{wo}", wo).trim() + "\n";
	}

	static FailTimeWindow failTimeWindow(List<SpikeFailedResultEntity> fails) {
		Instant min = null;
		Instant max = null;
		for (SpikeFailedResultEntity fail : fails) {
			Instant t = fail.getCreatedAt();
			if (t == null) {
				continue;
			}
			if (min == null || t.isBefore(min)) {
				min = t;
			}
			if (max == null || t.isAfter(max)) {
				max = t;
			}
		}
		if (min == null || max == null) {
			throw new IllegalArgumentException("failed results have no created_at for humidity window");
		}
		Instant fromInclusive = min.minus(PACK_MARGIN);
		Instant toExclusive = max.plus(PACK_MARGIN).plusMillis(1);
		return new FailTimeWindow(min, fromInclusive, toExclusive);
	}

	static String firstWo(List<String> workingOrders) {
		if (workingOrders == null || workingOrders.isEmpty()) {
			throw new SpikeWorkingOrdersEmptyException();
		}
		String wo = workingOrders.getFirst();
		if (wo == null || wo.isBlank()) {
			throw new SpikeWorkingOrdersEmptyException();
		}
		return wo;
	}

	static String formatPacketClock(Instant instant) {
		return PACKET_CLOCK.format(instant);
	}

	static LocalDate packDay(Instant instant) {
		return instant.atZone(PACK_ZONE).toLocalDate();
	}

	/** Same pair-key rule as {@code SpikeStoreWriter}: map keys are failed test item names. */
	static void collectPairKeys(Object failedTestItems, Set<String> keys) {
		if (failedTestItems instanceof Map<?, ?> map) {
			for (Object key : map.keySet()) {
				if (key != null) {
					keys.add(String.valueOf(key));
				}
			}
		}
	}

	private static String join(Set<String> values) {
		return values.stream().collect(Collectors.joining(", "));
	}

	private static String nullToEmpty(Object value) {
		return value == null ? "" : String.valueOf(value);
	}

	private static String readClasspath(String location) {
		ClassPathResource resource = new ClassPathResource(location);
		if (!resource.exists()) {
			throw new IllegalStateException("Classpath snippet not found: " + location);
		}
		try (InputStream in = resource.getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new IllegalStateException("Failed to read classpath snippet: " + location, ex);
		}
	}

	record FailTimeWindow(Instant minFailTime, Instant fromInclusive, Instant toExclusive) {
		FailTimeWindow {
			Objects.requireNonNull(minFailTime, "minFailTime");
			Objects.requireNonNull(fromInclusive, "fromInclusive");
			Objects.requireNonNull(toExclusive, "toExclusive");
		}
	}
}
