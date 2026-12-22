# Changelog

What changed in each release, grouped by what you will notice. The short version ships with the app
store listing; this is the whole list.

## Unreleased

### Programs and planning
- Save several training programs, each with its own routines and schedule, and switch between them on Train. Existing routines move into a starter program.
- Schedule a routine on more than one day of the week. Today, reminders, widgets and weekly coverage all follow it.
- Plan a mesocycle for a program: choose how many weeks it runs, set each week's sets, rep range and reps left, and pick the deload weeks. A finished cycle can be repeated or restarted.
- Deload one workout or the rest of the week without editing the routine, or begin a planned deload workout at full strength. Deload workouts don't count toward records or progression.
- Add reverse pyramid sets, with the load drop and added reps you choose; the sets still to come adjust to what you actually lifted.
- Build a routine or weekly plan from one page of rows instead of steps and pop-ups. A one-off workout no longer needs a day.
- Suggest Door Sheet Row and Towel Row only when you say you have a sturdy door.

### Live workouts
- Rework the live workout as plain rows, with the open exercise marked by a green bar and the rest under Up next.
- Swap an exercise for another during a workout, and hold and drag an exercise to reorder it.
- Edit any set still to come without logging the ones before it, and fold the open exercise by tapping its name.
- Ask how hard a set was once, in plain words, and stop the undo bar covering the last rows.
- Show one finish bar when a workout has no working sets.
- Keep live workouts and edited pending set values when starting another workout or restoring a full or cloud archive.
- Restore running rest and timed-set clocks after process death, and retry automatic workout resume if startup navigation is interrupted.

### Strength score
- Score each set against a strength standard for that movement, your bodyweight and your sex, so the same standing earns the same points on any lift.
- Count bodyweight only on movements that lift it, and pay less for sets beyond the fifth of one movement in a workout, so easy volume no longer inflates the score.
- Rescore your past workouts with the new formula, and again if you change your sex in your profile. Past scores and your lifetime strength can go up or down.
- Leave profiles still on the old formula off the strength board until their app updates.

### Finding exercises and progress
- Search any exercise from the top of Stats → Training and go straight to its progress page.
- Filter the exercise picker by any of 27 muscles, on a body figure or by name, and see what each match does for them.
- Make the picker's filters look like buttons, with clearer gaps between groups.

### Social
- Show the feed, workouts, inbox and boards as plain rows, with a drawing of the lead movement beside each feed post.
- React to comments, and get an inbox notice when someone reacts to yours.
- See who reacted to a workout, and tap your own reaction again to take it back.
- Switch between Training, Lifts and The Veil on one Board tab.
- Move Remove friend, Block and Report into one menu on a friend's profile.

### Look and feel
- Restyle the warm-up, cool-down, skill and progression screens to match the rest of the app, with a large timer while a warm-up runs.
- Open the Veil from Today's level tile instead of a block of its own; Today shows a notice only when something is waiting there.
- Show planned loads on Today, and mark deload weeks in amber.

### Imports and fixes
- Import newer Strong CSV exports, including semicolon-separated files that state their units, and keep workout notes and RPE with the right sets.
- Fix a crash when opening the rest timer sound on phones without Android's sound settings page.
- Stop a mastered technique showing +0 XP, and its log saying No attempt yet above listed attempts.
- Keep avatar initials readable after switching between light and dark.

### Self-hosting
- Set up Supabase, the web dashboard and automatic HTTPS with one command.
- Install or upgrade your own backend with one file: `supabase/migrations/0001_baseline.sql` now upgrades any project on schema 31 or later in place, as one transaction, instead of a chain of dated patches.
- Comment reactions need schema 39 and the new strength board needs schema 40. The app's minimum is still schema 31.

## 1.14

### Units and activity logging
- Show and enter weights in pounds and body measurements, running distance and training figures in imperial units when the user chooses imperial; switching back to metric preserves the original data.
- Use truthful duration, distance, attempts, hold time and grade figures for running, swimming, cycling, climbing, yoga and other sports throughout logging, history, recaps, sharing and the web feed.
- Start activity timing from zero, support exact minute-and-second values, edit completed workout duration, and preserve those figures through archives and cloud sync.
- Let custom exercises keep their selected logging metric and require an explicit catalogue mapping for imported activities.

### Optional backend
- Add the schema-38 activity metric contract while keeping older activity rows readable through legacy-shape inference.
- Preserve metric, grade and explicit duration data in web and hosted MCP workout details, and reject unsupported web schema versions clearly.

## 1.13

### AI training
- Preview and share completed training with a compatible AI app, with an optional question, or save the raw training file.
- Include completed workouts, recorded sets, saved workout targets and preparation choices in the training export.
- Open a workout draft file or paste a draft, choose a movement for unrecognised exercise names, and edit its name, sets, reps and weights before saving.
- Save reviewed AI workouts as unscheduled saved workouts, without changing training history or duplicating repeated imports.
- Keep phone AI sharing and workout imports available without an Ironvellum account or hosted service.

### Social, training and reliability
- Fix Social feed timeouts as shared workout history grows, and keep both profile action buttons the same height when their labels wrap.
- Load friend profiles in batches to avoid oversized requests, and speed up profile, ranking and workout-history reads.
- Look up previous exercise notes and calculate busy-week training totals more efficiently.
- Give social notifications descriptive event headings in every language, and respect hidden lock-screen lifts when rest finishes.
- Update Android build and Compose dependencies and compile against SDK 37.1.
- Load the Social feed in smaller pages and show its cached cards while refreshing when you return.
- Show the estimated finish time in a running workout, using your phone’s clock format.
- Put Inbox and your training profile in the Social header, keep the bottom navigation in comment threads, and use icons for reactions and sending comments.
- Give Circle its own refreshable screen and preview which workouts friends can see, without implying other profile details are private.
- Keep Inbox and ranking selections when returning to Social. Declining an old request no longer removes an accepted friend on Android or web.
- Show friend-list errors and pending comment sends, and leave reaction counts blank until they load.
- Keep the author's name when opening a public workout from the feed.
- Open replies on shared workouts from the web Inbox, and stop old removal notices from opening your current Circle.
- Keep reaction and comment counts accurate through refreshes, failures, and the handoff from Feed to a workout.
- Keep friend names and status consistent after sending or answering a request, and distinguish recent profile stats from totals.
- Keep prescribed minutes and distance when starting an activity, and prevent a crash when a workout exercise contains only warm-up sets.
- Make Optimise change only the intended exercise entry and restore set schemes and supersets on Undo.
- Preserve device-only notes on cloud restore, exclude conversion archives from Android backup, and explain private cloud sync before importing workouts.
- Keep Health Connect weigh-ins on their original dates and retain cached readings when just one provider read fails.
- Keep progress photos in the intended week, clear app-owned camera originals after import, and flag missing photos in folder backups.
- Restore custom exercise definitions with their archive, handle unreadable import files, and use a new exercise’s logging unit straight away.

### Optional backend
- Add an explicit backend-free FOSS build and tools for running a private Supabase backend on your own computer.
- Keep cloud sync and social features optional, and isolate saved sign-ins when switching accounts or backends.
- Add scoped training-read and workout-draft support for an optional hosted MCP service, with explicit consent and phone review. Deploying and configuring that service remains an operator choice.
- Keep existing released clients compatible with backend schemas 36 and 37. Schema 37 adds ranking and imported-history indexes and bounds MCP workout reads.

## 1.12

### Backups and sync
- Keep each workout's identity through a restore, so a restored history updates its cloud copy instead of uploading a second one; workouts the restore removes leave the cloud too.
- Rebuild lifetime strength on restore, including cloud restores that carry no weigh-ins.
- Back up favourite exercises; older archives leave this phone's favourites alone.
- Take each archive from one consistent snapshot, so a workout sealed during a backup cannot be saved without its XP.
- Let the daily background sync wait for the saved sign-in, so workouts missed offline still reach the cloud when the app stays closed.
- Sign out of the old account when switching backends, and clear the saved sign-in after deleting the cloud account even when the network drops.
- Split the oversized sync coroutine while preserving upload order, retries and non-fatal failure handling.

### Training record
- Keep 0 kg on assisted machines when amending another set of a finished workout.
- Never change a finished workout's modifiers from a save that raced the finish.
- Refuse a CSV import that ends inside a quoted note instead of silently dropping the rows after it.
- Give fatigue-panel muscle rows 24dp touch targets without making the normal-size sheet scroll.
- Give audible rest alerts a two-note chime and a shortcut to Android’s sound settings. Existing installs can opt in without losing their previous alert settings.
- Check off individual warm-up sets in an inline checklist or one shared checklist for the whole superset. Finished workouts show which warm-ups you completed; checkoffs don’t affect working-set progress, rest timers, or XP.

### Backend (schema 34)
- Reject workout dates before 2000, which could break other lifters' feeds, and bound per-workout XP and the weekly XP board.
- Measure cloud backups by their real size.
- Keep a circle's settled weeks after its last member leaves, so earned bonuses can still be collected.
- Serialize ally-request, remark, report and circle-code limits so simultaneous requests cannot pass them.
- Assert that accepting an ally request cannot rewrite who it is between.
- Apply `supabase/hosted/2026-11-17-hardening.sql` to existing projects; the app's minimum schema is unchanged.

### Maintenance
- Make the local gate accept and replay migrations by the same idempotent/immutable rule as CI.
- Run independent web and backend checks alongside Android, keeping every failure, test-count check and the ten-minute ceiling in one verdict.
- Cut repeated instrumented UI setup and animation settling without removing test assertions or changing the gate budget.

## 1.11

### Maintenance
- Refresh setup, self-hosting, upgrade, translation, privacy and release documentation against current code; label historical plans explicitly.
- Use one session-set projection for live logging, history and exports, preserving their existing ordering and recorded fields.
- Render worked front/back body maps through one shared web component, keeping layout, labels and keyboard access unchanged.
- Share social-screen notice construction while preserving each screen's existing live-region role.
- Share assisted-machine estimated-max arithmetic while retaining each history and records view's existing eligibility and bodyweight rules.
- Share top-set narrowing while retaining each consumer's existing grouping, eligibility and fallback sets.
- Share live-set persistence and figure propagation without merging rep, hold or activity validation.
- Share routine-entry projection between observed routines and exports, preserving preparation choices and entry order.
- Share set reindexing after removals without changing last-set protection, undo indices or sibling read timing.
- Make the SDK-pause recovery regression use a normally expiring session, avoiding a race with immediate token refresh while retaining background-recovery checks.
- Run exercise-sheet fit regressions in a real 411×891dp dialog viewport on larger emulators, keeping no-scroll checks and restoring the previous text-size setting.
- Complete locale-specific plural forms and validate placeholders in categories English does not use.
- Size sheets from the current window and retain checked preference commits during backup restoration.
- Keep adaptive launcher art without obsolete pre-Android-8 fallback icons.
- Update Android tooling and dependencies, and make release lint fail on warnings.
- Keep the web bonus-list read-only regression independent of the host's date format.
- Fail the local gate when it reaches its owner-approved ten-minute budget instead of reporting an over-budget run as green.
- Keep human screenshots opt-in and synchronize instrumented interactions without removing layout, timing or pixel checks.
- Use virtual coroutine time for profile-retry checks without changing SDK retries.

### Rolling workout XP
- Rank the Training board by workout XP earned in the rolling last seven days, with Lifetime XP still available in the metric picker.
- Count completed, visible workouts by completion time, including workouts synced later. Skill claims, circle bonuses and imported workouts do not count toward this board.
- Keep recent and lifetime standings separate when changing metrics, accounts or backends; refresh retained standings and invalidate visibility-sensitive caches after relationship changes.
- Only describe you as alone on the board when you are actually the sole ranked lifter.
- Require the optional schema 33 hosted update for recent rankings; existing sync and lifetime rankings remain available on older supported backends.

### Skill paths
- Attach prerequisite connectors to skill discs and move cross-path requirements into separate, tappable links.
- Use the exercise artwork, form and fatigue sections in skill details, while retaining mastery standards and claim controls.
- Include eligible workout sets automatically in skill attempts and progress, alongside separately labelled practice; keep loads, hold durations and variations without duplicating practice or awarding XP.
- Keep skill names and prerequisite captions at a 12sp base size that respects system text scaling, instead of shrinking labels to 8sp.
- Give large text wider cells and enough row height for every measured line; keep nodes and prerequisite routes within the graph when fewer columns fit.
- Explain the Roman-numeral difficulty tiers on every open path.

### Training preferences
- Separate progression settings from routine-generation goals, explaining where Skills and Mixed are chosen without changing existing progression behavior.

### Rest times
- Set compound and isolation rest defaults or override an exercise in its workout settings; turn a custom value off to use the underlying default again. Top-set rest remains separate.
- Use custom rest in rule-based workout estimates; estimates based on your measured pace still reflect that history.
- Keep an exercise's rest override when renaming a custom exercise; remove it when the unused exercise is deleted.
- Keep compound rest defaults out of timer-free custom activity estimates, and use each block's separate top-set rest in the live time remaining.
- Translate custom rest controls and descriptions in all seven supported UI languages.

### Weight units per exercise
- Choose App default, kg or lb from an exercise's About page or its unit dropdown while logging a workout.
- Keep each exercise's choice across variations, workouts, app restarts and local or cloud backup restores. Explicit kg or lb stays pinned when the app's default changes.
- Use the chosen unit for load entry, plate steps, plans, history, records, workout sharing and the web viewer. Recorded kilograms, scores and XP stay unchanged; workout totals still use the app default.
- Show the app-default equivalent beside exercise weights whenever their chosen unit differs, such as 100 lb (45.36 kg), without adding conversions to numeric inputs or duplicating matching units.
- Reject out-of-range worn-load entries instead of displaying a value that will not be saved.
- Choose per-exercise units for weighted timed activities such as Weighted Skipping.
- Preserve the chosen unit in PR chips when a custom exercise name contains spaced dots.

### Exercise details
- Show an exercise's previous note only when its most recent completed workout had one; do not revive older notes after an unannotated workout.
- Open a custom exercise's About page from the picker without a crash, then use Edit to change or delete it. Exercises already in use remain protected to preserve their history.

### The Veil
- Bank earned essence once when returning to Today, resetting the full-strength countdown without opening the Veil; preview ticks never collect again.
- Update inscription affordability from live projected essence rather than the last banked balance.
- Start the Veil's accrual clock at app startup, so the home bar and essence can update without first opening the Veil.
- Repair missing clocks on older installs and restored backups without collecting rewards, resetting an existing away interval or changing banked essence.

### Strength Rank
- Separate current standing, pattern-specific next lift and skill targets, and the calculation guide into focused pages.

### Notifications
- Check social activity when signing in, returning to the app or allowing notifications, rather than waiting for the next background poll.
- Keep pending social alerts when permission is denied or posting fails; retry temporary connection failures without repeating already-delivered activity.
- Ignore replies from a previous account or backend, and keep existing inbox history silent when first establishing a notification baseline.
- Catch up a due weekly recap after returning or granting notification permission, within its existing 24-hour window, without duplicate alerts.
- Retry failed evening reminders and weekly recaps twice with exponential backoff, while preserving cancellation and the next scheduled occurrence.
- Keep valid social events available when an inbox row contains an invalid or out-of-range timestamp.
- Keep sign-in, restored profiles and privacy changes tied to the current account; cancellation and overlapping requests no longer leave account controls stuck busy or revive a signed-out session.
- Wait for authentication startup before importing saved sessions or signing in, preventing a startup race from making restored accounts disappear.
- Keep inbox unread counts accurate when refreshes and read acknowledgements overlap; isolate cached social data by account and backend, and recover cancelled inbox loads with a working retry.
- Resume background social requests without waiting for the app to reopen; renew expired credentials before querying and preserve retryable session-storage and refresh failures.
- Remember completed authentication setup through startup storage failures, so a background retry does not wait for the app to reopen.
- Retain valid sign-in sessions when a profile read temporarily fails, allowing the profile to recover without entering credentials again.
- Run a fresh notification check when signing back into the same account, even within the polling throttle window.

### Social screens
- Clear previous-account friends, circle and board snapshots when the account or backend changes; ignore late responses and obsolete actions instead of showing another account's social state.
- Make pull-to-refresh fetch a fresh feed immediately rather than waiting for the read cache to expire.
- Keep feed pagination on the refreshed cursor so an older in-flight page cannot skip workouts; preserve pending reactions when posts move between pages.
- Reconcile posted and deleted comments with delayed reads without losing earlier thread history or bringing deleted comments back.

## 1.10

### Warmups, stretches and cooldowns
- Save reusable warmup and cooldown routines, including stretches, or choose suggestions based on the workout's working exercises.
- Follow gallery movements with rep targets, timers, rounds and both sides or directions. Timed units advance automatically with sound/vibration cues following your alert setting; changing exercise gives five seconds to get ready. Rep targets still use manual completion.
- Keep the screen awake while warmup, cooldown or hold timers run in view, using the existing Keep screen on preference. Paused preparation and read-only previews release their screen-awake ownership.
- Resume preparation after leaving, rotation or restarting the app. Recover malformed saved timers and count unfinished units as skipped when finishing early.
- Legacy warmup exercises share one guided warmup. Preserve the running workout's saved warmup when replacing routines, including repeated exercises with different targets.
- Start cooldown from the final workout summary without changing working sets, XP or rewards.
- Show preparation start failures in place, with retry and no premature navigation.

### Workouts and imports
- Import Strong, Hevy or FitNotes history and optionally save the latest session of each selected workout as a reusable workout. Re-importing does not duplicate history, saved workouts or XP.
- Open an exported CSV from Android's share menu, or save a past workout as a new editable workout, without changing its history or rewards.
- Preserve recorded climbing attempts and top/back-off rep and load summaries in copied workouts, including unweighted bodyweight back-offs and their editable fixed-zero setting.
- Recover the saved workout summary after a restart without replaying awards; Share, Done, photos and routine-update offers remain available.

### Assistance and load fixes
- Recognise reduced assistance as progress and a PR on assisted pull-ups, chin-ups and dips. Use more support for easier back-offs and drops.
- Do not count machine counterweights as weight lifted. Bodyweight-aware records use bodyweight minus assistance; weighted bodyweight exercises use bodyweight plus added load.
- Keep imported machine-assisted exercises separate from plain bodyweight exercises, preserving their recorded support.
- Keep unknown support distinct from explicit zero when typing, stepping, reviewing sets, inspecting records and sharing workouts. Share the least assistance and the rating from that same set.
- Repair existing assisted strength scores, including computed zeroes, without changing training logs or banked XP. Preserve the entire existing score when assistance is unknown, and retry pending repairs when a weigh-in is added, corrected, synced or restored.
- Avoid added-load formulas for assisted starter weights and warmup ramps, and avoid extra five-pound assistance steps caused by gram rounding.
- Respect per-dumbbell equipment limits for paired lifts in the workout editor.
- Exclude hidden activity-only reps and invalid negative external weights from lifted-weight totals without deleting imported entries.
- Label assistance explicitly in Android and web records. Use workout-start bodyweight for web best-set calculations without shifting chart dates.
- Complete assistance labels and instructions in all seven translated UI languages.

### Exercise details
- Show larger, full-width artwork, with equipment and last-workout facts underneath instead of squeezing the drawing into a thumbnail.
- Require a dumbbell pair for decline dumbbell presses and two-dumbbell skullcrushers; correct skullcrusher and machine-assisted pull-up instructions.
- Create and edit custom exercises with compact summary rows and focused pickers for exercise type, logging format and equipment. Equipment changes can be applied together or cancelled.
- Select main and supporting muscles on a full-width body diagram or by name in a searchable list, with explicit role controls that adapt to narrow screens and large text.

## 1.9

### Photos
- An optional "Add a photo" step after a sealed workout, once a day and skipped in one tap. The
  photo shows on the workout and can be replaced or removed there.
- Body > Progress photos: a front, side and back pose each week on a day you choose, a reminder on
  Today that day, and a compare view with one photo and a draggable divider between two weeks.
- Photos stay on the phone, with no camera or storage permission. They are not synced to the
  cloud, and they ride along in the weekly backup folder.

### Training
- The effort of your last set is asked above slide to seal, so you rate it before you finish.
- Muscle fatigue: a per-muscle estimate shown on a body heatmap, with a Most worked list and the
  cause behind each muscle. A Muscles card on Train opens muscle fatigue and weekly coverage.
- Today can offer Keep, Lighten or Swap for tired exercises, or another routine or rest. Turn it
  off in Settings > Training (Fatigue advice). The exercise picker marks tired muscles.
- Variations are kept apart: each variation has its own last set and progression history. The
  plain version is called Standard everywhere, and a tapped variation opens on its own lift page.
- Sixteen new variation deeds, and sets past 12 reps count as 12 in the estimated 1RM.
- Weight added to the body shows a plus, a harder or easier arrow marks each modifier chip, and
  two-dumbbell lifts show the load per dumbbell.
- Modifiers only appear where they make sense: deficit on handstand push-ups, and elevated and
  incline on inverted rows. Past sets can be converted onto the dedicated exercise.
- The last five workouts are listed under Recent on Train, and a routine's movements open their
  exercise sheet.
- The exercise sheet is redrawn as About, Form, History and Fatigue pages that each fit without
  scrolling. About says why to do each of the 584 movements and when to pick it, with both sides of
  the body; Fatigue shows each muscle's recovery, picked on the figure or the list.
- A catalogue check corrected muscles, gear, one-sided flags and load factors across the library.
  Bear crawl, crab walk, mountain climber, plank jack and flutter kick are now timed.

### Languages
- Spanish, German, French, Portuguese (Brazil), Japanese, Korean and Simplified Chinese, with
  themed names in each. The translations were produced with AI and checked
  against per-language term tables.
- Numbers follow the app's language, with a decimal comma and local thousands separators where
  that language uses them. Weights accept a comma or a point when you type them.
- Deed names and descriptions, the why-do-it text and the exercise guides are still in English.

### Web dashboard
- Sign in at alexmollard.github.io/Ironvellum to read your training on a computer: overview,
  workouts, lifts, trends and routines, with your body figure, deeds and charts with tooltips.
- A friends feed with reactions, comments and reports, an inbox, boards, and your group with the
  keeper actions. Mute, block and report work from a lifter's page.
- Your own training is private to you; logging and editing stay in the app.
- Copy a workout as plain text from its page or its row in the workout list.
- A light and dark theme and the Themed names choice from an Appearance menu, and a plus on Lifts
  records for weight added to the body.
- Whole rows and cards are one click target, and focus follows navigation.

### Look and feel
- Most buttons are now raised neutral buttons, with an icon on Back and the photo
  actions.
- The light theme is redrawn as Vellum, with readable small text and chart ink. Charts use a
  checked colour palette and thinner marks.
- Wide screens centre the app, and expanded screens show paired panes.
- Boards are cards that each open their own screen.

### Your data and Play
- Backups include your portable settings.
- A Privacy policy link in Settings > Support, and the Play data-safety notes cover heart rate
  and background reads.

### Fixes
- Opening the app after it was closed mid-workout no longer crashes on the way back into the
  workout. Shortcuts, widgets and notification taps wait for the app to be ready the same way.
- The elevated pistol squat sits after the pistol squat in the Legs line: it is a deficit
  pistol, deeper and harder. The airborne squat now follows the box pistol squat.
- The exercise sheet lists each board once, at the highest rung the movement counts for.

## 1.8

### Look back
- A weekly recap every Sunday at 19:00: workouts, records, muscles trained and your streak. The
  notification shows no numbers on the lock screen. Open it from Today (Monday to Wednesday) or
  Stats, and share it as an image card.
- A month and year in review: your best week, lifts gained, most-trained muscles, volume and a
  calendar, with a share card. It appears on Today in the first week of a month and is listed in
  Stats > Training > Recaps.
- Every exercise sheet has a History tab: each past session, your best set and the estimated 1RM
  trend, filtered by variation.
- Trend charts draw a dashed recent average over the last two weeks, body weight adds a smoothed
  trend, and each chart labels its high and low on the left edge.

### Outside the app
- Home-screen widgets: "Today" and "Streak & week", in two sizes each, on a tinted glass
  background that follows your theme and accent.
- A live workout shows on the lock screen and status bar as an Android 16 Live Update, with set
  progress and the rest countdown. Older Android gets an improved notification.
- Start today and Resume shortcuts on the app icon, and a Quick Settings tile. Settings > During a
  workout > Lock screen and shortcuts.

### Training
- Workouts start on exactly what your routine says. When you are ready for more, the app suggests
  it, and accepting comes with Undo.
- The same movement listed twice in a routine stays two exercises, each with its own sets and
  modifiers.
- Bodyweight estimated 1RMs count your body weight across the catalogue: push-ups, pull-ups,
  dips, rows, split squats, lunges, step-ups, calf raises and pistols, with or without a vest.
- One celebration at a time after a workout: the level-up no longer covers the XP screen.
- Today's card fits more: short exercises share a line and the routine name stays on one line.

### Health Connect and your data
- Save finished workouts to Health Connect (opt-in).
- Health Connect syncs whenever you come back to the app, not only at launch.
- Resting heart rate is worked out from your heart-rate readings when no resting value is logged.
  Allow heart rate in Settings > Health Connect.
- Weekly automatic backup to a folder you choose, keeping the newest five.

### Look and feel
- A light theme, with a System, Dark or Light choice.
- The system font size is respected everywhere, up to 200%.
- Tabs change with a short, slow swipe, and the collection screen swipes too.
- Tap targets are at least 48dp, and sets with no load read "BW" everywhere.
- Fast on long histories: rescoring XP over 450 workouts went from 4 s to under 0.1 s.
- All screen text lives in string resources, ready for translation.

## 1.7

### Your words, your setup
- Plain gym words are now the default: workout, routine, weekly plan, PR, streak, history, stats,
  friends. The fantasy names are one switch away in Settings > Appearance (Themed names). Updating
  keeps whichever you had.
- The reward layer keeps its names in both modes: deeds, rank titles, crests, relics and the Veil,
  each with a one-line explanation the first time you meet it.
- A new first screen, "Make it yours": pick plain or themed names (with a live preview), kg or lb,
  and your accent colour before setup starts.
- Setup asks how you rate effort (reps left or RPE), no longer preselects your sex, and lets you go
  Back from step 1.
- Skipping setup asks for your name instead of quietly naming you, and scores that depend on sex wait
  for you to choose one instead of assuming.
- Height and weight are entered together in one sheet; logging weight is still one tap on Stats.
- A new welcome screen, and the app opens straight onto a fully loaded Today with no half-drawn frame.

### Plan
- The plan builder is rebuilt as three steps that plan around effort: hard sets with reps in reserve,
  a weekly floor for every muscle, and a cap so none is buried.
- Training days are spaced for recovery, and the week fits the session length you set.
- Every slot offers three ranked suggestions, and each improvement can be ticked on its own.
- Weekly coverage flags heavy and short muscles, Optimise fills the gaps in a tap, and its warnings
  count only the muscles a lift trains directly.
- New plans start loaded lifts on sensible weights from your bodyweight and level, not 0 kg, and so
  does an exercise you add to a routine or mid-workout.
- A new routine asks which day it goes on; routines with no day are flagged.
- Create your own exercises, with their muscles and gear.

### Sets
- Set schemes per lift: straight sets, a top set with back-offs, drop sets, or your own mix.
- A redesigned Sets sheet: the scheme drawn as bars you can read at a glance, then one card per set
  role with compact steppers.
- Rep ranges with double progression: hit the top of the range, then the load goes up.
- "Reps left" targets read as one range in plain words ("Stop with 0-1 reps left").
- Back-offs fill in from the top set, scale with the share of bodyweight a lift moves, and round to
  the weights you own.
- Warm-up ramps for loaded lifts, and warm-up exercises in a routine that never count toward stats.
- Bodyweight lifts read "BW" or "+10 kg"; set notation is "3 × 5" everywhere.

### Live workout
- Supersets, in the routine editor and live.
- Rate each set by reps in reserve or RPE, including the last set and after the rest runs out; the
  question sits under the exercise it is about.
- Hold timers with a get-ready count and an adjust step, and a distance stopwatch.
- Rest controls on the lock screen, a pocket lock, keep-awake and tick haptics.
- When you finish, keep today's changes in the routine: loads, reps, exercises you added and new
  supersets, each ticked on its own.
- The notifications notice stays put under the header, and the app explains notifications before
  Android asks.
- Many layout fixes: Plates in the card header, steady underlines under the numbers, no stray gaps.

### Gear
- Weighted vest and dip belt, each with its own load steps.
- A plate calculator that finds every exact build, and a kg or lb setting.

### Exercises
- 575 movements, every one redrawn at one line weight.
- New: tuck front lever row, front lever row, hanging oblique knee raise, and a single-leg chain from
  step-ups to the cobra squat.
- Inverted rows and Australian pull-ups count as possible with dip bars.
- Records, PRs and progression are kept apart per variation: an archer or deficit set is not mixed
  with a flat one.
- FitNotes joins Strong and Hevy as a CSV import source.

### Progress and rewards
- XP is rebuilt around effort, with a full-screen reveal before the summary.
- A lift's PR, its chart, the Stats board and the live "New PR" tag all use the same rule (best
  estimated 1RM), and "New PR" only shows when your latest workout beat the rest.
- Imported workouts tick their day on Today's week strip.
- 28 crests with perks to collect and wear; friends see the one you wear.
- The Veil is rebuilt around relics in houses with set bonuses, echoes that lift the essence rate,
  and a first-visit guide.
- Deeds, seals, relics and crests share flat metal tiers.

### Look and feel
- Setup, Friends, Inbox, the Leaderboard and your profile are restyled.
- System back matches the in-app back everywhere.

### Fixes
- Sync no longer fails when some workouts have titles and others do not.
- Info and favourite buttons work anywhere in a long exercise list.
- Sign out asks first.
- Plan builder fixes for load, caps, ordering and gear.
