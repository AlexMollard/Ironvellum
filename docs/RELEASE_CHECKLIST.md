# Ironvellum release checklist

Ordered release steps for `com.ironvellum.app`, including F-Droid and Google Play.
Current instructions reviewed 2026-12-02. Dated release evidence is retained below
as a release record, not fresh verification of subsequent changes.
Commands run from the repo root on Windows with `.\gradlew.bat <task>`.

## 1. Signing key

1. Create a keystore (once, keep it safe — losing it means losing the app
   identity):
   ```
   keytool -genkeypair -v -keystore ironvellum-release.jks -alias ironvellum ^
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Add the signing keys to `local.properties` (gitignored; the release build
   reads env vars first, then these keys — absent keys yield an unsigned APK,
   never a configuration failure):
   ```
   ironvellum.keystore.path=<absolute-path-to-your-private-keystore>
   ironvellum.keystore.password=...
   ironvellum.key.alias=ironvellum
   ironvellum.key.password=...
   ```
3. Confirm the release backend configuration. The public URL and publishable key
   come from committed `cloud-defaults.properties`; `local.properties` may override
   `supabase.url` and `supabase.key`. The ordinary release validation task rejects blank
   values. Never embed a service-role or server secret key in an APK.
   The `play` flavour also requires `google.webClientId`; `foss` does not use it.
4. For Google Play, build `:app:bundlePlayRelease` with the owner's signing
   credentials; an unsigned bundle cannot be uploaded. For F-Droid preparation,
   build `:app:assembleFossRelease :app:bundleFossRelease`; F-Droid builds and
   signs its own package from the owner-approved tag. Unsigned FOSS artifacts
   can be inspected locally; sign a separate copy with the existing debug key
   only for isolated emulator smoke checks, never for publishing.

## 2. Version bump

- In `app/build.gradle.kts` → `defaultConfig`: increment `versionCode` and set
  `versionName` to match the tag. Play rejects a `versionCode` already uploaded.
- Prepared for this release: `versionName = "1.15"`, `versionCode = 16`, and
  `fastlane/metadata/android/en-US/changelogs/16.txt`.

## 3. Local validation

Run the full gate and the release checks before uploading:

```powershell
python tools/gate.py --backend       # full Android/web gate plus disposable SQL checks
.\gradlew.bat :app:lintFossRelease    # zero errors and warnings
.\gradlew.bat :app:assembleFossRelease :app:bundleFossRelease --no-configuration-cache
# For a Play release, also validate its proprietary sign-in flavour and bundle:
.\gradlew.bat :app:lintPlayRelease :app:bundlePlayRelease --no-configuration-cache
```

Use the non-cached release invocation above: the backend-validation task actions
capture Gradle script objects and are not configuration-cache compatible.
R8 minification and resource shrinking remain enabled.

### Version 1.15 release evidence (2026-12-22)

`python tools/gate.py --backend` was green in 8m39s: 3,046 unit tests and 1,043
instrumented tests with no failures, no release lint issues, and all backend
assertions passed, including upgrades from every supported schema.

The minified FOSS APK is `com.ironvellum.app`, version `1.15`, code `16`, target
SDK 36. It holds the public backend default and no debug seeder. The unsigned file
is 20,936,131 bytes with SHA-256
`a70f235e1e62bc09f9301660c7dc3f4b791e5e0c8a95968028e1d7d8fc95321d`.

The published 1.14 GitHub APK and this build were each signed with the debug key
for an emulator-only update check. Updating in place with one finished workout and
one in progress kept both, along with the weekly plan, and resumed the open workout
with its logged set. No crash was logged. The rescored strength figure was not read
on screen. Nothing was tested on a physical device, and signed-in sync was not tested.

### Version 1.13 release artifacts (2026-12-02)

The ordinary FOSS APK and app bundle were built with R8 minification and resource
shrinking enabled. Release lint reported no issues. APK inspection confirmed
`com.ironvellum.app`, version `1.13`, code `14`, target SDK 36, the configured
public backend values, and retained feed/profile serializers. The unsigned APK
is 20,687,815 bytes with SHA-256
`b9c519c7f1013f5f975e88a86d5ffcd299ea781cc9360a63ef8af4bbbdabd6d4`;
the unsigned app bundle is 21,188,360 bytes.

A separate `-PlocalOnly=true` minified release APK passed release lint and
contained neither committed backend default in its decompressed entries. It is
20,687,815 bytes with SHA-256
`af6109b915973162e40bb001d97dd88dbce0ea3d7f5fe2e2a4c4d0f00776b92a`.
Private artifacts are retained under `.tmp/release-1.13/` and are not release
attachments. F-Droid builds and signs from the release tag. Google Play upload
was not performed; its signing credentials are unavailable on this workstation.

Published F-Droid 1.12/code 13 and the new minified 1.13/code 14 were separately
signed with the same existing debug key for an API 35 emulator-only upgrade
check. An in-place update retained the original installation time, offline
profile, completed Full Body B workout, 86 XP, and Back Squat set at 37.5 kg
for six reps and two reps in reserve. The new app saved a 16,567-byte v2 training
export; independent JSON assertions confirmed that set, RPE 8 and progress of
one completed set, six reps and 225 kg. Its SHA-256 is
`6b4e92f46c627ec736c3f8b8cb940ddfc3e1f9dffa3a1593d46d77f2202c631c`.
The same minified app imported the portable workout example through Android's
file picker, reviewed and saved it, then opened the actual workout detail with
Bench Press 3 × 8 at 40 kg and Push-up 2 × 10. The synthetic app was removed
under the shared emulator lock afterwards. No physical phone was touched.

An initial release gate and its automatic retry each exposed a different test
fixture race: a back-to-back recipient launch while its previous task closed,
and native keyboard startup during chooser-question setup. The Android test
now isolates explicit recipient tasks and sets the fixture question without
starting an IME session. Native chooser, Back, retry, URI permission, separate
UID and exact-byte assertions remain enabled. The original failed logs are
retained as `.tmp/release-1.13/gate-before-fixture-fixes*.log`.

The fresh full Android/web gate, with both fixture corrections, passed in
**9m11s**, under the unchanged ten-minute budget: 2,948 JVM cases (one skipped)
and 996 emulator tests with zero failures, release lint with no issues, and all 382 web
tests in 35 files plus the production build. Both Android debug flavours and
instrumented APKs compiled; the runtime suite used FOSS on API 35. Final build
and verification logs are `.tmp/release-1.13/gate-final-build.log` and
`.tmp/release-1.13/gate-final-verify.log`. Backend schema-37 compatibility and
native SQL validation are recorded in the database-read evidence below.

### Social feed, database reads and profile actions (2026-12-02)

The complete local Android/web gate passed in **9m32s**, below the unchanged
ten-minute budget, with a cold API 35 emulator using the default `swangle`
renderer and no other builds running. JVM results: 2,948 cases, zero failures
or errors, with the existing optional catalogue-export skip. Emulator results:
996 cases, zero failures, errors or skips. Release lint reported no issues;
both Android debug flavours and the web production build passed. The web suite
passed 382 tests in 35 files. Raw Android evidence is retained in
`.tmp/query-audit-final-build.log` and `.tmp/query-audit-final-verify.log`.

Disposable native PostgreSQL 16.16 checks passed all 30 MCP capability groups,
four guarded fresh-install cases and the local backend gate's 20 replay/reset
steps, including repeated schema-37 application. This supplies the backend
checks without Docker on this workstation. [Query coverage and measurements](DATABASE_PERFORMANCE.md)
record the read plans, role checks, cursor compatibility and existing limits.

The profile screen's running emulator capture and bounds assertions verified
equal-height actions with the wrapped preview label. The full AI screen class
also passed all 23 cases after synchronizing native keyboard transitions and
checking retained questions by field identity; real chooser taps, cancellation,
cross-UID file reads and byte-retention checks remain intact. No physical-phone
installation, data clearing or hosted database upgrade was performed.

### Personal file connector and local-only release checks (2026-11-22)

- Built the unsigned, minified FOSS release using `-PlocalOnly=true`. Its three cloud/Google fields were empty, and neither committed backend default appeared in its 753 decompressed APK entries. The 20,433,739-byte APK had SHA-256 `2c7ff137fb07429d5700abce1bceea1e211f9b0d0938f4da3ee2ec4c7522ab61`. Release lint reported no issues. A separate ordinary release compile retained its public URL and key. Eight disposable Gradle cases exercised the local-only option, partial overrides and ordinary release validation.
- On the API 35 emulator a fresh isolated Room database logged and completed a workout, reopened and exported a 1,205-byte training file with SHA-256 `aa6779d3203c91b30b9b431ebecca2a471e119cfc3306c55b486a22bfeb7c2d6`. The installed Windows connector and official SDK read the workout and returned a 533-byte proposal with SHA-256 `cf7adff5f8bc6733b6c56a111b6ca6d94015cc4512c451b4e27acce3e636ee38`. The same database verified the source and committed one unscheduled preset with the matching receipt after explicit Save. A separate dataset rejected the original file, conflicting bytes were rejected, and repeat import after deletion left the preset deleted. [Reproduce the current training exchange](DEVELOPMENT.md#verify-ai-training-and-draft-flows).
- Optional private Supabase preparation verified 23 pinned upstream downloads, generated private keys and passed Compose configuration checks for 11 services with three loopback-only published ports. Seven helper tests passed. Disposable native PostgreSQL accepted the fresh baseline at schema 36 and refused six existing-state cases. Container startup, TLS, SMTP and backup recovery still need verification on an operator's running Docker engine. [Private setup and backup](../tools/self_host/README.md).

### Complete training read and AI screen verification (2026-11-22 UTC)

Source `ae034bfd`: the full local Android/web gate passed in **8m50s** (530.765 seconds including its evidence wrapper). It recorded 2,938 unit cases with zero failures/errors and the existing optional `CatalogueExport.exportCatalogue` skip, 961 emulator cases with zero failures/errors/skips, and 380 web tests in 35 files. Both Android flavour builds completed; release lint reported no issues. Raw evidence: `.tmp/ai-ui-complete-training-final-gate-2`. The web build retains its existing Node engine and bundle-size advisories. The first run passed the same Android counts but failed six unused-resource errors in 9m37s; the cleanup removed exactly those six obsolete labels from all eight resource sets before this successful run.

The native AI card design, local and connected Save → View → actual workout detail → Back flows, current-account guards, repeated/deleted imports, exact targets, both palettes, 200% text, wide and short windows have focused running-screen evidence. The final review and its scoped fixes are clean. A short-window regression reproduced a saved outcome starting 632 px down after review; the corrected outcome starts at zero in both palettes. New saves retain the authoritative committed ID without a fallible post-commit name lookup.

The complete-read connector keeps v1 draft admission and exact-byte receipts while exporting v2 completed history, richer set records, saved prescriptions and preparations. Installed-wheel Windows checks passed 107 cases, with two native POSIX filesystem checks skipped on Windows. Official SDK checks reached the final rows of bounded collection pages in a 6.9 MB file. The private workstation runtime is updated to 1.1.0. Physical delivery is now verified: a fresh private app-data/APK backup preceded a matching-certificate in-place update to source `4eb72d03`; all eight training-table fingerprints and schema 51 stayed unchanged. The actual app-generated v2 file was transferred byte-for-byte into the selected private PC context. The installed connector's five read tools returned every completed workout, recorded set and saved prescription; independent field, preparation-state and progress checks matched the private database clone. Both Claude and ChatGPT appeared in the phone's native JSON share chooser; the operator can choose either directly from Share file without saving a separate document. Private training files, database copies and verification reports remain outside the repository. No phone instrumentation or data clearing was performed for this work. Exhaustive native-speaker and screen-reader evaluation is not claimed.

### Phone AI round trip: full local verification (2026-11-22 UTC)

Verified Android source `57112106`, including portable workout import, direct
Share/Open, paste, editable review, repeat-import receipts, and AI-ready sharing.
The complete local gate ran alone and returned **GATE GREEN in 578.53 seconds
(9m38s)**. Raw evidence: `.tmp/ai-phone-roundtrip-final-gate-2/`.

- JVM: 2,948 tests, zero failures/errors; one existing `CatalogueExport`
  assumption skip because `IRONVELLUM_EXPORT` was unset.
- API 35 emulator: 987 tests, zero failures/errors/skips. No owner phone tests.
- Foss release lint: zero issues. Play debug and instrumented APKs compiled;
  the instrumented runtime suite was Foss.
- Web: 380 tests across 35 files, generated assets and production build passed.
- Personal connector: 107 tests passed; two native POSIX cases skipped on
  Windows. Existing context/proposal contracts remain unchanged.
- Room 51 to 52 migration, canonical portable receipts, deletion tombstones,
  edited source-bound provenance, explicit movement IDs, incoming URI grants,
  CSV coexistence, malformed Unicode/number correction, fresh-model recovery,
  and genuine cross-UID attachment reads were exercised. The Android chooser
  was dismissed and retried; selection ordering used synthetic eligible apps.
- Plain/themed phone, short/wide and 200% text captures were inspected with
  synthetic data. Actual Claude/ChatGPT attachment ingestion and API 29–34
  runtime behavior were not tested. No provider upload or owner-phone change.

The first full run caught the new preference classification and 16 lint errors;
those were fixed and independently reviewed before the green complete rerun.
This phone-only gate predates the desktop PC-guide changes. Final integration
evidence, including those changes, is recorded below.

### AI round trip: final integration verification (2026-11-22 UTC)

Source `c3de5ee0` completed the entire local Android/web gate in **591.81
seconds**, below the unchanged 600-second limit. The run was isolated from other
builds. Evidence: `.tmp/ai-roundtrip-final-integration-gate-2/`.

- JVM: 2,948 tests, zero failures/errors; one existing optional CatalogueExport
  assumption skip with IRONVELLUM_EXPORT unset.
- API 35 emulator: 989 tests, zero failures/errors/skips; no owner phone tests.
- Release lint: zero issues. Both Android flavour builds completed; the
  instrumented runtime was Foss and Play instrumented APKs compiled.
- Web: 380 tests in 35 files, generated assets and production build passed.
- Connector integration: installed Windows suite 162 passed and four subtests,
  three POSIX-only skips; final exact-source focused checks 34 Windows passes
  with two skips and 29 native Linux passes with four Windows-only skips.
- All phone and desktop task reviews and whole-change reviews are approved.
  Final desktop fixes cover damaged archive/worker recovery, current folder
  inventory versus retained session training, pending-action controls,
  read-only archive locking, stable focus identity and coverage counters.

The first integration run passed all the same tests but was **GATE RED at
11m32s** for exceeding the timing budget. Its cold boot took 34s and per-test
logs showed broad slowdown across existing cases; the two added guide cases
took 1.920s together. This second complete run used the same source, all tests
and budget with the emulator already running. The earlier red result is kept
at `.tmp/ai-roundtrip-final-integration-gate/`; timing comparison is
`.tmp/ai-roundtrip-gate-timing-comparison.json`. This does not establish a
sub-ten-minute cold-start guarantee. Existing dependency engine, Compose
deprecation and web chunk-size advisories remain in the raw logs.

Computer control stopped on the owner's instruction. Remaining native desktop
settings/recovery/source-choice visuals, keyboard/resize/large-text and
macOS/Linux GUI checks are unverified. The prior Windows running capture
predates final type sizing/copy. No actual Claude/ChatGPT ingestion, provider
upload, owner-phone installation or owner connector configuration/runtime
change was performed. File transfer and explicit workout review/Save remain
user actions. This is source verification, not a release or deployment.

### Watched desktop handoff verification (2026-11-22 UTC)

The installed Windows connector and official SDK adopted the 4,515-byte
Android export with SHA-256
`5a67285b35db67ee53e6a5862b826be34f732309c678ffd89a5e243b126c2299`.
The SDK read the original 533-byte draft resource again after a newer synthetic
snapshot from the same dataset was loaded. The backend-free API 35 receipt
fixture imported those unchanged bytes and committed one Room receipt with
SHA-256 `acc117d51e2954d2ec5f283e346493261f68f2c06c40637c785c2f37ab5e8ce2`.
The same driver passed in immutable mode. [Reproduce the current training exchange](DEVELOPMENT.md#verify-ai-training-and-draft-flows).

The optional window displayed a real verified Windows SDK session, its loaded
training and a ready draft. After the native preview exited normally, that
same SDK session read a workout and created a second draft. Settings and recovery
screens, native keyboard/resize and large text, and macOS/Linux GUI behavior
remain visually unverified. The local Android gate is tracked separately.

### Final personal connector source verification (2026-11-22 UTC)

Source `4c3dc9a5ec7fe8c011ef5881ca2178d16e77a60b`: the unchanged full Android/web gate passed in **9m12s** (553.032 seconds including its evidence wrapper). It ran 2,936 unit cases with zero failures and one existing optional export skip, 946 device cases with zero failures or skips, and 380 web tests in 35 files. Both Android flavour builds completed. Release lint reported no issues; the web build passed with its existing large-chunk advisory. Raw evidence: `.tmp/personal-local-connector-final-gate-2`.

All four task reviews and the complete-change review are approved. The final fix checks passed 6 JVM, 11 emulator, 11 stdio, four disposable native PostgreSQL and 11 WSL bootstrap cases. The native SQL cases cover ten refusal attempts and a clean installation, preserving private rows, an existing signup trigger/function, and platform/extension objects. Repeat Share preserves an earlier FileProvider reader; publication failures leave no partial final file. Connector-owned staging copies are pruned on a subsequent share after 24 hours, retaining the current preview and recent copies. User-saved documents and receipts are independent.

The first full gate was red at 20m15s after its built-in retry. An early Train readiness check matched the new subtitle before the plan buttons existed. The one-line correction waits for the exact Share button; all 200% visibility assertions, workload sizes, counts, the 1,500ms read limit and 600-second gate budget remain unchanged. The five-year test passed on retry and in the focused control; production ledger code was unchanged. A planned saved-AVD adjustment was cancelled before any write because a live probe already showed the intended launcher profile. No emulator configuration or owner phone was changed.

The latest separately recorded installed-SDK exchange used a 1,205-byte Room export (`e51bff073f3c26cc854b5a3d3efe2036e631c15f21f7e6aee3873c186ef13d04`) and a 533-byte proposal (`be2e1d145330b7c25cb6b36de353197d900f21af2512a803aef5d0f575a4b252`), committed once to the originating isolated database. The intermediate unsigned APK/hash above predates post-review fixes; rebuild final source for installation.

This is local source and package evidence, not a release or public deployment. Native macOS, live containers/Auth/PostgREST/TLS/SMTP/backup recovery, actual third-party AI setup/provider policies, and exhaustive native-language/device accessibility audits remain unverified. The [optional private stack](../tools/self_host/README.md) states its separate requirements.

### Production MCP package checks (2026-11-22)

Source `e7f4c09454dcc2e347b30810c585ddae307d31d3`. The service suite passed 30 tests, PGlite passed 18, and native PostgreSQL 16.16 passed 23. The complete 584-movement catalogue installed through the atomic operator command. The loopback readiness, discovery, challenge and bounded prune checks passed. The installed wheel passed both Edge browser checks, including the late management-response cases. The locked Python runtime, setuptools and SQL test dependencies had no known advisories in the local audits.

The SQL-to-Android fixture created and approved a draft for one synthetic owner, saved one unscheduled preset in isolated Room on emulator-5554, retained its receipt through deletion and reopen, and returned the app's acknowledgement to PostgreSQL. Two acknowledgements produced the same accepted record. A second owner could not see it. The ordinary instrumented case passed once and a control supplying a still-pending SQL response at approval failed as expected. [Reproduction commands](../server/production_mcp/README.md#sql-to-android-receipt)

The original standalone runner started the normal target Application before creating the isolated Room database. At `98bc9e09` the standalone test ran in a separate, component-free test package with Internet permission denied. The live SQL case and the recorded case each passed. Order controls detected a premature preset and a premature acknowledgement. A still-pending approval left zero new presets, receipts or acknowledgements.

The image base digest and 29 Linux wheel hashes were verified. Image build/run and OS image scan require a Linux/amd64 container builder. Public TLS, hosted Auth/PostgREST, provider configuration, named AI clients and the full local Android/web gate need their own release evidence. [Deployment guide](../server/production_mcp/DEPLOYMENT.md)

### Final production MCP source verification (2026-11-21 UTC)

Source `1d512a6a`: the unchanged full Android/web gate passed in **8m43s**
(523.640 seconds including its wrapper). It ran 2,923 unit cases with zero
failures and one existing optional catalogue-export assumption skip, 920 device
cases with zero failures or skips, and 380 web tests. Release lint reported no
issues and the web production build passed. The existing large-chunk advisory
remains. Raw local evidence is `.tmp/production-mcp-final-gate-3`.

The complete production service suite separately passed 38 tests in 45.16s.
The disposable native PostgreSQL suite passed all 27 groups, including baseline,
hosted-patch replay, reset, existing app/social assertions and concurrent
credential exchanges. These ran before the gate, without competing builds.
All nine whole-change review findings are addressed, including the final
Android Auth retirement guard confirmed independently at this exact source.
[Scope, decisions and verification limits](superpowers/reviews/2026-11-22-production-mcp-verification.md)

This is local source/package evidence, not a release or public deployment.
No container builder was available: image build/run and OS scanning remain
pending. An approved HTTPS host, hosted Auth/PostgREST, real Google sign-in and
the intended AI clients still require deployment verification. No hosted schema
was changed and no owner phone was used for testing.

### Recorded 1.11 verification (2026-11-12 to 2026-11-13)

These results, artifact hashes and deployment references belong to the dated
source revisions below. Rebuild and rerun acceptance for a new release; do not
reuse these as proof for later changes.

Pre-hardening baseline (2026-11-12), `python3 tools/gate.py --backend`: all
checks passed without an instrumented retry, but the run missed its budget.
The old summary incorrectly labelled it green; budget overruns now fail.

- 2,865 unit tests, 832 instrumented tests and 374 web tests; zero failures.
- Release lint: zero errors, 1,137 warnings. Web production build passes.
- Local Postgres baseline, hosted-patch replay/idempotence and reset assertions pass.
- Wall clock: 11m04s, above the seven-minute budget.

The minified, resource-shrunk FOSS APK and AAB build successfully as 1.11/code 12.
A separately debug-signed copy ran on `emulator-5554`: fresh setup, exercise art,
per-exercise pounds display preserving recorded kilograms, a completed workout
and rewards, and retained XP after a cold restart. Rest controls work in both
wording modes; all seven translated rest-settings screens were inspected.
The app's read-only backend test returns schema 33. No backend switch was saved.
The crash buffer stayed empty. Packaged serializers, launcher resources and both
backup-exclusion rule files were checked in the release APK.

The original release artifacts remain unsigned. Play signing, Google sign-in
and Health Connect were not exercised by this FOSS smoke. Authenticated production
sync and social flows were subsequently verified below. No release tag or GitHub
release has been created.

Final artifact preparation (2026-11-13), source commit
`8665e413c525a3d496eb7e3816c682ef03f0c125`: `assembleFossRelease`,
`bundleFossRelease` and `lintFossRelease` all passed. The APK reports
`com.ironvellum.app`, version 1.11/code 12 and target API 36. Release lint has zero
findings; the APK's DEX files contain none of the prohibited Google proprietary
package markers. The version-12 F-Droid notes contain 372 characters (limit 500).

Prepared files and SHA-256 checksums:

- `app/build/outputs/apk/foss/release/app-foss-release-unsigned.apk`
  - `678d8b93a073a100ef0d101625e6177f98f710ce503c8dfc07203746d9dca8c2`
- `app/build/outputs/bundle/fossRelease/app-foss-release.aab`
  - `2bc4ce0496d8d3dee2dcfef28acc35695761a92d1cae293fbd1e904cd07af1d4`

APK signature verification confirms the APK is unsigned; the AAB has no signing
certificate. These are not directly installable/upload-ready signed releases.
F-Droid builds and signs from an owner-approved tag. Preparation does not create
that tag, publish a GitHub release or upload either artifact.

Hardening update (2026-11-13): strict release lint reports zero findings. The
fresh minified FOSS build also passed real production email signup, rejected
wrong credentials, signed in again, synced a 40 kg × 5 workout worth 60 XP,
and uploaded a 65,054-byte archive. A fresh local install restored the workout,
XP and explicit pounds override; the recorded load stayed 40 kg. Two disposable
accounts sent and accepted a friend request. The recipient's workout-XP view
was unreadable before acceptance and returned 60 XP afterward. Recent and
lifetime boards rendered independently, and authentication survived a cold restart.
These checks ran on an isolated API 37 emulator; no owner account or phone was used.

The approved manual Pages deployment
[43344295930](https://github.com/AlexMollard/Ironvellum/actions/runs/43344295930)
succeeded with all 374 web tests. The deployed `index-DhFkxaTg.js` was checked in
an isolated signed-in browser: one workout, 60 XP, and a set displayed as
88 lb (40 kg), 5 reps and 2 RIR. Recent and lifetime boards switched independently;
the rolling board restored its 168-hour caption. No browser errors were observed.

Both disposable accounts were then deleted through their own authenticated
`delete_my_account` calls. Subsequent password sign-in returned
`invalid_credentials`; their profiles, sessions, cloud archives and web snapshots
contained zero owned rows. The isolated browser was signed out and closed.

Final verification (2026-11-13): `python3 tools/gate.py --backend` completed on the
warm emulator with **GATE GREEN**. All 2,865 unit, 832 instrumented and 374 web tests
passed, with no instrumented skips, no lint findings and all backend assertions passed.
The original full-resolution viewport, assertions and timing checks remain intact.

| Run | Wall clock | Verdict |
|---|---|---|
| Warm emulator | 9m57s | GREEN |
| Cold boot | 11m08s | RED — exceeds the ceiling |

Alex approved a strict ten-minute ceiling on 2026-11-13 for the enlarged suite.
Exactly 10m00s remains red even when all checks pass; the CLI boundary regression
verified success just below the ceiling and failure at or above it. Cold starts
currently exceed the ceiling and must not be reported as green.

### Audit hardening verification (2026-11-17)

The 2026-11-17 `python tools/gate.py --backend` run passed all functional checks:

| Check | Observed result |
|---|---|
| JVM unit tests | 2,869 passed |
| Emulator instrumented tests | 846 passed, zero skipped |
| Web tests | 374 passed; production build passed |
| Release lint | No issues found |
| Supabase | Baseline, hosted patch replay and reset assertions passed |
| Wall clock | 11m45s — **GATE RED**, above the unchanged ten-minute ceiling |

This was not green release evidence. Independent web/backend checks overlapped
Android and their failures remained part of the verdict, but that run still
missed the budget. Local evidence: `.tmp/gate-recovered.txt`.

The cloud rejection regression also passed all nine hardening tests, including
20 repeated optional-request rejections. Splitting upload steps reduced the
reported `pushOnce` instruction count from 99,282 to 57,512; Android still logs
its compiler-size warning. No JIT/verifier flags or test assertions were disabled.

Schema 34 has been tested against disposable Postgres, including an upgrade
from schema 33 and patch reapplication. The live project still needs
`supabase/hosted/2026-11-17-hardening.sql`; these local checks do not prove it was
applied there.

Target SDK remains 36 by Alex's explicit 1.11 decision. This meets the current
[Play target-API requirement](https://developer.android.com/google/play/requirements/target-sdk);
the narrow `OldTargetApi` lint exception records that choice rather than claiming
API 37 behavior has been migrated.

### Local gate recovery (2026-11-18)

`python tools/gate.py --backend` returned **GATE GREEN** in **8m05s** and
**9m22s** on consecutive warm `swangle` runs, without retries. All 2,869 JVM,
846 instrumented (zero skipped), and 374 web tests passed; the web production
build, release lint, and disposable Postgres assertions passed. Test setup
now reuses the app's catalogue initialization, avoids redundant permission
grants and semantics queries, and advances fewer decorative animation frames.
The test assertions, emulator viewport, and strict ten-minute ceiling are
unchanged. Cold-boot timing was not verified with the final changes.
Local evidence: `.tmp/gate-readiness.txt` and `.tmp/gate-readiness-confirmed.txt`.

### Whole-app audit verification (2026-11-20)

`python tools/gate.py --serial emulator-5554 --backend` returned **GATE GREEN**
in **8m35s** after fixing caller resolution for rolling lift uploads. The JVM
gate reported 2,907 tests with zero failures; all 869 emulator and 380 web tests
passed, as did release lint, the web production build and disposable Postgres
assertions (including schema 35 patch replay and reset). The emulator run
included a local coverage-map test fixture edit; that edit was not committed
with the audit fixes. Local evidence: `.tmp/gate-rolling-final.log`.

## 4. Supabase schema

The whole schema is ONE file, `supabase/migrations/0001_baseline.sql`. It
installs a fresh project and upgrades any project on schema 31 or later in
place, as one transaction. The hosted project holds real accounts and is
upgraded by applying that same file. A schema change edits only the baseline
(with `add column if not exists`, guarded constraints and any data repair an
older project needs) and bumps the `schema_version()` literal. Since
2026-12-22 no dated patch is added to `supabase/hosted/`; those files are frozen
history. Raise `NEEDED_SCHEMA_VERSION` only when the whole app requires it.
`python3 tools/gate.py --backend` exercises the baseline, the frozen patch
replay, the upgrade from every supported schema and the reset round trip against
real Postgres.

The current baseline returns **37**. The app minimum is **31**. Schema 32
adds feed cards, 33 adds rolling workout-XP rankings, 34 hardens sync and
social writes, and 35 lets each lift tier expire independently in the rolling
standings. Schema 36 adds the production MCP gateway, consent, connection
management and workout draft review. Schema 37 indexes the ranked boards and
imported sessions and bounds workout-history reads. [Self-hosting and upgrade paths](../supabase/SELF_HOSTING.md)

Recorded hosted evidence: the owner applied the schema-32 feed-card patch on
2026-10-30 and the schema-33 workout-XP patch for 1.11. The minified app's probe
returned 33 on 2026-11-12; authenticated sync and recent/lifetime standings were
separately exercised on 2026-11-13 as recorded above. None of this proves every
future authenticated path from a version beacon alone.

For 1.12, the hosted RPC returned schema 34. A disposable-account smoke check
verified password sign-in, repeat workout uploads without duplicates, and
friend-request acceptance. Both test accounts were removed after the check.

To upgrade a schema-34 project, apply
[`2026-11-20-rolling-lift-marks.sql`](../supabase/hosted/2026-11-20-rolling-lift-marks.sql).
The schema beacon confirms the upgrade, not that clients have published the
new marks. Verify that a current client syncs its marks and that recent and
lifetime standings remain distinct. Older clients still publish a single
weekly mark.

To upgrade an approved schema-35 backend, apply the
[production MCP migration](../supabase/hosted/2026-11-22-production-mcp.sql).
Verify the schema-36 beacon and the configured service's readiness before
offering the MCP connection. [Deployment instructions](../server/production_mcp/DEPLOYMENT.md)

**Never paste `supabase/test/reset.sql` into the hosted project.** It is a test-only destructive fixture that deletes every account and runs only against throwaway Postgres during the backend gate.

1. If this release bumps the schema, paste the whole
   `supabase/migrations/0001_baseline.sql` into the Supabase SQL editor once,
   BEFORE the build that needs it ships. It is one transaction and idempotent:
   on any error nothing changes. Confirm with
   `select public.schema_version();`, which must return the new number.
2. Re-run the assertion suite against a throwaway database first if the schema
   changed at all — automated CI is disabled by repository policy, so the local
   assertions are the check that proves the guarantees still hold:

   ```bash
   python3 tools/gate.py --backend
   ```

   That stands up `postgres:16` in Docker, applies the stub and the baseline,
   re-applies it, runs `assert_all.sql`, replays all compatible hosted patches
   and the newest one again, then asserts, seeds data, runs the test-only reset and checks it left nothing
   behind, re-applies the baseline and asserts again. Then
   `tools/test_baseline_upgrade.py` rebuilds every schema from 31 to the previous
   one from git history, plus a project patched the way the hosted one was, seeds
   each, applies the baseline twice and requires a fresh install's exact shape
   with no row lost. It never touches the hosted project. By hand, if you want the steps separately:

   ```powershell
   docker run -d --rm --name ironvellum-docs-pg -e POSTGRES_PASSWORD=probe postgres:16
   # Wait until pg_isready succeeds before applying SQL:
   docker exec ironvellum-docs-pg pg_isready -U postgres
   # PowerShell: stream each file into psql inside the container (no host port or psql install):
   Get-Content -Raw supabase/test/supabase_stub.sql | docker exec -i ironvellum-docs-pg psql -U postgres -v ON_ERROR_STOP=1
   Get-Content -Raw supabase/migrations/0001_baseline.sql | docker exec -i ironvellum-docs-pg psql -U postgres -v ON_ERROR_STOP=1
   Get-Content -Raw supabase/test/assert_all.sql | docker exec -i ironvellum-docs-pg psql -U postgres -v ON_ERROR_STOP=1
   docker rm -f ironvellum-docs-pg
   ```
3. Smoke-test sign-in, a sync, and one friend request against production with a
   dedicated test account before release. The read-only schema probe above does
   not exercise these authenticated flows.

## 5. Backend / Google Cloud Console

1. **OAuth consent screen**: if it is in **Testing** mode, only added test
   users can sign in. Publish it (move to In Production) before non-test
   users get the release. Verify the Android OAuth client's SHA-1 matches the
   release keystore (add the release SHA-1 fingerprint; debug SHA-1 only works
   for debug builds).
2. **Health Connect**: the Google Health Connect API Request form must cover
   the eight declared read data types (steps, distance, active calories, sleep,
   resting heart rate, heart rate, weight, body fat), history/background access
   and the opt-in exercise-session write permission. See
   [the Data Safety answer sheet](PLAY_DATA_SAFETY.md) Q5.

## 6. Play Console

1. **Privacy policy**: the app already links the public HTTPS
   `https://github.com/AlexMollard/Ironvellum/blob/main/PRIVACY.md`
   from Settings > Support. Confirm the identical URL in Play Console App content.
2. **Data safety form**: fill from `docs/PLAY_DATA_SAFETY.md`. Resolve its
   remaining OPEN QUESTIONS first. Deletion (Q1) is answered: Settings → Account
   → Delete my cloud account removes the auth identity and cloud data.
3. **Health apps declaration**: required (App content → Health apps) because
   the app reads health data; a fitness/tracking app falls under the Health
   Content and Services policy.
4. Store listing, content rating, target audience (health app: mind the
   families/ads policies), and upload the signed
   `app/build/outputs/bundle/playRelease/app-play-release.aab` from step 3.


## 7. F-Droid

Ironvellum is live on F-Droid (https://f-droid.org/packages/com.ironvellum.app/).
The fdroiddata recipe uses `AutoUpdateMode: Version` and `UpdateCheckMode: Tags`,
so a release needs no merge request:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` (step 2).
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (500
   characters at most); it is the release note F-Droid shows.
3. Commit, then push the tag `vX.Y` on that commit. F-Droid's update checker
   finds the tag, adds the build to the recipe and builds the `foss` flavour;
   it usually appears within a few days.
4. Store text and screenshots ship from `fastlane/metadata/android/en-US/` at
   the tagged commit, so update them before tagging.
5. Never rename or delete a store screenshot file. F-Droid keeps a screenshot
   that was deleted from the repository (fdroidserver issue 490), so it stays on
   the listing beside the new ones. A new set reuses the existing file names,
   `01-today.png` through `13-languages.png`: overwrite each file in place. If the set
   shrinks, overwrite the surplus names with copies of screenshots you still
   want (a repeat reads better than a stale image) and say so in the commit
   message; removing the file would not remove it from the listing.
   `tools/store_shots.py` seeds the fictional lifter Rowan, grabs the screens and
   frames them. Use an emulator with a Google APIs image: the ATD test image has
   no status bar or home screen. Set its clock to 9:25 so times on screen match
   the 9:30 status bar, and use `adb shell wm size 1080x1814` for the live
   workout so its rest timer fits. Grab that workout again at full height as
   `14-live-workout-tall`, for the README. Then run `tools/social_preview.py`
   (needs Pillow and Chrome), which composes the README images and the GitHub cover
   from the same captures, and upload `docs/images/social-preview.png` by hand under the
   GitHub repository's **Settings → General → Social preview**: committing the
   image does not change what GitHub shows.

### GitHub release with a signed APK

Obtainium can follow the GitHub repository only when a release carries an APK.
The manual **Release** workflow (`.github/workflows/release.yml`) builds a pushed
tag, signs it with the owner's key and attaches it.

1. Once only: keep the keystore from step 1 outside the checkout with a backup,
   then set these secrets on the `release` environment:
   `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`
   and `RELEASE_KEY_PASSWORD`. A keystore made by a current `keytool` uses the
   same value for both passwords. Add yourself as a required reviewer there.
2. After pushing the tag, run the workflow by hand with that tag.
3. F-Droid signs its own build with its own key. Android refuses to update one
   with the other, so say in the release notes that switching source means
   backing up to a folder, uninstalling, reinstalling and restoring. An exported
   archive alone holds no photo files.

## 8. Post-upload

- Internal testing track first; verify sign-in (release SHA-1!), Health Connect
  sync, and a full workout push on a real device before promoting.

Policy references (checked 2026-09-15):
- Data safety: https://support.google.com/googleplay/android-developer/answer/10787469
- Health apps declaration: https://support.google.com/googleplay/android-developer/answer/14738291
- Health Content and Services: https://support.google.com/googleplay/android-developer/answer/16679511
- Health Connect declaration: https://developer.android.com/health-and-fitness/health-connect/declare-access
