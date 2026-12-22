# Features

Everything Ironvellum does, by area. The words are the plain ones; [GLOSSARY.md](GLOSSARY.md) lists the themed names.

## Getting started

- **Make it yours:** pick plain or themed names, kg or lb and an accent colour
  before anything else. Dark, light or follow the system, and the system
  font size is respected up to 200%.
- **Setup** asks who you are, your equipment, what you are chasing and how you
  rate effort (reps left or RPE), then builds an editable weekly plan from the
  real catalogue, starting loaded lifts on sensible weights. Skip it and build
  your own instead.
- **Today** is one status page: the routine your plan puts on today, your
  level, streak and Strength Rank, and the way into the Veil. Swipe between
  days. The "Today" and "Streak & week" widgets put it on your home screen.

## Planning

- **The plan builder** (the Forge, in themed names) builds a week in three
  steps around effort: hard sets with reps in reserve, a weekly floor per
  muscle, a cap so none is buried, days spaced for recovery and a session that
  fits your clock. Each slot offers three ranked suggestions.
- **Weekly coverage** shows the hard sets each muscle gets against its target,
  short muscles first, and **Optimise routines** fills the gaps in a tap.
- **Set schemes per lift:** straight sets, a top set with back-offs, drop sets
  or your own mix, drawn as bars in the Sets sheet so you can read the plan at
  a glance. Rep ranges progress by double progression, and back-offs fill in
  from the top set and round to the plates you own.
- **Warm-ups:** ramps for loaded lifts, and warm-up exercises in a routine that
  never count toward your stats.
- **Guided warmups and cooldowns:** reusable routines, workout-based suggestions or None,
  separately attached to each saved workout. Edit copies of full-body, upper-body and lower-body
  starters using existing gallery movements. Timers include five seconds to get ready; rep targets,
  rounds and both sides or directions are tracked separately. Timed units advance automatically;
  complete rep targets manually, or skip a unit.
  Progress survives rotation and app restarts. The final workout summary offers cooldown after
  awards, without adding sets or changing XP, strength or rewards.
- **905 exercises**: 584 movements with info sheets covering why to do them and
  when to pick them, muscles on both sides of the body, instructions, history
  and fatigue. Exercise illustrations are shown where available.
  Then 321 variations of them (deficit,
  archer, one-arm, incline, assisted and their combinations), each with its own
  records and progression. Add your own exercises with their muscles and gear.

## Training

- **Live workout.** One exercise open at a time and a docked action bar.
  - Log a set in a tap; a load or rep count you change carries to the later
    sets.
  - Rate effort by reps left or RPE, asked under the exercise it belongs to.
  - Rest timer with -15 s and +15 s, a suggested maximum and lock-screen
    controls; a pocket lock, keep-awake and tick haptics.
  - Supersets, hold timers with a get-ready count, and a distance stopwatch.
  - A plate calculator that finds every exact build, weighted vest and dip
    belt loads, kg or lb.
  - Notes per exercise, Undo on removal, and continue a workout you left.
  - Follow it from the lock screen (a Live Update on Android 16), and start
    or resume it from an app shortcut or a Quick Settings tile.
  Wear OS controls are not shipped; an isolated companion prototype is under investigation.
- **Progression is a suggestion.** A workout starts on exactly what the
  routine says; when you are ready for more, accept the suggestion or undo it.
- **When you finish**, tick which of today's changes go back into the
  routine: loads, reps, added exercises and new supersets. Edit a finished
  workout later, or delete it.

## Progress

- **Scoring by standard.** Each set is measured against a strength standard for
  that movement, your bodyweight and your sex, so the same standing earns the
  same points on any lift. Bodyweight counts only where it is lifted, and sets
  past the fifth of one movement pay less. The method is in
  [Strength score v4](STRENGTH_SCORE_V4.md).
- **PRs that agree everywhere:** a lift's page, its chart, the Stats board and
  the live "New PR" tag all use its best estimated 1RM.
- **XP, levels and Strength Rank**, built from your best marks on pull, push
  and legs, with XP earned by effort.
- **Stats** charts body (weight, body fat, BMI, FFMI), training (lift records
  and a calendar) and daily measurements, with a recent-average line and a
  smoothed body-weight trend. Every exercise has a History tab.
- **Recaps:** a weekly recap every Sunday, and a month and year in review,
  each with a card to share.
- **Bodyweight lifts count your body.** An estimated 1RM for push-ups,
  pull-ups, dips, split squats and the rest includes the share of your body
  weight the movement lifts.
- **Health Connect** (optional) reads weight and heart rate, syncs whenever
  you return to the app, and can save your finished workouts.
- **126 skills** on progression paths (pull, push, handstand, lever, planche,
  rings, legs, core, mobility and the barbell ladders), each gated on the one
  before it with a written standard, and **121 deeds** to earn.
- **Progress photos:** an optional photo after a workout, once a day, and a
  front, side and back pose each week on a day you choose, with a compare view
  between two weeks. Photos stay on the phone and ride along in the weekly
  backup folder; they are never synced.
- **Share a workout** as plain text in the shape of a Wordle grid: a row per
  movement, a square per set, a trophy on a record set. No link, no image.
- **The Veil:** recent training drives your essence rate, with bonuses from skills,
  echoes, relic houses and your worn crest. By default, output stays full for 24 hours,
  tapers over the next 48, then continues at 10% until the absence reaches a cap of
  72 effective hours of work. House and crest perks can alter those defaults.
  Earn inscriptions on level-ups or buy them with essence; draws award echoes,
  relics or crests. Returning to Today banks accrued essence automatically.
  **28 crests** are worn for a small Veil-only perk and shown to your friends.

## Friends

Optional, and only with an account.

- Add friends and read their feed, with kudos and comments.
- Form a **group** of 2 to 8 with a shared weekly goal.
- **Leaderboards:** lift standings, lifetime XP, rolling seven-day workout XP
  and lifetime Veil essence. Recent workout XP excludes imported workouts and
  non-workout bonuses, and needs backend schema 33.

## Your data

- Everything is stored on the phone first.
- Export a full JSON archive or a CSV of your workouts, and import the archive
  again. A weekly automatic backup to a folder you choose keeps the newest
  five.
- Import Strong, Hevy or FitNotes CSV history from a file or Android's share menu.
  Optionally save selected workouts for future training, using their latest
  session. Re-importing skips existing history and previously imported workouts.
- Save any completed workout as a new editable workout. This copies its
  exercises and supported targets without changing history or awarding XP.
- Read your training on a computer in the [web dashboard](https://app.ironvellum.org/), read-only and private to you.
- Delete your cloud account from inside the app at any time.
