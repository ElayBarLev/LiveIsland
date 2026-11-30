# Wave 1 plan: a first version of every part

Goal: by the end of wave 1, a seeded fluffy creature sits by the camera hole on the OnePlus 15R. It breathes and blinks,
its fur reacts to shakes and touches, its mood follows battery, screen and app-usage aggregates, it says a quip in
English or Hebrew when tapped, it hides during fullscreen and battery saver, and it survives process death. Every
module (`core`, `render`, `platform`, `oem`, `app`, scripts) exists in a first, working form. Nothing is polished.

Decisions this plan rests on (30 Nov 2026, see [decisions.md](decisions.md)): **Kotlin everywhere**, **minSdk 33 with AGSL
only** (no Canvas fallback renderer), **rules + quip bank** for the brain (no models in the app), **app overlay first**
(the accessibility host waits for wave 2).

## Status

Last updated 30 Nov 2026, at `c09527f` on branch `wave-1`.

| Milestone | State |
|---|---|
| M0 Foundation | Done (`180ea1c`). The Kotlin tester hasn't been run on the 15R yet |
| M1 `:core` v0 | Done (85 core tests). Motion constants are untuned guesses, and the Hebrew quips need a native read |
| M2 `:render` v0 + lab + gallery | Done, checked on the API 37 emulator (`scripts/setup-emulators.sh`, AVD `li-api37`). Redesigned 30 Nov 2026 as a hair ball around the camera hole (decisions.md "Creature look"), then: **strand-only hair** (216 guides → 2400 child strands), the **circle ↔ pill hole morph** for the system island, **arms hidden in idle**, and **seven eye styles** prototyped. Rig guide: [rig.md](rig.md) |
| Desktop tuner (`:tuner`) | Done: same `:paint` code on the PC, live sliders, island toggle, eye picker, shader hot reload, headless sheets (`--montage`, `--moods`, `--morph`, `--eyes-sheet`, `--bench`). See [tuner.md](tuner.md) |
| M5 `:oem` v0 | Done. The ColorOS component names are unverified on ColorOS 17; onboarding wiring moves into M3 |
| M3 `:platform` overlay | Not started. Needs the phone. First test: can an app overlay draw (and take touches) in the status bar around the hole and under the capsule? |
| M4, M6 | Not started |

**Open before M3:**

- **Eye style:** Elay picks from the shoot-out ([research/eyes.md](research/eyes.md)); suggested PIP as the main style
  with TALL and CLASSIC as rarer seeded variants. Then `Genome.from` draws it (appended at the end of the draw order).
- **Phone first run:** `scripts/phone.sh uninstall-old` once (the Obtainium build uses the burned key), then
  `scripts/phone.sh run`.
- **Motion polish (research/03):** overlapping action (eyes lead; lids, body, fur and arms follow), then the f/ζ/r
  second-order dynamics model.
- **Known rough edges:** on a pill the arms come out at its far ends; soot-coloured arms are low-contrast on black;
  collapsing the pill whips the hair (≈ 6.5 s to settle); 80 of 216 guides idle on a round hole; the `drawVertices`
  vertex-offset crash was worked around, not understood.

## Module layout

```
:core      pure Kotlin/JVM, no Android. Genome, mood, physics, frame-rate state machine, brain. Unit-tested on the PC.
:paint     pure Kotlin/JVM. CreaturePainter (strand hair, arms, eyes; the hole via creature.agsl) over the Gfx interface.
:render    Android library. AndroidGfx (Canvas + RuntimeShader), CreatureRenderer, CreatureView. Depends on :paint.
:tuner     desktop dev tool (Skiko + Swing): the same painter on the PC, shader hot reload, headless snapshots.
:platform  Android library. Foreground service, overlay host, signals, persistence, Live Updates. Plain Android APIs only.
:oem       Android library. OemAdapter interface + generic and ColorOS adapters. Detects by intent resolution, not brand.
:app       Activities only: onboarding, creature lab, seed gallery, calibration, transparency screen, the Live Update tester.
```

Dependency direction: `app → platform → render → paint → core`, `tuner → paint` (nothing depends on `:tuner`), and `app → oem`, `platform → oem` (interface only). `:core` never
imports `android.*`. That keeps its tests fast on the PC and the logic portable.

## Milestones

Each milestone ends with something you can run. M1, M2 and M5 can run in parallel once M0 has landed the module
skeleton and the `core` interfaces.

### M0: Foundation (do first, alone)

| # | Task | Notes |
|---|---|---|
| 0.1 | **Set up the PC toolchain** | Right now there's no JDK on PATH, no `~/Android/Sdk` and `ANDROID_HOME` is empty (only `adb` is installed). Install JDK 21 (`jdk21-openjdk`), the SDK command-line tools, `platforms;android-37`, `build-tools`, `platform-tools`. `set -Ux ANDROID_HOME ~/Android/Sdk`. Write it up as `scripts/setup-sdk.sh` so it's reproducible |
| 0.2 | Multi-module skeleton + Kotlin | `settings.gradle.kts` gets the four new modules. Version catalog at `gradle/libs.versions.toml`. Turn on AGP 9's built-in Kotlin for Android modules (`android.builtInKotlin=true`). `:core` uses `org.jetbrains.kotlin.jvm` pinned to the KGP version AGP 9.5 bundles (check `./gradlew buildEnvironment`). JVM target 17. |
| 0.3 | minSdk 33 everywhere | Removes review #2 (API 29/30 calls) as a side effect. Drop the `Build.VERSION` guards that become dead |
| 0.4 | Port `Island.java` and `MainActivity.java` to Kotlin | `Island` → `:platform` (`live/LiveUpdates.kt`). The tester screen stays in `:app` as `LiveUpdateTesterActivity` |
| 0.5 | Review bugs #1, #4, #5 | #1: settings intent chain (`ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` → ColorOS hub → app notification settings → app details, catching only `ActivityNotFoundException`). The ColorOS hop goes behind `OemAdapter` (M5), so ship a generic version first. #4: `setTimeoutAfter` backstop + final non-ongoing `setAutoCancel(true)` post. #5: read `getActiveNotifications()` and show "in the island: yes/no" from `FLAG_PROMOTED_ONGOING` |
| 0.6 | Versioning + signing (review #3, #8, #10) | `versionCode = git rev-list --count HEAD` (currently 4, above the Obtainium build's 3). Git-ignored local keystore, credentials from `~/.gradle/gradle.properties`, env vars still override. Add `applicationIdSuffix = ".debug"` so debug and release builds can sit side by side (each needs its own overlay/usage grants). **One uninstall on the phone**: the Obtainium build is signed with the burned key, so neither debug nor the new release key installs over it |
| 0.7 | No-INTERNET guard | A Gradle check that fails the build if the merged manifest contains `android.permission.INTERNET` (dependencies can add it). Also `android:allowBackup="false"`, so creature state never leaves the phone through cloud backup |
| 0.8 | `scripts/phone.sh` | `install` / `run` / `log` (NotificationService + our tags) / `grant` (`appops set … SYSTEM_ALERT_WINDOW allow`, `GET_USAGE_STATS allow`, for fast dev loops that skip the settings screens) / `reset` |
| 0.9 | Core interfaces first | Land the `:core` types other modules code against: `Genome`, `MoodVector`, `Mood`, `Signals`, `FrameState`, `StrandField`. Bodies can be stubs |

**Done when:** `./gradlew assembleDebug test` passes and the Kotlin tester app installs and runs on the 15R.

### M1: `:core` v0 (PC only, no phone needed)

| Package | First version |
|---|---|
| `seed` | `Genome.from(seed: Long)`: own small PRNG (PCG/SplitMix) so seeds are stable across JVMs. Maps to a clamped, curated space in the spirit of research/02 § "A seed maps into a clamped, curated parameter space", in hole radii: hair ball (crown height, chin depth, width), hair (length, density, curl, frizz), eyes (size, distance and angle from the hole, pupil size, highlight style), arms (length, thickness, hand size, shoulder angle), palette, temperament. `body.Anatomy` turns it into positions. Curated palette list (mostly soot/charcoal/ash/brown, rare light coats with bead eyes) with eye-contrast checks and the light-tip rule for dark coats |
| `mood` | `MoodVector` (gazeX/Y, per-eye openness/squint/lids, tilt, bodySquash with area preservation, breathPhase, furAgitation). One target vector per mood from the mood table. Critically damped springs blend toward the target. `Blinker` (own timer, close 60–80 ms, open 100–150 ms, mean interval from temperament). `Saccades` (rate from temperament, never a held stare: "no leering") |
| `physics` | DFTL in flat `FloatArray`s (SoA), 216 guide strands × 5 particles on a grid around the hole shape (`HairGroom`: 4 depth rings × two caps and two straight sides; seeded length, scatter and curl), kept out of the hole, `sDamp ≈ 0.9`. `HairChildren`: the drawn child strands, each blending 4 guides. `body.HoleShape`: the hole as a stadium (circle or island pill) on an anticipating, overshooting spring; roots ride on it. Fixed 60 Hz step with an accumulator and an interpolation alpha. Forces: gravity vector, −linear acceleration, finger velocity within radius R, spring back to the rest groom. Body centre/scale on an under-damped spring (jiggle). `body.Arms`: two tiny arms, tucked in the hair unless a pose in `Arms.VISIBILITY` brings them out (wave, rub eyes, cover eyes, flail, reach for the finger…) for its beat; hands on springs, elbows by two-bone IK. `isAtRest()` for SLEEP |
| `frame` | `FrameStateMachine`: SLEEP / IDLE / ACTIVE / TOUCH / HIDDEN, with transitions from rest detection, touch, mood transitions and hide reasons. Output: target fps (0 / 30 / 60 / system boost), and whether the sim and sensors should run |
| `brain` | `Signals` (aggregates only: battery %, charging, screen on, minutes since unlock, session length, minutes per app category in the last hour, local hour, power save, hide reasons). `Rules`: signals → mood + urgency, covering the research mood table except Petted/Annoyed (those come from touch). `ReactionLimiter`: global daily budget, per-mood cooldown, dismissal doubles that trigger's cooldown, snooze 1 h / today. `QuipBank`: Tracery-lite slots, weighted by mood, no-repeat window. ~10 lines per mood in **EN and HE**, stored as a resource file in `:core` |
| `state` | `CreatureState` (seed, current mood, limiter counters, calibration offsets) with a dependency-free text encode/decode. I/O lives in `:platform` |

Tests: `kotlin.test` (JUnit 5 runner). Cover genome determinism and clamping over 10k seeds, DFTL zero-stretch and no
NaNs after long runs, spring convergence, state-machine transitions, limiter back-off and snooze, quip no-repeat, and
state round-trip.

**Done when:** `./gradlew :core:test` is green and a `:core` CLI task prints genome stats for a seed range.

### M2: `:render` v0 + creature lab

| Task | Notes |
|---|---|
| `creature.agsl` | Only the black hole shape (a stadium: circle or island pill), antialiased, drawn last and never posed. All hair is strands (decided 30 Nov 2026), drawn by `CreaturePainter` as feathered triangle strips. Uniforms: centre, scale, hole |
| `CreatureView` | Custom `View`. Draws the child strands as `canvas.drawVertices` triangle strips (one call per depth layer and 1024 strands), the arms with `drawLines` between the hair layers, the eyes on Canvas, then the hole with the `RuntimeShader` paint (eye disc, pupil and glints, lids via clip path; ^ arcs when beaming). Runs the `:core` sim with a fixed step in `onDraw` and redraws with `postInvalidateOnAnimation` only when the state machine says so. Votes frame rate with `requestedFrameRate` / category on API 35+, and with nothing on 33–34 |
| Touch | Boop (tap), poke (rapid taps → Annoyed), pet (slow stroke → Petted, fur combs along the stroke), drag |
| `:app` Creature Lab | Seed field + random button, a button for each mood, hair strand count (600 / 1200 / 2400 / 3600), an Island toggle (`--ez island true`), real-size mirrors around a 9 dp and 7 dp hole, a live fps and frame-state readout. Tune the look in the desktop tuner (docs/tuner.md) first |
| `:app` Seed Gallery | Renders seeds to bitmaps one at a time in a grid (not 200 live views). Long-press marks a reject, and rejects are exported via `adb pull` to tighten the `Genome` ranges |

**Done when:** the lab shows a fluffy, blinking, breathing creature that jiggles on shake and combs under a finger, and
a 200-seed gallery has been reviewed once.

### M3: `:platform` v0: the creature leaves the app

| Task | Notes |
|---|---|
| `CreatureService` | Foreground service, type `specialUse` (`FOREGROUND_SERVICE_SPECIAL_USE` + the `<property>` explaining it). Started from the app (user-initiated). Its notification is a plain low-importance one, not a Live Update. Owns the overlay, the signal collectors, the brain tick and persistence |
| `OverlayHost` interface + `AppOverlayHost` | `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE`, `PixelFormat.TRANSLUCENT`, window sized to the creature (~320 px) so touches outside pass through. Anchor: the cutout bounding rect from `WindowManager.currentWindowMetrics` insets, then **below the status bar** (an app overlay can't draw over it, per research/01 § overlay path). Manual x/y/scale calibration persisted in `CreatureState`. **Open:** the hair-ball look is centred *on* the hole (`CreatureRenderer.layoutHole`), so its top half lives in the status bar. Find out on ColorOS 17 how much of it an app overlay may draw there; otherwise it needs the wave-2 accessibility host |
| `:app` Calibration screen | Drag/nudge the creature into place against the real punch-hole |
| Signals | No permission needed: screen on/off + `USER_PRESENT` receivers, battery sticky intent, `PowerManager.isPowerSaveMode`, `getCurrentThermalStatus`, DND via `currentInterruptionFilter`, calls via `AudioManager.mode` (no phone permission), sensors (`TYPE_GRAVITY`, `TYPE_LINEAR_ACCELERATION`, registered only when the frame state allows). Usage Access: `UsageStatsManager.queryEvents` polled every few minutes → foreground package → `ApplicationInfo.category` → **minutes per category only**. Package names are dropped after categorising |
| Hide | HIDDEN when: screen off, power save, thermal ≥ severe, DND, in call, and fullscreen. **Fullscreen detection from an overlay is unverified on ColorOS.** First try: watch the status-bar visibility in the overlay window's `WindowInsets`. Verify on the phone and fall back to the foreground-package category (GAME/VIDEO) if it doesn't work |
| Persistence | `StateStore` writes `CreatureState` to `noBackupFilesDir` on every mood change and on `onTrimMemory`/`onDestroy`. The service is `START_STICKY` and restores on restart |
| Restart | `BOOT_COMPLETED` receiver restarts the service if the user had it on. Verify on Android 17 that a `specialUse` FGS may start from boot |
| `:app` Onboarding | Checklist with live status: notifications, overlay permission, Usage Access, "Allow restricted settings" (sideloaded installs), battery "Don't optimize", auto-launch (via `OemAdapter`). Each row deep-links and re-checks on resume |

**Done when:** the creature lives below the camera hole over other apps, reacts to shakes, disappears in fullscreen video
and power save, and comes back with the same seed after `adb shell am kill` and after a reboot.

### M4: Brain wiring + privacy screen

| Task | Notes |
|---|---|
| Brain tick | In the service: collect `Signals` → `Rules` → mood target → `MoodVector` springs. Ticks every 1–5 min plus on events (charging, unlock, shake). No continuous polling |
| Quip bubble | A small second overlay window (or an expanded window state) that appears **only on tap**, picks from `QuipBank` in the device language (EN/HE, RTL-correct), and auto-dismisses. Swipe it away to dismiss: that counts as a dismissal for `ReactionLimiter`. Long-press offers snooze 1 h / today. Unprompted bubbles stay **off** by default |
| `:app` "What your friend knows" | Lists every signal the friend currently uses, its current aggregate value, and the per-sensor toggle. Notes "no internet permission", proven by the M0 build check |

**Done when:** a day of normal use produces sensible mood changes (sleepy late, hungry at 15%, happy on charge, dizzy
after a long social session), and the transparency screen matches what the code actually reads.

### M5: `:oem` v0

| Task | Notes |
|---|---|
| `OemAdapter` interface | `promotionSettingsIntents()`, `autoStartIntents()`, `batteryIntents()`, `islandSettingsIntents()`. Each returns an ordered chain, and the caller tries them in order |
| `GenericAdapter` | Plain Android settings actions only. Always works |
| `ColorOsAdapter` | `oplus.fluid.seeding.settings.main`, the ColorOS auto-launch and battery screens (component names from dontkillmyapp, see research/01). Picked when `packageManager.resolveActivity` finds these intents, **not** from `Build.MANUFACTURER` |
| Wiring | Move the ColorOS hop out of the M0 settings chain into the adapter. Onboarding uses the adapter for auto-launch and battery rows |

**Done when:** on the 15R every onboarding row lands on the right ColorOS screen, and on a stock API 37 emulator every
row lands on a sensible AOSP screen.

### M6: Measure on the phone, write it down

Run the items from research/02's phone checklist that wave 1 can answer, and record the results in
`docs/research/03-phone-measurements.md`:

| # | Measurement | Decides |
|---|---|---|
| 1 | SoC / GPU / build props | Confirms SM8845 and the ColorOS 17 build |
| 2 | Does ColorOS honour per-View frame votes and ARR (`hasArrSupport`, SurfaceFlinger refresh while IDLE) | Whether the state machine saves panel power |
| 3 | Frame cost at 600 / 1200 / 2400 / 3600 child strands, round and island (`gfxinfo`, Perfetto) | Child-strand budget. Canvas vs GLES |
| 4 | Battery per frame state over 30 min (`batterystats` or Power Profiler) | Idle fps. Whether to bake an IDLE bitmap |
| 5 | Overlay survival overnight and after reboot, with and without exemptions | How much to lean on the Live Update fallback in wave 2 |
| 6 | Overlay vs status bar, punch-hole and Fluid Cloud capsule collision | Placement. Whether the accessibility host is worth wave 2 |
| 7 | **Spike only:** `llama-bench` on 2–3 candidate GGUFs in Termux (CPU threads 2/4/6) | Model choice for wave 2. Nothing is wired into the app |
| 14 | Thermal status over 10 min of ACTIVE fur | HIDDEN/IDLE caps |

Add `scripts/measure.sh` for the adb parts (props, gfxinfo reset/dump, SurfaceFlinger refresh, batterystats reset/dump).

### Alongside: local tooling (review "Next steps" #2)

- `scripts/setup-emulators.sh`: API 33 / 36 / 37 AVDs (31 is dropped with minSdk 33).
- `scripts/test-matrix.sh`: `:core:test` once, then install + smoke-launch on each AVD. It checks that the lab renders
  (AGSL compiles) and that the service starts.
- `scripts/release.sh`: version check, `assembleRelease` with the local key, an optional `gh release create`. No CI.

## Not in wave 1

Accessibility overlay host · notification listener (notification counts, media) · EmbeddingGemma · llama.cpp in the app
and the NDK · share-to-pet · Live Update "napping" fallback and mood chip · MetricStyle and chip-precedence experiments
(review #6) · Samsung/Xiaomi adapters · Hebrew UI strings (review #12; the quips are already bilingual) · day/night
theme (review #11) · growth/evolution and save slots.

## Risks to watch

| Risk | Mitigation in wave 1 |
|---|---|
| ColorOS kills the service | Persist on every change, `START_STICKY`, boot restart, onboarding for exemptions. Measure in M6 #5 |
| App overlay can't sit on the punch-hole | Expected. Sit just below the status bar. M6 #6 decides whether the accessibility host is worth it |
| Fullscreen detection doesn't work from an overlay | Fall back to the app category. Manual "hide for 1 h" on long-press |
| `drawVertices` cost or quirks on Adreno (thousands of hair strips) | One call per depth layer and 1024 strands, buffers from vertex 0 (a non-zero offset crashed on the API 37 emulator). Lower `childCount` if the phone's frame time says so |
| AGP 9 built-in Kotlin quirks | Isolated to M0. `:core` uses the standalone JVM plugin |
| Scope creep into models | Models are only measured in wave 1 (M6 #7), never wired in |

## Suggested order of work

1. M0 (sequential, ~1–2 sessions).
2. In parallel: M1 (core), M2 (shader prototyping against the stub interfaces, then the real ones), M5 (oem).
3. M3 once M2's `CreatureView` works in the lab.
4. M4 once M3's service runs.
5. M6 runs throughout as each piece reaches the phone; write the doc at the end.
