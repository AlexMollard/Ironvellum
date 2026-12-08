# Contributing to Ironvellum

Issues and pull requests are welcome. This is a small guide to the house rules
so a change lands quickly.

## Build and verify

Follow [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for the full setup. The short
version:

```bash
git clone https://github.com/AlexMollard/Ironvellum.git
cd Ironvellum
./gradlew :app:assembleFossDebug   # .\gradlew.bat on Windows
python3 tools/gate.py             # build, tests, lint, instrumented
python3 tools/gate.py --no-device # compile instrumented tests without an emulator
```

Debug builds need no signing keys, no `local.properties` and no network.
GitHub workflows are manual-only: pushing a branch runs no checks, so run the
gate yourself before opening a pull request, and say what you ran in the PR
description.

Two hard rules around testing:

- **Never point the instrumented suite at a real phone.** It calls `pm clear`,
  deletes database rows and uninstalls the app. `tools/gate.py` pins the run to
  an emulator and refuses a physical device unless `--serial` is passed
  explicitly.
- The gate has a ten-minute budget. If your change pushes it over, that is a
  problem to fix, not a threshold to raise.

If you cannot run the full gate (no emulator, or you are on a machine where the
instrumented path is not validated), open the PR anyway with a note of what you
did run — `./gradlew :app:testFossDebugUnitTest` plus an assemble covers most
changes.

## House rules

- **Local first.** Every feature must work with no account and no backend.
  Cloud sync and social features stay optional; a local-only user never silently
  falls back to the shared backend. See the standing rules in
  [AGENTS.md](AGENTS.md) and [README.md](README.md#privacy).
- **Screen text lives in resources.** New user-facing text goes in
  `app/src/main/res/values/strings.xml`, never a Kotlin literal, and follows the
  naming and plurals rules in [docs/STRINGS.md](docs/STRINGS.md). Text that names
  a concept is written twice: a plain `key` and a themed `key__t` twin, each a
  complete sentence.
- **Cross-machine paths.** Never commit a username, drive letter or checkout
  location as a runtime or test dependency; derive paths from the script
  location or environment. `python3 tools/test_portable_paths.py` checks this.
- **New tests must catch real bugs.** A test that passes whatever the code does
  is noise; prefer one good test over coverage counts.
- **No CI on pull requests.** There is no automated feedback, so the PR
  description is where you show the change was verified.

## Commit style

One imperative subject line, no prefix and no trailing period
(`Support newer Strong CSV exports`, not `fix: Strong CSV`). A body only when
it adds detail, as flat bullet points. One commit is one coherent change.

## Translating

Translations are the easiest way to help without touching Kotlin. Start with
[docs/TRANSLATING.md](docs/TRANSLATING.md) and
`python3 tools/check_translation.py <locale>`; the glossary in
[docs/GLOSSARY.md](docs/GLOSSARY.md) defines the vocabulary in both wording
modes.

## Pull requests

Open the PR against `main` and describe the change and the verification you
ran. Expect a review that runs the gate and looks at the affected screens in
both wording modes and at large text. If your change touches data or sync
behaviour, call that out explicitly — user training history is the one thing
this app must never lose.
