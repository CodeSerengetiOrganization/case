-- Issue 03 / eng E0: Probe / pin icing mock — four June event days.
-- Design: case-docs/.../design/03-03-probe-pin-icing-mock-design.md
-- Naming: case-docs/.../design/03-07-eng-packet-bound-seed-naming.md
-- Days: 2026-06-01, 2026-06-11, 2026-06-21, 2026-06-29. Same clock each day.
-- Eng: 3 station spikes / day (status = solved). One fixture / station. No FIX-A/B.
-- Fail keys / phenomena: switch-open | switch-close. Fails follow humidity, not fixed_at.
-- fixed_at = event day 16:05:00 (datetime).
--
-- Boundary (lab stand-in):
--   MES stand-in: humidity_sensor, line_humidity_log, mes_result_mock
--   CASE: spike, spike_failed_result, solved_case

CREATE TABLE mes_result_mock (
  id                   BIGINT        NOT NULL,
  serial_number        VARCHAR(128)  NULL,
  product_type         VARCHAR(128)  NULL,
  mo_id                VARCHAR(128)  NULL,
  op_code              VARCHAR(64)   NULL,
  station_id           VARCHAR(128)  NOT NULL,
  rack_id              VARCHAR(128)  NOT NULL,
  fixture_id           VARCHAR(128)  NOT NULL,
  nest_number          INT           NOT NULL,
  overall_result       VARCHAR(32)   NOT NULL,
  cycle_time_seconds   INT           NULL,
  sw_version           VARCHAR(64)   NULL,
  hw_revision          VARCHAR(64)   NULL,
  failed_test_items    JSON          NULL,
  error_code           VARCHAR(128)  NULL,
  operator_id          VARCHAR(128)  NULL,
  shift_code           VARCHAR(64)   NULL,
  created_at           DATETIME(3)   NOT NULL,
  PRIMARY KEY (id),
  INDEX idx_mes_result_mock_station_time (station_id, created_at)
);

DROP TEMPORARY TABLE IF EXISTS tmp_icing_event;
CREATE TEMPORARY TABLE tmp_icing_event (
  day_num   INT          NOT NULL,
  day_date  DATE         NOT NULL,
  wo        VARCHAR(32)  NOT NULL,
  PRIMARY KEY (day_num)
);

INSERT INTO tmp_icing_event (day_num, day_date, wo) VALUES
  (20260601, '2026-06-01', 'WO-BCM-20260601'),
  (20260611, '2026-06-11', 'WO-BCM-20260611'),
  (20260621, '2026-06-21', 'WO-BCM-20260621'),
  (20260629, '2026-06-29', 'WO-BCM-20260629');

DROP TEMPORARY TABLE IF EXISTS tmp_icing_station;
CREATE TEMPORARY TABLE tmp_icing_station (
  ord         INT          NOT NULL,
  station_id  VARCHAR(128) NOT NULL,
  rack_id     VARCHAR(128) NOT NULL,
  fixture_id  VARCHAR(128) NOT NULL,
  nest_number INT          NOT NULL,
  PRIMARY KEY (station_id)
);

INSERT INTO tmp_icing_station (ord, station_id, rack_id, fixture_id, nest_number) VALUES
  (1, 'BCM-EOL-1', 'BCM-EOL-RACK-1', 'BCM-EOL-FIX-1', 1),
  (2, 'BCM-EOL-2', 'BCM-EOL-RACK-2', 'BCM-EOL-FIX-2', 1),
  (3, 'BCM-EOL-3', 'BCM-EOL-RACK-3', 'BCM-EOL-FIX-3', 1);

-- Humidity: seven RH samples per event day (sensor id = 1 from V3).
INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on)
SELECT 1, v.humidity, TIMESTAMP(CONCAT(e.day_date, ' ', v.clock_time))
FROM tmp_icing_event e
CROSS JOIN (
  SELECT '06:00:00.000' AS clock_time, 48 AS humidity
  UNION ALL SELECT '08:00:00.000', 54
  UNION ALL SELECT '10:00:00.000', 82
  UNION ALL SELECT '12:00:00.000', 78
  UNION ALL SELECT '14:00:00.000', 62
  UNION ALL SELECT '16:00:00.000', 50
  UNION ALL SELECT '18:00:00.000', 49
) v;

-- Eng: one spike per station per event day (30 fails / station).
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
  '30 failed EOL test results: switch-open, switch-close',
  0,
  'solved',
  TIMESTAMPADD(SECOND, s.ord - 1, TIMESTAMP(CONCAT(e.day_date, ' 17:05:00.000')))
FROM tmp_icing_event e
CROSS JOIN tmp_icing_station s;

DROP TEMPORARY TABLE IF EXISTS tmp_icing_spike_map;
CREATE TEMPORARY TABLE tmp_icing_spike_map AS
SELECT
  e.day_num,
  e.day_date,
  e.wo,
  st.station_id,
  st.rack_id,
  st.fixture_id,
  st.ord,
  s.id AS spike_id
FROM tmp_icing_event e
CROSS JOIN tmp_icing_station st
INNER JOIN spike s
  ON s.product_code = 'GM-BCM-01'
 AND s.created_at = TIMESTAMPADD(SECOND, st.ord - 1, TIMESTAMP(CONCAT(e.day_date, ' 17:05:00.000')));

-- Quiet / climb passes 06:00–10:00.
INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 0 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 239
)
SELECT
  (e.day_num * 100000) + (s.ord * 1000) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + (s.ord * 1000) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 06:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

-- Leading hour 10:00–11:00: 5 FAIL + 55 PASS per station.
INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 5
)
SELECT
  (e.day_num * 100000) + 10000 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 10000 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'FAIL',
  45,
  NULL,
  NULL,
  JSON_OBJECT(
    IF(seq.n % 2 = 1, 'switch-open', 'switch-close'),
    'fail'
  ),
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 720, TIMESTAMP(CONCAT(e.day_date, ' 10:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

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
  (e.day_num * 100000) + 10500 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 10500 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 10:05:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

-- Worst hour 11:00–12:00: 20 FAIL + 40 PASS per station.
INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 20
)
SELECT
  (e.day_num * 100000) + 11000 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 11000 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'FAIL',
  45,
  NULL,
  NULL,
  JSON_OBJECT(
    IF(seq.n % 2 = 1, 'switch-open', 'switch-close'),
    'fail'
  ),
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 180, TIMESTAMP(CONCAT(e.day_date, ' 11:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 40
)
SELECT
  (e.day_num * 100000) + 11400 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 11400 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 90, TIMESTAMP(CONCAT(e.day_date, ' 11:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

-- Recovery hour 16:00–17:00: 5 FAIL + 55 PASS per station.
INSERT INTO mes_result_mock (
  id, serial_number, product_type, mo_id, op_code,
  station_id, rack_id, fixture_id, nest_number,
  overall_result, cycle_time_seconds, sw_version, hw_revision,
  failed_test_items, error_code, operator_id, shift_code, created_at
)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 5
)
SELECT
  (e.day_num * 100000) + 16000 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 16000 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'FAIL',
  45,
  NULL,
  NULL,
  JSON_OBJECT(
    IF(seq.n % 2 = 1, 'switch-open', 'switch-close'),
    'fail'
  ),
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 720, TIMESTAMP(CONCAT(e.day_date, ' 16:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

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
  (e.day_num * 100000) + 16500 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 16500 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 16:05:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

-- Quiet after recovery 17:00–18:00: 60 PASS per station.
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
  (e.day_num * 100000) + 17000 + (s.ord * 100) + seq.n,
  CONCAT('SN-BCM-', (e.day_num * 100000) + 17000 + (s.ord * 100) + seq.n),
  'BCM',
  e.wo,
  'EOL_TEST',
  s.station_id,
  s.rack_id,
  s.fixture_id,
  s.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 17:00:00.000')))
FROM seq
CROSS JOIN tmp_icing_station s
CROSS JOIN tmp_icing_event e;

-- Copy FAIL rows into spike_failed_result bound to that station's spike.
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
INNER JOIN tmp_icing_spike_map map
  ON m.mo_id = map.wo
 AND m.station_id = map.station_id
 AND m.created_at >= TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000'))
 AND m.created_at <  TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000')) + INTERVAL 1 DAY
WHERE m.overall_result = 'FAIL';

-- Four solved_case per event day — Cold-1 two cites on one fixture; link spike_id.
INSERT INTO solved_case (
  spike_id,
  rack_id,
  fixture_id,
  nest_number,
  product_code,
  phenomena,
  root_cause,
  fixed_measures,
  fixed_at
)
SELECT
  map.spike_id,
  r.rack_id,
  r.fixture_id,
  1,
  'GM-BCM-01',
  r.phenomena,
  'probe / pin icing',
  r.fixed_measures,
  TIMESTAMP(CONCAT(e.day_date, ' 16:05:00.000'))
FROM tmp_icing_event e
CROSS JOIN (
  SELECT 1 AS ord, 'BCM-EOL-RACK-1' AS rack_id, 'BCM-EOL-FIX-1' AS fixture_id,
         'switch-open' AS phenomena, 'Replace the fixture probe' AS fixed_measures
  UNION ALL
  SELECT 1, 'BCM-EOL-RACK-1', 'BCM-EOL-FIX-1',
         'switch-close', 'Clean up the probe head'
  UNION ALL
  SELECT 2, 'BCM-EOL-RACK-2', 'BCM-EOL-FIX-2',
         'switch-close', 'Replace the fixture probe'
  UNION ALL
  SELECT 3, 'BCM-EOL-RACK-3', 'BCM-EOL-FIX-3',
         'switch-open', 'Clean up the probe head'
) r
INNER JOIN tmp_icing_spike_map map
  ON map.day_num = e.day_num
 AND map.ord = r.ord;

DROP TEMPORARY TABLE IF EXISTS tmp_icing_spike_map;
DROP TEMPORARY TABLE IF EXISTS tmp_icing_station;
DROP TEMPORARY TABLE IF EXISTS tmp_icing_event;
