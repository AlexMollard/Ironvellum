# Frozen schema patches

These dated patches took the shared backend from schema 28 to 40, one step at a
time. They are history now: since 2026-12-22,
[`../migrations/0001_baseline.sql`](../migrations/0001_baseline.sql) installs a
fresh project and upgrades any project on schema 31 or later in place.

- Do not add a patch here. A schema change goes into the baseline only (see its
  header), and the hosted project is upgraded by applying the baseline.
- Use these files only to bring a project older than schema 31 up to 31.
- They stay because `tools/gate.py --backend`, `tools/test_baseline_upgrade.py`
  and the production MCP SQL tests replay them to prove the baseline still
  accepts a project built this way.
