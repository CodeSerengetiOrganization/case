-- Issue 03 / eng E0: lab MES humidity stand-in (CASE consumer).
-- Design: case-docs/.../design/03-02-line-humidity-log-design.md
-- MES owns the plant SoT (tech note 32). These tables live in the case DB until mes-api.
-- humidity is percent number (example 38), not 0.38.
-- Pack designs own full Nov/Jun log volumes; this seed is the lab sensor + one 1900 smoke row (out of pack windows).

CREATE TABLE humidity_sensor (
  id               INT           NOT NULL AUTO_INCREMENT,
  work_center_id   VARCHAR(128)  NOT NULL,
  model            VARCHAR(128)  NOT NULL,
  PRIMARY KEY (id)
);

CREATE TABLE line_humidity_log (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  humidity_sensor_id   INT           NOT NULL,
  humidity             INT           NOT NULL,
  recorded_on          DATETIME(3)   NOT NULL,
  PRIMARY KEY (id)
);

INSERT INTO humidity_sensor (work_center_id, model) VALUES (
  'AEL-02',
  'RH-100'
);

INSERT INTO line_humidity_log (humidity_sensor_id, humidity, recorded_on) VALUES (
  1,
  82,
  '1900-01-01 10:00:00.000'
);
