"""Prove supabase/migrations/0001_baseline.sql upgrades every supported older project.

For each schema from 31 up, rebuilt from git history, and for a project built the way the
shared backend was (the schema-31 baseline plus every dated patch), it seeds accounts and
workouts, applies today's baseline twice, then requires that:
  * the schema matches a fresh install object for object (supabase/test/schema_fingerprint.sql),
  * no table lost a row and out-of-range session XP was clamped, not dropped,
  * assert_all.sql passes.
A schema-30 project must be refused with nothing changed.

Needs Docker and the full git history. Usage: python3 tools/test_baseline_upgrade.py [schema ...]
"""
import difflib
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASELINE = "supabase/migrations/0001_baseline.sql"
STUB = "supabase/test/supabase_stub.sql"
# A row in every table that hangs off an account, made through the real sign-up trigger.
SEED = "supabase/test/reset_seed.sql"
CONTAINER = "ironvellum-upgrade-pg"

# The last baseline commit that installed each schema. When a change bumps the schema,
# add the previous number here with the last commit that installed it.
SCHEMAS = {
    "31": "fb38c4bf", "32": "c6eb9ffd", "33": "e21481d6", "34": "9475df0a", "35": "d6db85fa",
    "36": "9eb51ab3", "37": "5dbeb91e", "38": "09587789", "39": "e8a82f0f",
}
# How the shared backend reached schema 40: the first schema-31 baseline, then each dated patch.
PATCHED_FROM = "e39cd393"
PATCHES = [
    "2026-10-28-web-snapshot-hardening.sql", "2026-10-29-feed-card.sql", "2026-11-12-workout-xp.sql",
    "2026-11-17-hardening.sql", "2026-11-20-rolling-lift-marks.sql", "2026-11-22-production-mcp.sql",
    "2026-12-02-query-performance.sql", "2026-12-04-activity-feed.sql", "2026-12-18-comment-reactions.sql",
    "2026-12-22-scoring-version.sql",
]
TOO_OLD = "990bd7fa"  # schema 30
# The payload cap is added NOT VALID on upgrade so an oversized existing backup stays readable.
ALLOWED = {
    ("-", "con public.cloud_archives CHECK ((octet_length(archive) <= ((8 * 1024) * 1024)))"),
    ("+", "con public.cloud_archives CHECK ((octet_length(archive) <= ((8 * 1024) * 1024))) NOT VALID"),
}
ROW_COUNTS = b"""
\\pset format unaligned
\\pset tuples_only on
select format('select %L || '' '' || count(*) from %I.%I', n.nspname || '.' || c.relname, n.nspname, c.relname)
from pg_class c join pg_namespace n on n.oid = c.relnamespace
where n.nspname in ('public', 'ironvellum_mcp') and c.relkind = 'r' order by 1
\\gexec
"""
# Pre-34 schemas let session XP run out of range; the upgrade must clamp it and keep the row.
WILD_XP = b"update sessions set xp_awarded = 2000000000 where id = (select min(id::text)::uuid from sessions);\n"
WILD_XP_KEPT = (b"do $$ begin if (select count(*) from sessions where xp_awarded = 1000000) < 1 then "
                b"raise exception 'out-of-range session XP was not clamped'; end if; end $$;\n")


def git_show(rev, path):
    return subprocess.run(["git", "-C", str(ROOT), "show", f"{rev}:{path}"],
                          capture_output=True, check=True).stdout


def read(path):
    return (ROOT / path).read_bytes()


def psql(sql, db="probe"):
    """Run sql; return (ok, stdout, error lines)."""
    proc = subprocess.run(["docker", "exec", "-i", "-e", "PGPASSWORD=probe", CONTAINER, "psql", "-v",
                           "ON_ERROR_STOP=1", "-q", "-U", "postgres", "-d", db], input=sql, capture_output=True)
    errors = [line for line in proc.stderr.decode(errors="replace").splitlines() if "ERROR" in line]
    return proc.returncode == 0, proc.stdout.decode(errors="replace"), errors


def recreate_db():
    for statement in ("drop database if exists probe", "create database probe"):
        subprocess.run(["docker", "exec", CONTAINER, "psql", "-q", "-U", "postgres", "-c", statement],
                       capture_output=True, check=True)


def lines(out):
    return [line for line in out.splitlines() if line.strip()]


def counts(out):
    return dict(line.rsplit(" ", 1) for line in lines(out))


def apply_all(steps):
    for sql, label in steps:
        ok, _, errors = psql(sql)
        if not ok:
            return f"{label}: {' | '.join(errors[:3])}"
    return None


def check(name, old_steps, fresh, seeded_xp):
    recreate_db()
    failure = apply_all(old_steps)
    if failure:
        return f"building the old schema failed at {failure}"
    _, before, _ = psql(ROW_COUNTS)
    baseline = read(BASELINE)
    failure = apply_all([(read(STUB), "current stub"), (baseline, "baseline"), (baseline, "baseline again")])
    if failure:
        return f"upgrade failed at {failure}"
    problems = []
    _, got, _ = psql(read("supabase/test/schema_fingerprint.sql"))
    diff = [(line[0], line[1:]) for line in difflib.unified_diff(fresh, lines(got), n=0, lineterm="")
            if line[:1] in "+-" and not line.startswith(("+++", "---"))]
    unexpected = [f"{sign}{text}" for sign, text in diff if (sign, text) not in ALLOWED]
    if unexpected:
        problems.append("schema differs from a fresh install:\n      " + "\n      ".join(unexpected[:40]))
    _, after, _ = psql(ROW_COUNTS)
    before_rows, after_rows = counts(before), counts(after)
    if sum(int(n) for n in before_rows.values()) < 5:
        problems.append(f"the seed left too few rows to prove anything: {before_rows}")
    lost = {t: (n, after_rows.get(t)) for t, n in before_rows.items() if int(after_rows.get(t, "0")) < int(n)}
    if lost:
        problems.append(f"rows lost (before, after): {lost}")
    if seeded_xp:
        ok, _, errors = psql(WILD_XP_KEPT)
        if not ok:
            problems.append(" | ".join(errors))
    ok, _, errors = psql(read("supabase/test/assert_all.sql"))
    if not ok:
        problems.append("assert_all: " + " | ".join(errors[:3]))
    return "\n    ".join(problems) or None


def main(only):
    subprocess.run(["docker", "rm", "-f", CONTAINER], capture_output=True)
    subprocess.run(["docker", "run", "-d", "--name", CONTAINER, "-e", "POSTGRES_PASSWORD=probe", "postgres:16"],
                   check=True, capture_output=True)
    started = time.monotonic()
    failures = []
    try:
        for _ in range(60):
            if subprocess.run(["docker", "exec", CONTAINER, "pg_isready", "-U", "postgres"],
                              capture_output=True).returncode == 0:
                break
            time.sleep(1)
        time.sleep(2)
        recreate_db()
        failure = apply_all([(read(STUB), "stub"), (read(BASELINE), "fresh baseline")])
        assert failure is None, failure
        _, out, _ = psql(read("supabase/test/schema_fingerprint.sql"))
        fresh = lines(out)

        cases = {f"schema {v}": (rev, []) for v, rev in SCHEMAS.items()}
        cases["patched like the shared backend"] = (PATCHED_FROM, [(read(f"supabase/hosted/{p}"), p) for p in PATCHES])
        for name, (rev, patches) in cases.items():
            if only and not any(o in name for o in only):
                continue
            seeded_xp = int(name.split()[-1]) < 34 if name.startswith("schema") else True
            steps = [(git_show(rev, STUB), "old stub"), (git_show(rev, BASELINE), "old baseline"),
                     (git_show(rev, SEED), "seed")]
            if seeded_xp:
                steps.append((WILD_XP, "out-of-range XP"))
            # Patches go after the seed so the shared backend's history is replayed over real rows.
            problem = check(name, steps + patches, fresh, seeded_xp)
            print(f"  {'ok  ' if problem is None else 'FAIL'} {name}" + (f"\n    {problem}" if problem else ""))
            if problem:
                failures.append(name)

        if not only or "30" in only:
            recreate_db()
            apply_all([(git_show(TOO_OLD, STUB), "old stub"), (git_show(TOO_OLD, BASELINE), "old baseline")])
            _, before, _ = psql(read("supabase/test/schema_fingerprint.sql"))
            ok, _, errors = psql(read(STUB) + b"\n" + read(BASELINE))
            _, after, _ = psql(read("supabase/test/schema_fingerprint.sql"))
            refused = not ok and any("too old to upgrade" in e for e in errors) and before == after
            print(f"  {'ok  ' if refused else 'FAIL'} schema 30 is refused with nothing changed")
            if not refused:
                failures.append("schema 30")
    finally:
        subprocess.run(["docker", "rm", "-f", CONTAINER], capture_output=True)
    print(f"baseline upgrade: {'FAILED ' + ', '.join(failures) if failures else 'all passed'}"
          f" in {time.monotonic() - started:.0f}s")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
