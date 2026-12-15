# Database read performance

This is a dated audit of the schema-52 Android implementation and schema-37
backend work. Its measurements remain useful evidence, but the coverage counts
are not a claim about the current source. Re-run the audit before using them as
current coverage figures.

## Coverage

| Surface | What was checked | Result |
| --- | --- | --- |
| Android Room, schema 52 | All 162 annotated SQL statements in 17 DAOs, including 105 reads and 94 distinct read statements. Query plans used the exported schema with 580 exercises, 1,040 sessions and 20,800 sets. | Looking up the previous exercise note now reads the movement's set index once. Session, date and exercise history reads use the existing indexes. Bulk exports, aggregates and full-list observers still read their requested rows. |
| Android cloud | All 59 direct table operations in `CloudSync`, including 28 reads, its 15 RPC call sites and 13 order clauses. Also checked the account profile/handle paths, schema probes and seven MCP repository dispatches. | Feed and per-lifter history use the completion-time index order. Lifetime and shadow boards use indexes on their ranking columns. The friends roster fetches profiles in batches of 50 IDs. |
| Web | Four owner-data methods and 36 social methods covering workout history, snapshots, feed, profiles, social actions, boards and circles. | Feed requests select the displayed columns. A lifter profile's five independent reads run concurrently; its latest-workout page also supplies the exact workout count. Roster profiles use batches of 50 IDs. The shadow board selects its eight displayed fields directly from profiles. |
| Hosted MCP | Fourteen gateway operations, seven MCP tools and seven direct app RPCs. The SQL review included workout history, drafts, authorization, quota/retention reads and access checks. | Workout and cursor lookups use typed UUID primary keys. Each history source contributes at most one requested page before the final merge. Draft and consent-request lookup predicates use their existing UUID indexes. |

## Measurements

These measurements use synthetic data and describe local query execution. The PostgreSQL fixture uses the repository's real row-level policies and a signed-in role for the boards. Its MCP fixtures use two owners.

The reported Android feed failure was also reproduced with bounded, read-only requests against the selected live backend. The SDK's original ten-post request, ordered `completed_at.desc.nullslast`, failed after 8.09 seconds with SQLSTATE `57014` and `canceling statement due to statement timeout`. The same ten-post projection with `completed_at.desc.nullsfirst` returned successfully in 1.52 seconds. No backend permissions or timeout settings were changed. The app's generic refusal message had hidden the timeout's cause.

| Query | Before | After |
| --- | --- | --- |
| Previous note for a movement last trained in the first quarter of five years | SQLite 3.45.1 without planner statistics performed a correlated lookup for every newer workout, taking 111 ms per movement. | SQLite searched `index_set_logs_exerciseId` once and returned the same note in 0.24 ms. With planner statistics the measurements were 0.86 and 0.30 ms. |
| Lifetime XP board, first 100, 2,001 profiles | PostgreSQL 16 examined all 2,001 profiles before sorting. | The descending score index visited 105 profiles to return 100 visible rows. |
| Shadow board, first 100, same fixture | The sorted view examined all 2,001 profiles. | The eight-column profiles query visited 111 profiles to return 100 visible rows. Seven authenticated readers returned the same fields, values and order as the public view for public, private, friends-only and blocked profiles. |
| MCP workout detail, 9,000 completed workouts owned by the reader | Reading the owner's full history and filtering removed 8,999 rows and touched 149 buffers. | A UUID lookup touched three buffers on the original fixture. |
| MCP workout history, a 20-workout page plus one continuation row | The first and later pages each touched 149 buffers and took 3.23 and 2.61 ms. | Two bounded source queries touched five and six buffers and took 0.062 and 0.056 ms. The cursor still compares full-precision completion time and the original source-qualified ID. |

The feed view computes counts and workout-card details from session sets. The Kotlin client sends explicit null placement for descending order. PostgreSQL can use `sessions_completed_idx` when the request orders `completed_at DESC NULLS FIRST`, even though the view also filters out unfinished workouts. The web client already emits PostgreSQL's default descending order. Its smaller projection also lets PostgreSQL skip unused per-workout aggregates.

The five-year read test also exposed CPU work after the titles-ledger query: finding the busiest seven-day window compared every workout date against every other date. The calculation now sorts epoch days once and counts the rolling window with two pointers, preserving duplicate workouts and the inclusive six-day/exclusive seven-day boundary. Its existing 1,500 ms read budget remains unchanged.

## Verification

From the repository root, run `node server/production_mcp/tests/sql/capabilities.test.mjs --native` after installing the SQL test dependencies. The bounded-read case prints query time, shared-buffer hits and index names for fresh, synthetic data. The suite also checks same-timestamp pages across both workout sources, malformed IDs, viewer visibility, stored routine/index parity and repeat application of the upgrade. Run `node --test tools/self_host/test_fresh_schema.mjs` for the guarded installation path.

The Android gate runs the exercise-note query-plan regression against the same SQL that Room executes. The exercise-note behavior tests cover live sessions, recent workouts without a note, blank notes and archive round trips. The cloud order and roster transport tests inspect the requests generated by the Android SDK. The web regression tests check query shapes through a test client. Separate JavaScript SDK probes verified exact-count response handling and the 500-friend request-limit failure and successful batched reads over loopback HTTP. [Local test gate](../AGENTS.md)

## Backend upgrade and remaining limits

Existing schema-36 installations receive the database-side changes when their operator applies schema 37. The current baseline includes the same definitions for new installations. Applying the patch twice preserves the indexes and routines. The schema beacon, read permissions and upgrade instructions are in the [self-hosting guide](../supabase/SELF_HOSTING.md).

The client projections retain older supported backend compatibility: all eight Muster fields exist in the schema-29 view, and all 23 web feed fields exist in the schema-32 view. The core schema-31 and Friends schema-32 minimums remain unchanged; schema 37 supplies the additional database performance improvements.

Ranked boards return at most 100 visible users. A reader with few visible profiles can still require many permission checks. Rolling workout-XP rankings aggregate visible workouts within seven days. Inbox reads consider the eligible events in their 30-day window before returning 100. Reaction and blocked-user lists can sort the rows for a single workout or owner. The friendship, lift-board, block and mute queries still inherit the backend response cap, commonly 1,000 rows. Batching the subsequent profile lookups preserves the rows returned by the roster query. Web owner history paginates all workout metadata for calendars and adjacent-workout navigation. The social feed's timestamp-only continuation and the per-workout set limit also retain their existing behavior.
