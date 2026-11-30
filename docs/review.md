# Code review — LiveIsland v1.0.3

Review of the test app as of commit `714794c` (30 Nov 2026), before the move to local development on the PC.

**Status (wave 1 M0):** #1–#5, #8 and #10 are fixed in the Kotlin port; #2 is gone with minSdk 33. #6, #7, #11 and #12 are still open.
The app works and builds, so nothing here blocks testing on the phone. Items are ordered by how much they matter.

## Bugs

1. **The "Open Live Updates settings" button probably opens the wrong screen.**
   `MainActivity.openPromotionSettings()` hard-codes the action string
   `android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS`. CI failed to compile against
   `Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS`, so that constant doesn't exist in SDK 37, and the string was a guess.
   The research found that Trackr, which works on a OnePlus with Android 17, uses
   `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`. As written, the intent most likely throws and the
   `catch` falls back to the general notification page.
   **Fix:** use `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` + `EXTRA_APP_PACKAGE`, then try
   `oplus.fluid.seeding.settings.main` (the ColorOS Fluid Cloud screen), then app notification settings, then app details.
   Catch `ActivityNotFoundException`, not every `Exception`.
   Note that the snippet in `research/01-island-capabilities.md` § Next steps uses the constant that doesn't compile.

2. **It crashes on Android 8–10.** `minSdk = 26`, but `MainActivity` calls `WindowInsets.Type` (API 30) and
   `android.graphics.Insets` (API 29) with no version check. The planned move to `minSdk 31` fixes this. Until then, guard it
   with `Build.VERSION.SDK_INT >= 30`.

3. **Local builds will refuse to install over the Obtainium build.** `versionCode` comes from `GITHUB_RUN_NUMBER`
   and falls back to `1`. The installed release is versionCode 3, so a PC build (versionCode 1) is treated as a downgrade
   and `installDebug` fails. **Fix:** derive the version locally, e.g. from `git rev-list --count HEAD` or a counter in
   `gradle.properties`, or uninstall once.

4. **The delivery demo can leave a notification stuck on screen.** Progress runs on a main-thread `Handler`
   inside the app process. If ColorOS kills the process mid-run, the ongoing notification stays forever and only the
   Stop button clears it. The final "Arrived" update is also still `ongoing`.
   **Fix:** add `setTimeoutAfter(...)` as a backstop, and on completion post a non-ongoing,
   `setAutoCancel(true)` notification (completed progress is exempt from the rate limiter). For real use, drive updates from a
   foreground service or alarms.

## Missing checks

5. **Nothing confirms promotion actually happened.** The status line shows `hasPromotableCharacteristics()`, which
   ignores the user's per-app toggle. After `notify()`, read `getActiveNotifications()` and check
   `FLAG_PROMOTED_ONGOING` (set only by the system) so the UI says "in the island: yes/no".
6. **Chip precedence is untested.** The text and timer demos each set one chip source. Add a combined demo
   (`setShortCriticalText` + chronometer + `setWhen`) to see which one ColorOS shows. See `research/01` § Next steps.
7. **No update-rate guard.** The demo posts every 3 s, which is fine. Any sprite or animation work must stay at or below
   ~2 Hz, because Android drops updates above ~5/s per package, averaged across all of the app's notifications.

## Hygiene

8. **The signing key and its password are committed** (`signing/liveisland.jks`, password `liveisland`). That was
   acceptable for a throwaway test app distributed by CI. Now that builds are local, move to a git-ignored keystore and read its
   path and password from `~/.gradle/gradle.properties` or env vars. **Changing the key means uninstalling the
   app once** on the phone. Even after removal the key stays in git history, so treat it as burned.
9. **The GitHub Actions workflow was removed** in this commit, per the decision to build on the PC. README updated.
10. **`build.gradle.kts` comments** still describe CI; update them when fixing item 3.
11. **Theme is light-only** (`Theme.Material.Light`). Cosmetic: add a `values-night` variant or switch to `DeviceDefault.DayNight`.
12. **Hard-coded UI strings** in Java. Fine for a tester. Move to `strings.xml` (with Hebrew) once it becomes the real app.

## What's good

- Live Update construction matches the documented rules: ongoing, has a title, `setRequestPromotedOngoing(true)`,
  not colorized, no custom views, standard/ProgressStyle only, `POST_PROMOTED_NOTIFICATIONS` declared.
- Small icon is already a monochrome vector, which ColorOS needs (full-colour icons render as a white block).
- ProgressStyle uses 4 segments / 3 points, inside every limit the research found.
- No `INTERNET` permission, so the app is provably offline. Keep it that way.
- Edge-to-edge insets are handled for targetSdk 35+.
