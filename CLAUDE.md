# LiveIsland

Android app by Elay. Today it's a **tester for Android Live Updates** on the ColorOS 17 island (Fluid Cloud).
It's becoming a **fully local procedural "little friend"**: a fluffy animated creature in an overlay by the camera hole
that reacts on-device to screen content and phone use.

Read `docs/decisions.md` first (decided vs proposed), then `docs/plan-wave-1.md` (current work), then `docs/review.md` (known bugs).
Deep research lives in `docs/research/` — check it before re-researching a platform question.

## Environment

- Dev machine: **CachyOS** (Arch). The default shell is **fish**, so scripts must start with `#!/usr/bin/env bash`, and env vars use `set -Ux`.
- SDK at `~/Android/Sdk` (`ANDROID_HOME`), JDK 21 (`jdk21-openjdk`). `scripts/setup-sdk.sh` sets both up. Recent cmdline-tools
  replace `sdkmanager` with the `android` CLI, which collects metrics unless `--no-metrics` follows the subcommand.
- Test phone: **OnePlus 15R, ColorOS 17 / Android 17** (Snapdragon 8 Gen 5 SM8845), via `adb` (USB or wireless debugging).
- **No GitHub Actions.** Everything builds and tests locally. Don't add CI workflows.

## Build & run

```bash
./gradlew assembleDebug :core:test # debug APK + pure-JVM unit tests
scripts/phone.sh run               # install + launch the debug app (id dev.elay.liveisland.debug)
scripts/phone.sh grant             # appops grants for overlay / usage access while developing
scripts/phone.sh log               # NotificationService (promotion, "Shedding") + our logs
./gradlew assembleRelease          # signed with the local release key (see Signing)
./gradlew :tuner:run               # desktop creature tuner (Skiko); --args="--snapshot out.png --seed 7" renders headlessly
```

The tuner draws with the same `:paint` code as the phone, so tune the look there. See `docs/tuner.md`.

The build fails if the merged manifest gains `INTERNET` (`check<Variant>NoInternet`). The phone may still have the
Obtainium build, which is signed with the burned key, so remove it once: `scripts/phone.sh uninstall-old`.

## Stack

- Gradle 9.8.2 wrapper, AGP 9.5.0 (new DSL, built-in Kotlin), Kotlin 2.2.10 (matches AGP's KGP), version catalog in
  `gradle/libs.versions.toml`. compileSdk/targetSdk 37, **minSdk 33**, Java 17 bytecode.
- **Kotlin only.** Plain `android.app.Activity`, views built in code (`app/.../Ui.kt` helpers), no AppCompat.
- Modules: `:core` (pure Kotlin/JVM, no `android.*`), `:paint` (pure Kotlin/JVM: `CreaturePainter` over a tiny `Gfx`
  interface, plus `creature.agsl` as a classpath resource), `:render` (Android `AndroidGfx` backend + `CreatureView`),
  `:platform`, `:oem`, `:app`, and the dev-only desktop `:tuner` (Skiko 0.156.1, Apache-2.0; never a dependency of `:app`).
  See `docs/plan-wave-1.md` and `docs/tuner.md`.
- All creature drawing lives in `paint/.../CreaturePainter.kt`; the shader is `paint/src/main/resources/dev/elay/liveisland/paint/creature.agsl`.
  Change them there, never in a backend.
- Only Android dependency: `androidx.core:core:1.19.1` (NotificationCompat, ProgressStyle, MetricStyle), in `:platform`.
- `platform/.../live/LiveUpdates.kt` posts the Live Updates. `app/.../LiveUpdateTesterActivity.kt` is the tester UI.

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

The release key lives outside the repo at `~/.config/liveisland/release.jks` (made by `scripts/make-release-key.sh`), with its
credentials in `~/.gradle/gradle.properties` (`liveisland.keystore.*`, `liveisland.key.*`). `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS` and `KEY_PASSWORD` env vars override them. With no key configured, `assembleRelease` builds unsigned. The old
committed key (`signing/liveisland.jks`, password `liveisland`) was removed but stays in git history, so treat it as burned.

## Next steps

Wave 1 is planned in `docs/plan-wave-1.md` (its Status table is the source of truth). Done on branch `wave-1`: M0
foundation, M1 core, M2 render + lab + gallery (hair-ball creature: strand-only hair, circle ↔ pill hole morph, arms
hidden in idle, seven eye styles), the desktop tuner, M5 oem. Next: Elay picks the eye style, then M3 platform overlay
on the phone → M4 brain wiring → M6 phone measurements. `docs/rig.md` explains the creature rig.
