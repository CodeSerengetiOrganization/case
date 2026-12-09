-- Issue 03 / eng E0: spike lifecycle status (proto V9 folded forward).
-- Design: case-docs/.../design/03-01-solved-case-table-design.md
-- Values: open | solved. New spikes default open.

ALTER TABLE spike
  ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'open';
