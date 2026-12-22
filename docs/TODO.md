# Ironvellum roadmap

Active work only. Completed features are recorded in [CHANGELOG.md](../CHANGELOG.md);
commands and dated release evidence live in [the release checklist](RELEASE_CHECKLIST.md).
Items that require Google Play or hosted-service access remain open when the repository
cannot prove that the console change was made.

## Next release

Version 1.14 is on F-Droid and, signed with the owner's key, on GitHub. `main` is well ahead of it.

- [ ] Complete the Unreleased section of the changelog. It misses most changes since 1.14, including training programs and deload weeks, multi-day scheduling, reverse pyramids, the muscle filter, the lift finder, the new strength score, and the redesigned social, warm-up, progression and Veil screens.
- [ ] Fix the two failing backend tests: `server/production_mcp/tests/sql/capabilities.test.mjs` replays patches only to schema 38 but expects 40, and the clean-stack case in `tools/self_host/test_fresh_schema.mjs` fails.
- [ ] Bump the version, add its F-Droid release note and run the full gate with `--backend`.
- [ ] Push the tag, then run the manual Release workflow so GitHub and Obtainium get the signed APK.
- [ ] Install and update once through the real Obtainium app, and check that a folder backup restores training and photos when switching from the F-Droid build.

## Play release

### Owner setup

- [ ] Create the Play developer account and finish identity verification.
- [ ] Confirm the release keystore and its password are backed up away from the development PC.
- [ ] Add the release key's Android OAuth SHA-1 to Google Cloud.
- [ ] Confirm the Play Console privacy-policy URL matches the public [PRIVACY.md](../PRIVACY.md) link.
- [ ] Publish the Google OAuth consent screen and confirm its scopes allow non-test users.
- [ ] Confirm the Supabase retention policy matches the published privacy policy.
- [ ] Submit the Health Connect permissions request for the declared read, history and background access, plus `WRITE_EXERCISE`.
- [ ] Complete the Play Console Data Safety form, health-app declaration, content rating and target audience.

### Release checks

- [ ] Build and sign the Play bundle with the release keystore.
- [ ] Smoke-test release sign-in, one full workout sync, and Health Connect on a real device.
- [ ] Smoke-test OAuth, Circle actions and friend requests with a disposable account against production.
- [ ] Measure release-build frame times on the phone and attribute any meaningful jank before changing code.
- [ ] Prove signed-in sync resumes after offline work.
- [ ] Exercise Android cloud-backup exclusions at payload level on a signed-in device.

### Closed testing and launch

- [ ] Recruit at least 12 opted-in testers for the continuous 14-day closed test; keep spares available.
- [ ] Measure time to first logged set and week 2 and week 4 retention, then simplify any clear failure points.
- [ ] Enable Supabase spend caps, usage alerts and sign-up rate limits; recheck free-tier limits before production access.
- [ ] Recheck Google's external-install developer-verification status, including the F-Droid build.
- [ ] Publish the production Play release.
- [ ] Post launch announcements to r/bodyweightfitness, r/fdroid and relevant free Strong-alternative threads.

## Planned investigations

- [ ] **Character sheet:** explore a full performance profile using evidence-backed attributes such as Strength, Endurance, Control, Mobility, Conditioning and Consistency, plus a privacy-safe share card. The current direction is promising but the mockup and attribute set are not finalised.
- [ ] **Wear OS:** prove the isolated transport on hardware, then decide whether production workout integration is justified. The approved design and prototype are in [the companion plan](superpowers/plans/2026-11-13-fdroid-wear-os-companion.md).
- [ ] **Public MCP server:** decide whether to run the planned hosted service. The code and [deployment guide](../server/production_mcp/DEPLOYMENT.md) are ready for self-hosting, but no public instance is running.

## Not planned

- iPhone; revisit only if Play shows meaningful traction.
- Server-authoritative XP; it would end offline-first XP and require two scoring implementations.
- Automatic CI; the release gate runs locally and workflows remain manual-only.
- Baseline profiles or macrobenchmarks unless real-device startup data shows a problem.
