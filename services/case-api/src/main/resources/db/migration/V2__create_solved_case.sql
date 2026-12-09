-- Issue 03 / eng E0 step: solved_case (closed plant memory).
-- Design: case-docs/.../design/03-01-solved-case-table-design.md
-- Naming: case-docs/.../design/03-07-eng-packet-bound-seed-naming.md
--
-- Import columns may be null. CASE assigns id.
-- spike_id nullable FK (Option A) — folded here; proto added it in V9.
-- fixed_at is DATETIME (eng); proto was DATE.
-- No station_id on this table. No spike_try in this cut.

CREATE TABLE solved_case (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  spike_id         BIGINT        NULL,
  rack_id          VARCHAR(128)  NULL,
  fixture_id       VARCHAR(128)  NULL,
  nest_number      INT           NULL,
  product_code     VARCHAR(128)  NULL,
  phenomena        VARCHAR(128)  NULL,
  root_cause       VARCHAR(256)  NULL,
  fixed_measures   VARCHAR(256)  NULL,
  fixed_at         DATETIME(3)   NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_solved_case_spike
    FOREIGN KEY (spike_id) REFERENCES spike (id)
    ON DELETE RESTRICT
);
