<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" alt="Ironvellum app icon" width="120">
</p>

<h1 align="center">Ironvellum</h1>

<p align="center">
  <strong>Train hard. Log every set. Watch the work add up.</strong><br>
  A free strength training app for Android that plans your week, scores what you actually lift and shows what is working.<br>
  Pull-ups to deadlifts, bodyweight to barbell. No account, signal or subscription needed.
</p>

<p align="center">
  <a href="https://f-droid.org/packages/com.ironvellum.app/"><img src="docs/images/badge_fdroid.png" alt="Get it on F-Droid" height="80"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.ironvellum.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FAlexMollard%2FIronvellum%22%2C%22author%22%3A%22AlexMollard%22%2C%22name%22%3A%22Ironvellum%22%7D"><img src="docs/images/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a>
</p>

<p align="center">
  Android 10 or newer · <a href="LICENSE">GPL-3.0-or-later</a> · <a href="docs/FEATURES.md">All features</a> · <a href="https://app.ironvellum.org/">Web dashboard</a> · <a href="https://github.com/AlexMollard/Ironvellum/releases">Releases</a><br>
  <sub>F-Droid and GitHub builds are signed with different keys, so pick one. To switch, set up automatic backup in Settings and tap <strong>Back up now</strong> (it includes photos), then uninstall and reinstall.</sub>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01-today.png" width="24%" alt="Today: the day's workout, level, streak and the Veil">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02-live-workout.png" width="24%" alt="A live workout: top set, back-offs, rest timer and effort chips">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05-lift-progress.png" width="24%" alt="A lift page: PR, estimated 1RM and its strength chart">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/09-weekly-recap.png" width="24%" alt="The weekly recap against last week">
</p>

## Built for lifting

Most trackers add up kilograms, which rewards being heavy. Ironvellum factors in your bodyweight and how hard the movement is, so a set of weighted pull-ups counts for what it cost you.

- **Plan:** a weekly plan built around hard sets, with a floor for every muscle and days spaced for recovery.
- **Train:** a fast live workout with rest timers, supersets, a plate calculator and lock-screen controls.
- **Progress:** PRs, strength charts, weekly recaps, 126 skills to work towards and 121 deeds to earn.
- **Recover:** a per-muscle fatigue estimate that suggests when to lighten, swap or rest.
- **905 exercises:** barbell, dumbbell, machine and bodyweight, plus any you add yourself.
- **8 languages:** English, Spanish, German, French, Portuguese (Brazil), Japanese, Korean and Simplified Chinese.

The app uses plain gym words. Turn on **Themed names** for the fantasy version.

<p align="center">
  <img src="docs/images/readme-lifts.svg" width="90%" alt="Line drawings of a pull-up, push-up, back squat, weighted dip and deadlift">
</p>

## Your data stays yours

Training is stored on your phone, and you can export or back it up whenever you like. There are no ads or trackers.

Signing in is optional. It syncs your training record and adds friends, groups and the web dashboard. Raw body measurements, Health Connect data and progress photos are never uploaded; your private web pages carry only strength estimates derived from your measurements. The [privacy policy](PRIVACY.md) has the details.

You can also [host the backend yourself](tools/self_host/README.md) with one command, or build the app [with no backend at all](docs/DEVELOPMENT.md#build-without-a-default-backend).

## Web dashboard

<p align="center">
  <img src="docs/images/web-viewer.png" width="90%" alt="The web dashboard's overview with example data: this week, streak, records, last workout, deeds and muscles">
  <br>
  <img src="docs/images/web-friends.png" width="45%" alt="The web friends feed with example lifters: workout cards, PRs, muscles worked, reactions and comments">
  <img src="docs/images/web-routines.png" width="45%" alt="The web routines page with example data: the week's plan, one routine's exercises and the muscles the week covers">
</p>

Sign in at **[app.ironvellum.org](https://app.ironvellum.org/)** to read your synced workouts, lifts, trends and routines on a bigger screen, and to keep up with friends and your group. Only you can see your private training pages, and you choose who sees the workouts you share. Logging and editing stay in the app.

## Use it with an AI app

**Train → AI tools** exports a training file you can give to any AI app, and imports the workout it suggests for you to review before saving. This works without an account.

For a live connection, you can run your own copy of the optional [MCP server](server/production_mcp/README.md); there is no public one yet. It reads only the synced training you allow and can suggest workouts, never save them.

## Documentation

| Guide | Covers |
|---|---|
| [Features](docs/FEATURES.md) | Everything the app does, by area |
| [Glossary](docs/GLOSSARY.md) | Every word the app shows, plain and themed |
| [Development](docs/DEVELOPMENT.md) | Building from source, the stack and the local test gate |
| [Self-hosting](tools/self_host/README.md) | Running your own backend, HTTPS and backups |
| [Web dashboard](web/README.md) | How the dashboard works and how to deploy it |
| [Training file format](docs/training-contracts/README.md) | The files shared with AI apps and other tools |
| [Design](docs/DESIGN.md) | The look, themes and components |
| [Roadmap](docs/TODO.md) | What is planned next |
| [Costs](COSTS.md) | What the shared cloud costs and how it is funded |

## Contributing

Issues and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) covers the build, the tests and the house rules, and [Translating](docs/TRANSLATING.md) explains how to help with a language.

You can support the shared cloud through [GitHub Sponsors](https://github.com/sponsors/AlexMollard) or [Liberapay](https://liberapay.com/AlexMollard).

## Licence

Free software under the [GPL-3.0-or-later](LICENSE). Exercise art comes from [Open Exercise Art](https://github.com/AlexMollard/Open-Exercise-Art) (CC BY-SA 4.0). Other credits are in [ART_ATTRIBUTION.md](docs/ART_ATTRIBUTION.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
