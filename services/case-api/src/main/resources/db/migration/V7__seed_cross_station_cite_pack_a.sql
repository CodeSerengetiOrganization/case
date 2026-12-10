-- Issue 03 / eng E0: Cross-station cite (Pack A) — open spike on virgin equipment.
-- Design: case-docs/.../design/03-05-mock-cross-station-cite-cold11-design.md
-- Naming: case-docs/.../design/03-07-eng-packet-bound-seed-naming.md
-- Depends on V5 (mes_result_mock + icing cites). Ids: day_num * 100000 + offset.
-- day_num = 20261126. No solved_case for BCM-EOL-RACK-11 / BCM-EOL-FIX-11.
-- Eng: status = open; WO-BCM-20261126 (proto V7/V8 rename folded here).
--
-- Boundary (lab stand-in):
--   MES: line_humidity_log (sensor id=1), mes_result_mock
--   CASE: spike, spike_failed_result
--   CASE skip: solved_case
-- One station + one nest. Fail 5+10 switch-open. 60 DUT/hour on active hours.

-- ---------------------------------------------------------------------------
-- Event definition
-- ---------------------------------------------------------------------------

DROP TEMPORARY TABLE IF EXISTS tmp_xstation_event;
CREATE TEMPORARY TABLE tmp_xstation_event (
  day_num      INT          NOT NULL,
  day_date     DATE         NOT NULL,
  wo           VARCHAR(32)  NOT NULL,
  station_id   VARCHAR(128) NOT NULL,
  rack_id      VARCHAR(128) NOT NULL,
  fixture_id   VARCHAR(128) NOT NULL,
  nest_number  INT          NOT NULL,
  op_code      VARCHAR(64)  NOT NULL,
  PRIMARY KEY (day_num)
);

INSERT INTO tmp_xstation_event (
  day_num, day_date, wo, station_id, rack_id, fixture_id, nest_number, op_code
) VALUES
  (
    20261126,
    '2026-11-26',
    'WO-BCM-20261126',
    'BCM-EOL-11',
    'BCM-EOL-RACK-11',
    'BCM-EOL-FIX-11',
    1,
    'EOL_TEST'
  );

DROP TEMPORARY TABLE IF EXISTS tmp_xstation_hour;
CREATE TEMPORARY TABLE tmp_xstation_hour (
  hour_ord     INT         NOT NULL,
  hour_start   VARCHAR(12) NOT NULL,
  fail_count   INT         NOT NULL,
  pass_count   INT         NOT NULL,
  id_fail_off  INT         NOT NULL,
  id_pass_off  INT         NOT NULL,
  PRIMARY KEY (hour_ord)
);

INSERT INTO tmp_xstation_hour (
  hour_ord, hour_start, fail_count, pass_count, id_fail_off, id_pass_off
) VALUES
  (1, '10:00:00.000', 5, 55, 10000, 10500),
  (2, '11:00:00.000', 10, 50, 11000, 11500);

-- ---------------------------------------------------------------------------
-- 1) Humidity: 5 rows (heavy before / through fails)
-- ---------------------------------------------------------------------------

INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on)
SELECT 1, v.humidity, TIMESTAMP(CONCAT(e.day_date, ' ', v.clock_time))
FROM tmp_xstation_event e
CROSS JOIN (
  SELECT '08:00:00.000' AS clock_time, 50 AS humidity
  UNION ALL SELECT '10:00:00.000', 82
  UNION ALL SELECT '12:00:00.000', 80
  UNION ALL SELECT '14:00:00.000', 60
  UNION ALL SELECT '16:00:00.000', 52
) v;

-- ---------------------------------------------------------------------------
-- 2) One open spike (created_at after ramp)
-- ---------------------------------------------------------------------------

INSERT INTO spike (
  product_name,
  product_code,
  working_orders,
  description,
  failed_test_items_abnormal,
  status,
  created_at
)
SELECT
  'BCM',
  'GM-BCM-01',
  JSON_ARRAY(e.wo),
  '15 failed EOL test results: switch-open',
  0,
  'open',
  TIMESTAMP(CONCAT(e.day_date, ' 12:05:00.000'))
FROM tmp_xstation_event e;

DROP TEMPORARY TABLE IF EXISTS tmp_xstation_spike_map;
CREATE TEMPORARY TABLE tmp_xstation_spike_map AS
SELECT
  e.day_num,
  e.day_date,
  e.wo,
  s.id AS spike_id
FROM tmp_xstation_event e
INNER JOIN spike s
  ON s.product_code = 'GM-BCM-01'
 AND s.created_at = TIMESTAMP(CONCAT(e.day_date, ' 12:05:00.000'));

-- ---------------------------------------------------------------------------
-- 3) Quiet before 09:00–10:00: 60 PASS
-- ---------------------------------------------------------------------------

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 0 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 59
)
SELECT
  (e.day_num * 100000) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + seq.n),
  'BCM',
  e.wo,
  e.op_code,
  e.station_id,
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 09:00:00.000')))
FROM seq
CROSS JOIN tmp_xstation_event e;

-- ---------------------------------------------------------------------------
-- 4) Leading + ramp: FAIL (switch-open) + pass fill to 60
-- ---------------------------------------------------------------------------

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 10
)
SELECT
  (e.day_num * 100000) + h.id_fail_off + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + h.id_fail_off + seq.n),
  'BCM',
  e.wo,
  e.op_code,
  e.station_id,
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  'FAIL',
  45,
  NULL,
  NULL,
  JSON_OBJECT('switch-open', 'fail'),
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(
    SECOND,
    seq.n * CAST(3600 / (h.fail_count + 1) AS UNSIGNED),
    TIMESTAMP(CONCAT(e.day_date, ' ', h.hour_start))
  )
FROM seq
CROSS JOIN tmp_xstation_event e
CROSS JOIN tmp_xstation_hour h
WHERE seq.n <= h.fail_count;

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 55
)
SELECT
  (e.day_num * 100000) + h.id_pass_off + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + h.id_pass_off + seq.n),
  'BCM',
  e.wo,
  e.op_code,
  e.station_id,
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(
    SECOND,
    seq.n * CAST(3600 / (h.pass_count + 1) AS UNSIGNED),
    TIMESTAMP(CONCAT(e.day_date, ' ', h.hour_start))
  )
FROM seq
CROSS JOIN tmp_xstation_event e
CROSS JOIN tmp_xstation_hour h
WHERE seq.n <= h.pass_count;

-- ---------------------------------------------------------------------------
-- 5) Quiet after 12:00–13:00: 60 PASS
-- ---------------------------------------------------------------------------

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 0 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 59
)
SELECT
  (e.day_num * 100000) + 20000 + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 20000 + seq.n),
  'BCM',
  e.wo,
  e.op_code,
  e.station_id,
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 12:00:00.000')))
FROM seq
CROSS JOIN tmp_xstation_event e;

-- ---------------------------------------------------------------------------
-- 6) CASE: copy FAIL rows into spike_failed_result (no solved_case)
-- ---------------------------------------------------------------------------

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
  map.spike_id,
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
INNER JOIN tmp_xstation_spike_map map
  ON m.mo_id = map.wo
 AND m.created_at >= TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000'))
 AND m.created_at <  TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000')) + INTERVAL 1 DAY
WHERE m.overall_result = 'FAIL';

DROP TEMPORARY TABLE IF EXISTS tmp_xstation_spike_map;
DROP TEMPORARY TABLE IF EXISTS tmp_xstation_hour;
DROP TEMPORARY TABLE IF EXISTS tmp_xstation_event;
