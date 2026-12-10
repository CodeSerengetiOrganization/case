-- Issue 03 / eng E0: Open spikes — Nov icing (11-24) + rusting (11-25).
-- Design: case-docs/.../design/03-06-mock-open-spikes-icing-rusting-new-dates-design.md
-- Naming: case-docs/.../design/03-07-eng-packet-bound-seed-naming.md
-- History reshape (status, icing 3/station, spike_id links) already in V4–V6.
-- Pack A open 11-26 already in V7. This file only adds the two Nov open copies.
-- No solved_case on 11-24 / 11-25. Open icing = one score spike (90 fails).

-- ---------------------------------------------------------------------------
-- 1) Open icing 2026-11-24 — copy V5 06-01 recipe (humidity + MES + one open spike + fails)
-- ---------------------------------------------------------------------------

DELETE FROM line_humidity_log
WHERE humidity_sensor_id = 1
  AND recorded_on >= '2026-11-24 00:00:00.000'
  AND recorded_on <  '2026-11-25 00:00:00.000';

INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on)
SELECT
  h.humidity_sensor_id,
  h.humidity,
  TIMESTAMPADD(DAY, DATEDIFF('2026-11-24', '2026-06-01'), h.recorded_on)
FROM line_humidity_log h
WHERE h.recorded_on >= '2026-06-01 00:00:00.000'
  AND h.recorded_on <  '2026-06-02 00:00:00.000';

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
SELECT
  (20261124 * 100000) + (m.id - (20260601 * 100000)),
  CONCAT('SN-BCM-', (20261124 * 100000) + (m.id - (20260601 * 100000))),
  m.product_type,
  'WO-BCM-20261124',
  m.op_code,
  m.station_id,
  m.rack_id,
  m.fixture_id,
  m.nest_number,
  m.overall_result,
  m.cycle_time_seconds,
  m.sw_version,
  m.hw_revision,
  m.failed_test_items,
  m.error_code,
  m.operator_id,
  m.shift_code,
  TIMESTAMPADD(DAY, DATEDIFF('2026-11-24', '2026-06-01'), m.created_at)
FROM mes_result_mock m
WHERE m.created_at >= '2026-06-01 00:00:00.000'
  AND m.created_at <  '2026-06-02 00:00:00.000'
  AND m.mo_id = 'WO-BCM-20260601';

INSERT INTO spike (
  product_name,
  product_code,
  working_orders,
  description,
  failed_test_items_abnormal,
  status,
  created_at
)
VALUES (
  'BCM',
  'GM-BCM-01',
  JSON_ARRAY('WO-BCM-20261124'),
  '90 failed EOL test results: switch-open, switch-close',
  0,
  'open',
  '2026-11-24 17:05:00.000'
);

INSERT INTO spike_failed_result (
  spike_id,
  id,
  serial_number,
  product_type,
  mo_id,
  op_code,
  station_id,
  rack_id,
  fixture_id,
  nest_number,
  overall_result,
  cycle_time_seconds,
  sw_version,
  hw_revision,
  failed_test_items,
  error_code,
  operator_id,
  shift_code,
  created_at
)
SELECT
  s.id,
  m.id,
  m.serial_number,
  m.product_type,
  m.mo_id,
  m.op_code,
  m.station_id,
  m.rack_id,
  m.fixture_id,
  m.nest_number,
  m.overall_result,
  m.cycle_time_seconds,
  m.sw_version,
  m.hw_revision,
  m.failed_test_items,
  m.error_code,
  m.operator_id,
  m.shift_code,
  m.created_at
FROM mes_result_mock m
INNER JOIN spike s
  ON s.product_code = 'GM-BCM-01'
 AND s.created_at = '2026-11-24 17:05:00.000'
 AND s.status = 'open'
WHERE m.overall_result = 'FAIL'
  AND m.mo_id = 'WO-BCM-20261124'
  AND m.created_at >= '2026-11-24 00:00:00.000'
  AND m.created_at <  '2026-11-25 00:00:00.000';

-- ---------------------------------------------------------------------------
-- 2) Open rusting 2026-11-25 — copy V6 06-05 event day only (no clean +1/+2, no solved_case)
-- ---------------------------------------------------------------------------

INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on)
SELECT
  h.humidity_sensor_id,
  h.humidity,
  TIMESTAMPADD(DAY, DATEDIFF('2026-11-25', '2026-06-05'), h.recorded_on)
FROM line_humidity_log h
WHERE h.recorded_on >= '2026-06-05 00:00:00.000'
  AND h.recorded_on <  '2026-06-06 00:00:00.000';

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
SELECT
  (20261125 * 100000) + (m.id - (20260605 * 100000)),
  CONCAT('SN-BCM-', (20261125 * 100000) + (m.id - (20260605 * 100000))),
  m.product_type,
  'WO-BCM-20261125',
  m.op_code,
  m.station_id,
  m.rack_id,
  m.fixture_id,
  m.nest_number,
  m.overall_result,
  m.cycle_time_seconds,
  m.sw_version,
  m.hw_revision,
  m.failed_test_items,
  m.error_code,
  m.operator_id,
  m.shift_code,
  TIMESTAMPADD(DAY, DATEDIFF('2026-11-25', '2026-06-05'), m.created_at)
FROM mes_result_mock m
WHERE m.created_at >= '2026-06-05 00:00:00.000'
  AND m.created_at <  '2026-06-06 00:00:00.000'
  AND m.mo_id = 'WO-BCM-20260605';

INSERT INTO spike (
  product_name,
  product_code,
  working_orders,
  description,
  failed_test_items_abnormal,
  status,
  created_at
)
VALUES (
  'BCM',
  'GM-BCM-01',
  JSON_ARRAY('WO-BCM-20261125'),
  '16 failed EOL test results: switch-tilt',
  0,
  'open',
  '2026-11-25 16:05:00.000'
);

INSERT INTO spike_failed_result (
  spike_id,
  id,
  serial_number,
  product_type,
  mo_id,
  op_code,
  station_id,
  rack_id,
  fixture_id,
  nest_number,
  overall_result,
  cycle_time_seconds,
  sw_version,
  hw_revision,
  failed_test_items,
  error_code,
  operator_id,
  shift_code,
  created_at
)
SELECT
  s.id,
  m.id,
  m.serial_number,
  m.product_type,
  m.mo_id,
  m.op_code,
  m.station_id,
  m.rack_id,
  m.fixture_id,
  m.nest_number,
  m.overall_result,
  m.cycle_time_seconds,
  m.sw_version,
  m.hw_revision,
  m.failed_test_items,
  m.error_code,
  m.operator_id,
  m.shift_code,
  m.created_at
FROM mes_result_mock m
INNER JOIN spike s
  ON s.product_code = 'GM-BCM-01'
 AND s.created_at = '2026-11-25 16:05:00.000'
 AND s.status = 'open'
WHERE m.overall_result = 'FAIL'
  AND m.mo_id = 'WO-BCM-20261125'
  AND m.created_at >= '2026-11-25 00:00:00.000'
  AND m.created_at <  '2026-11-26 00:00:00.000';
