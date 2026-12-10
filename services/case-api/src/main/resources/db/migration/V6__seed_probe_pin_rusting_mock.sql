-- Issue 03 / eng E0: Probe / pin head rusting mock (4 events).
-- Design: case-docs/.../design/03-04-mock-probe-pin-rusting-design.md
-- Naming: case-docs/.../design/03-07-eng-packet-bound-seed-naming.md
-- Depends on V5 (mes_result_mock + icing). Ids: day_num * 100000 + offset (no collision with icing days).
-- Eng: 1 spike / event (status = solved). Cold shares BCM-EOL-FIX-1 with icing. No RUST/HOT/COLD in ids.
-- After-fix quiet: day+1 / day+2 = 480 passes, 0 same-class fails on that nest.
-- fixed_at = event day 16:05:00 (datetime) + spike_id link.

-- ---------------------------------------------------------------------------
-- Event definitions
-- ---------------------------------------------------------------------------

DROP TEMPORARY TABLE IF EXISTS tmp_rust_event;
CREATE TEMPORARY TABLE tmp_rust_event (
  day_num      INT          NOT NULL,
  day_date     DATE         NOT NULL,
  wo           VARCHAR(32)  NOT NULL,
  station_id   VARCHAR(128) NOT NULL,
  rack_id      VARCHAR(128) NOT NULL,
  fixture_id   VARCHAR(128) NOT NULL,
  nest_number  INT          NOT NULL,
  phenomena    VARCHAR(128) NOT NULL,
  op_code      VARCHAR(64)  NOT NULL,
  PRIMARY KEY (day_num)
);

INSERT INTO tmp_rust_event (
  day_num, day_date, wo, station_id, rack_id, fixture_id, nest_number, phenomena, op_code
) VALUES
  (20260605, '2026-06-05', 'WO-BCM-20260605', 'BCM-EOL-4', 'BCM-EOL-RACK-4', 'BCM-EOL-FIX-4', 1, 'switch-tilt',  'EOL_TEST'),
  (20260615, '2026-06-15', 'WO-BCM-20260615', 'BCM-EOL-5', 'BCM-EOL-RACK-5', 'BCM-EOL-FIX-5', 2, 'switch-open',  'EOL_TEST'),
  (20260625, '2026-06-25', 'WO-BCM-20260625', 'BCM-EOL-1', 'BCM-EOL-RACK-1', 'BCM-EOL-FIX-1', 1, 'switch-close', 'EOL_TEST'),
  (20260705, '2026-07-05', 'WO-BCM-20260705', 'BCM-EOL-4', 'BCM-EOL-RACK-4', 'BCM-EOL-FIX-4', 1, 'switch-tilt',  'EOL_TEST');

DROP TEMPORARY TABLE IF EXISTS tmp_rust_clean;
CREATE TEMPORARY TABLE tmp_rust_clean (
  day_num      INT          NOT NULL,
  day_date     DATE         NOT NULL,
  event_day    INT          NOT NULL,
  wo           VARCHAR(32)  NOT NULL,
  station_id   VARCHAR(128) NOT NULL,
  rack_id      VARCHAR(128) NOT NULL,
  fixture_id   VARCHAR(128) NOT NULL,
  nest_number  INT          NOT NULL,
  op_code      VARCHAR(64)  NOT NULL,
  PRIMARY KEY (day_num)
);

INSERT INTO tmp_rust_clean (
  day_num, day_date, event_day, wo, station_id, rack_id, fixture_id, nest_number, op_code
)
SELECT
  CAST(DATE_FORMAT(DATE_ADD(e.day_date, INTERVAL d.offset DAY), '%Y%m%d') AS UNSIGNED),
  DATE_ADD(e.day_date, INTERVAL d.offset DAY),
  e.day_num,
  e.wo,
  e.station_id,
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  e.op_code
FROM tmp_rust_event e
CROSS JOIN (
  SELECT 1 AS offset
  UNION ALL SELECT 2
) d;

DROP TEMPORARY TABLE IF EXISTS tmp_rust_hour;
CREATE TEMPORARY TABLE tmp_rust_hour (
  hour_ord     INT         NOT NULL,
  hour_start   VARCHAR(12) NOT NULL,
  fail_count   INT         NOT NULL,
  pass_count   INT         NOT NULL,
  id_fail_off  INT         NOT NULL,
  id_pass_off  INT         NOT NULL,
  PRIMARY KEY (hour_ord)
);

INSERT INTO tmp_rust_hour (hour_ord, hour_start, fail_count, pass_count, id_fail_off, id_pass_off) VALUES
  (1, '10:00:00.000', 1, 59, 10000, 10500),
  (2, '11:00:00.000', 2, 58, 11000, 11500),
  (3, '12:00:00.000', 2, 58, 12000, 12500),
  (4, '13:00:00.000', 3, 57, 13000, 13500),
  (5, '14:00:00.000', 3, 57, 14000, 14500),
  (6, '15:00:00.000', 5, 55, 15000, 15500);

-- ---------------------------------------------------------------------------
-- 1) Humidity: 5 normal-band rows per event day (08:00–16:00 every 2 hours)
-- ---------------------------------------------------------------------------

INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on)
SELECT 1, v.humidity, TIMESTAMP(CONCAT(e.day_date, ' ', v.clock_time))
FROM tmp_rust_event e
CROSS JOIN (
  SELECT '08:00:00.000' AS clock_time, 48 AS humidity
  UNION ALL SELECT '10:00:00.000', 51
  UNION ALL SELECT '12:00:00.000', 49
  UNION ALL SELECT '14:00:00.000', 52
  UNION ALL SELECT '16:00:00.000', 50
) v;

-- ---------------------------------------------------------------------------
-- 2) One spike per event day (status = solved)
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
  CONCAT('16 failed EOL test results: ', e.phenomena),
  0,
  'solved',
  TIMESTAMP(CONCAT(e.day_date, ' 16:05:00.000'))
FROM tmp_rust_event e;

DROP TEMPORARY TABLE IF EXISTS tmp_rust_spike_map;
CREATE TEMPORARY TABLE tmp_rust_spike_map AS
SELECT
  e.day_num,
  e.day_date,
  e.wo,
  s.id AS spike_id
FROM tmp_rust_event e
INNER JOIN spike s
  ON s.product_code = 'GM-BCM-01'
 AND s.created_at = TIMESTAMP(CONCAT(e.day_date, ' 16:05:00.000'));

-- ---------------------------------------------------------------------------
-- 3) Quiet 08:00–10:00: 120 PASS. No rusting fails.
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
  SELECT n + 1 FROM seq WHERE n < 119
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
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(e.day_date, ' 08:00:00.000')))
FROM seq
CROSS JOIN tmp_rust_event e;

-- ---------------------------------------------------------------------------
-- 4) Ramp hours 10:00–16:00: escalating FAIL + pass fill to 60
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
  SELECT n + 1 FROM seq WHERE n < 5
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
  JSON_OBJECT(e.phenomena, 'fail'),
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(
    SECOND,
    seq.n * CAST(3600 / (h.fail_count + 1) AS UNSIGNED),
    TIMESTAMP(CONCAT(e.day_date, ' ', h.hour_start))
  )
FROM seq
CROSS JOIN tmp_rust_event e
CROSS JOIN tmp_rust_hour h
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
  SELECT n + 1 FROM seq WHERE n < 59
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
CROSS JOIN tmp_rust_event e
CROSS JOIN tmp_rust_hour h
WHERE seq.n <= h.pass_count;

-- ---------------------------------------------------------------------------
-- 5) Clean days (+1 / +2): 480 PASS (08:00–16:00), 0 same-class fails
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
  SELECT n + 1 FROM seq WHERE n < 479
)
SELECT
  (c.day_num * 100000) + seq.n,
  CONCAT('SN-BCM-', (c.day_num * 100000) + seq.n),
  'BCM',
  c.wo,
  c.op_code,
  c.station_id,
  c.rack_id,
  c.fixture_id,
  c.nest_number,
  'PASS',
  45,
  NULL,
  NULL,
  NULL,
  NULL,
  NULL,
  'A',
  TIMESTAMPADD(SECOND, seq.n * 60, TIMESTAMP(CONCAT(c.day_date, ' 08:00:00.000')))
FROM seq
CROSS JOIN tmp_rust_clean c;

-- ---------------------------------------------------------------------------
-- 6) CASE: copy FAIL rows into spike_failed_result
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
INNER JOIN tmp_rust_spike_map map
  ON m.mo_id = map.wo
 AND m.created_at >= TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000'))
 AND m.created_at <  TIMESTAMP(CONCAT(map.day_date, ' 00:00:00.000')) + INTERVAL 1 DAY
WHERE m.overall_result = 'FAIL';

-- ---------------------------------------------------------------------------
-- 7) One solved_case per rusting event (datetime fixed_at + spike_id)
-- ---------------------------------------------------------------------------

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
  e.rack_id,
  e.fixture_id,
  e.nest_number,
  'GM-BCM-01',
  e.phenomena,
  'pin head rusting',
  'Replace the probe',
  TIMESTAMP(CONCAT(e.day_date, ' 16:05:00.000'))
FROM tmp_rust_event e
INNER JOIN tmp_rust_spike_map map
  ON map.day_num = e.day_num;

DROP TEMPORARY TABLE IF EXISTS tmp_rust_spike_map;
DROP TEMPORARY TABLE IF EXISTS tmp_rust_hour;
DROP TEMPORARY TABLE IF EXISTS tmp_rust_clean;
DROP TEMPORARY TABLE IF EXISTS tmp_rust_event;
