# LiveIsland

Android app by Elay. Today it's a **tester for Android Live Updates** on the ColorOS 17 island (Fluid Cloud).
It's becoming a **fully local procedural "little friend"**: a fluffy animated creature in an overlay by the camera hole
that reacts on-device to screen content and phone use.

Read `docs/decisions.md` first (decided vs proposed), then `docs/review.md` (known bugs).
Deep research lives in `docs/research/` — check it before re-researching a platform question.

## Environment

- Dev machine: **CachyOS** (Arch). The default shell is **fish**, so scripts must start with `#!/usr/bin/env bash`, and env vars use `set -Ux`.
- SDK at `~/Android/Sdk` (`ANDROID_HOME`). JDK 21.
- Test phone: **OnePlus 15R, ColorOS 17 / Android 17** (Snapdragon 8 Gen 5 SM8845), via `adb` (USB or wireless debugging).
- **No GitHub Actions.** Everything builds and tests locally. Don't add CI workflows.

## Build & run

```bash
./gradlew assembleDebug            # debug APK
./gradlew installDebug             # install to the connected phone
adb logcat -s NotificationService  # promotion / rate-limit ("Shedding") messages
./gradlew assembleRelease          # signed release (see Signing)
```

If `installDebug` fails with a version downgrade, the phone has the Obtainium build (versionCode 3) and local builds are
versionCode 1 (see review #3). Uninstall once, or fix versioning.

## Stack

- Gradle 9.8.2 wrapper, AGP 9.5.0 (`android.newDsl=false`, `android.builtInKotlin=false`), compileSdk/targetSdk 37, minSdk 26 (planned: 31).
- **Java** today (`app/src/main/java/dev/elay/liveisland/`), plain `android.app.Activity`, views built in code, no AppCompat.
- Only dependency: `androidx.core:core:1.19.1` (NotificationCompat, ProgressStyle, MetricStyle).
- `Island.java` posts the Live Updates. `MainActivity.java` is the tester UI.

## Rules

- **No `INTERNET` permission.** Provable offline-ness is a product feature.
- Prefer FOSS dependencies. Flag non-OSI licences (Gemma terms, Liquid LFM, Apple AMLR) before adding anything.
- Plain Android APIs in core code. OEM-specific behaviour (ColorOS intents, auto-launch screens, Xiaomi island extras) goes behind
  an adapter with a working fallback. Check capabilities by API level / feature, not by brand.
- Never store raw screen text. Keep only aggregates or mood values. Skip password fields and secure windows.

## Live Update gotchas (verified in research)

- Promotion needs: ongoing + content title + `setRequestPromotedOngoing(true)` + `POST_PROMOTED_NOTIFICATIONS` in the manifest +
  standard/BigText/Call/Progress/Metric style. **`setColorized(true)` blocks promotion**, and so do custom RemoteViews, group summaries
  and an `IMPORTANCE_MIN` channel.
- ColorOS shows it in Fluid Cloud only after the user enables the app's per-app switch (**off by default**).
- Settings deep link: `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` (`ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS` does not
  compile on SDK 37), then `oplus.fluid.seeding.settings.main` on ColorOS.
- The small icon must be monochrome (full-colour icons render as a white block). Chip text should be ≤ 7 characters.
- Android drops updates above **~5/s per package** (moving average). Keep animation at ≤ 2 Hz.
- `hasPromotableCharacteristics()` ignores the user toggle. Check `FLAG_PROMOTED_ONGOING` on the posted notification instead.

## Signing

`signing/liveisland.jks` (password `liveisland`) is committed and treated as burned. It was only for CI and Obtainium.
Plan: a git-ignored local keystore with credentials in `~/.gradle/gradle.properties`. `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS` and `KEY_PASSWORD` env vars already override the committed key. Switching keys needs one uninstall on the phone.

## Next steps (proposed, in order)

1. Fix review bugs #1–#4 and add the promotion check (#5).
2. Local scripts: `scripts/setup-emulators.sh`, `test-matrix.sh` (API 31/33/36/37), `phone.sh`, `release.sh` (optional `gh release create`).
3. Restructure into `core` / `render` / `platform` / `oem` modules. The language for new modules isn't decided (the plan assumed Kotlin for `core`), so ask.
4. Mascot weekend build per `docs/research/02-mascot-fur-and-tiny-llms.md` § build plan. Run its phone checklist before choosing accelerators.
