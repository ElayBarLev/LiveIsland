# Knowing When the Island Is Showing, and What Shape It Is

**No public Android or ColorOS API tells an app "the system island is showing, and here are its bounds."** The display
cutout API describes only the fixed camera hole: it is immutable, an avoidance rectangle, and blind to the capsule.
`WindowInsets` has no type for status-bar chips. `NotificationManager` has no broadcast or callback for promotion.
So the creature can't simply ask; it has to **infer**. The good news is that the inference can be strong. For our
**own** Live Updates we know exactly when we post, and `FLAG_PROMOTED_ONGOING` on the posted notification tells us
whether the system promoted it. For **other apps**, a NotificationListenerService can read the same flag. Lagoon's
source does exactly that. Together with media-playback and call state, plus ColorOS's rule that hides a capsule while
its source app is in the foreground, the listener gives a "capsule is probably showing" signal. For **exact
bounds**, the only non-root path is an accessibility service that reads SystemUI's status-bar node tree. The source of
the ColorOS-Enhance LSPosed module shows that the capsule is a view inside SystemUI's status bar (a "Seedling" plugin
container), not its own window. Whether its node is visible to accessibility is **unverified** and is the first thing to
test, with `uiautomator dump`. The same module source also documents the capsule's motion: it grows horizontally out of
a circle at the camera over 300 ms with `PathInterpolator(0.3, 0, 0.1, 1)`, keeps the native height, and its centre
moves from the lens to the content centre. So the pill **may not be symmetric around the lens**. Recommendation: build
detection in tiers (own Live Updates → listener heuristics → optional accessibility probe in wave 2), calibrate capsule
sizes on the 15R once, and design the creature's "unsure" state so that it looks right either way.

Every claim is labelled **[VERIFIED-DOC]** (official documentation), **[SRC-CODE]** (read in open-source code; it shows
what that project does or believes, not what ColorOS guarantees), **[COMMUNITY]**, **[INF]** (our inference) or
**[UNVERIFIED]**. Nothing here has been checked on the OnePlus 15R yet. The phone checklist is in § 8.

---

## 1. What the creature needs

1. **Is a capsule showing right now?** (on/off, ideally with a few hundred milliseconds of warning)
2. **Its bounds**: left and right extents relative to the lens, its height, and its corner radius.
3. **Its motion**: when it grows and shrinks, so the hair morph can follow (see [research/03 § 3](03-procedural-animation.md#3-shape-morphing-the-ball-around-a-circle-or-a-pill)).
4. **Expanded card vs small capsule**: the card is a large panel under the status bar, a different situation from the
   small pill around the camera.

---

## 2. Every signal, compared

| Signal | API / permission | "Is it showing?" | Bounds? | Cost and risk | Status |
|---|---|---|---|---|---|
| Our own Live Update | `notify()` + `getActiveNotifications()`; `POST_PROMOTED_NOTIFICATIONS` (normal permission) | **yes, for ours**: check `FLAG_PROMOTED_ONGOING` | no | none; we already do this (review #5) | [VERIFIED-DOC] |
| Other apps' promoted notifications | `NotificationListenerService` (special access; "restricted settings" for sideloads) | **likely**: flag set, ongoing | no | notification access exposes notification text, which we must discard | [SRC-CODE] Lagoon reads the flag |
| Media playing | `MediaSessionManager.getActiveSessions(listener)` + `PlaybackState` | **likely**: ColorOS turns media into Live Alerts | no | needs the listener | [COMMUNITY] + [INF] |
| Calls, timers, alarms | listener: ongoing notifications with `CATEGORY_CALL`, `CATEGORY_STOPWATCH`, `CATEGORY_ALARM` | likely | no | as above | [INF] |
| Source app in foreground | `UsageStatsManager` events (already planned for the brain) | **suppresses**: ColorOS hides a capsule while its source app is in front | no | usage access | [SRC-CODE] ColorOS-Enhance docs |
| Accessibility: window list | `AccessibilityService.getWindows()` with `flagRetrieveInteractiveWindows` | the status-bar window exists anyway; no capsule window was found | the status-bar window only | accessibility consent; Play policy; Android 17 Advanced Protection | [VERIFIED-DOC] API; [INF] result |
| Accessibility: SystemUI node tree | `canRetrieveWindowContent`, `getWindows()[statusbar].root`, find the capsule node, `getBoundsInScreen` | **exact, if the node is exposed** | **exact, if exposed** | as above, and we must read only SystemUI's tree | [UNVERIFIED]: test first |
| Accessibility events | `TYPE_WINDOW_CONTENT_CHANGED` from `com.android.systemui` | a trigger to re-probe | — | event volume; throttle | [INF] |
| DisplayCutout | `WindowInsets.getDisplayCutout()`, `getCutoutPath()` | **no**: immutable | the hole only | none | [VERIFIED-DOC] |
| `WindowInsets.Type.systemOverlays()` | API 34 | no: it means persistent system overlays, not chips | — | none | [VERIFIED-DOC] |
| ColorOS settings / broadcasts / providers | `settings list …`, `dumpsys` | none found publicly | — | OEM-only; may change | [UNVERIFIED]: probe on the phone |
| Root / LSPosed hooks into SystemUI | ColorOS-Enhance style | exact | exact | root only; never for our app | [SRC-CODE] |

---

## 3. Android 16/17 platform facts

**Promotion is a flag the system sets, not an event.** `Notification.FLAG_PROMOTED_ONGOING` "should be set by the
system if this notification is a promoted ongoing notification, both because it `hasPromotableCharacteristics()` and
the user has not disabled the feature for this app" (API 36)
([Notification reference](https://developer.android.com/reference/android/app/Notification)) [VERIFIED-DOC].
`hasPromotableCharacteristics()` "does not factor in other criteria such user preferences for the app or channel" (the
fetch tool summarised this sentence from the page) [VERIFIED-DOC, summarised]. As CLAUDE.md already says: check the
flag on the **posted** notification, not the characteristics.

**Your own permission state** comes from `NotificationManager.canPostPromotedNotifications()` (API 36): "Returns whether
the calling app's properly formatted notifications can appear in a promoted format…". Users change it through
`Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`
([NotificationManager reference](https://developer.android.com/reference/android/app/NotificationManager)) [VERIFIED-DOC].
The `NotificationManager` reference lists **no broadcast** for promotion changes and **no API that reports whether a
notification is currently shown as a status-bar chip** [VERIFIED-DOC, absence on the reference page]. The only
promotion-related things you can poll are the flag and `canPostPromotedNotifications()`.

**Listeners can see other apps' flags.** The reference summary says the posting app and a `NotificationListenerService`
can read the flag [VERIFIED-DOC, summarised by the fetch tool, so re-check the exact wording]. Lagoon's
`LiveUpdateSource.isPromoted()` does
`if (n.flags and Notification.FLAG_PROMOTED_ONGOING != 0) return true`, with `hasPromotableCharacteristics()` as a
fallback on API 36+ ([Lagoon](https://github.com/ashyrr07/lagoon), `sources/system/LiveUpdateSource.kt`)
[SRC-CODE]. On stock Android, promoted notifications appear "as a chip in the status bar", at the top of the shade and
on the lock screen, and "OEMs can add their own rules"
([Live Update guide](https://developer.android.com/develop/ui/views/notifications/live-update)) [VERIFIED-DOC].

**The cutout is static.** `DisplayCutout` "is immutable" and describes "the area of the display that is not functional
for displaying content". `getCutoutPath()` (API 31) gives the exact hole shape
([DisplayCutout reference](https://developer.android.com/reference/android/view/DisplayCutout)) [VERIFIED-DOC]. A
comment in ColorOS-Enhance warns that on ColorOS the cutout is "an avoidance rectangle, often extending to y=0. It is
not the visible camera capsule" (`CapsulePresentationGeometry.java`) [SRC-CODE]. So use `getCutoutPath()` or a
manual calibration for the hole itself (as Lagoon does) and never treat the cutout as the capsule.

**No insets for chips.** `WindowInsets.Type.systemOverlays()` (API 34) "represent[s] insets caused by system-provided UI
elements overlaid on the screen or window that cannot be hidden" and is folded into `systemBars()`. None of the inset
types mentions status-bar chips or promoted notifications
([WindowInsets.Type reference](https://developer.android.com/reference/android/view/WindowInsets.Type)) [VERIFIED-DOC].
Whether ColorOS reports the capsule as a system overlay inset is [UNVERIFIED]. It is cheap to log on the phone (§ 8).

**Accessibility window types.** `AccessibilityWindowInfo` has `TYPE_SYSTEM` ("shows UI for interacting with the system"),
`getBoundsInScreen`, `getRegionInScreen` (touchable region, API 30) and `getTitle` (API 24)
([AccessibilityWindowInfo reference](https://developer.android.com/reference/android/view/accessibility/AccessibilityWindowInfo))
[VERIFIED-DOC]. The docs don't list which SystemUI windows are exposed or whether the status bar's content is
introspectable. That has to be tested.

**Android 17.** No new public API for chip or island state turned up for Android 17 [UNVERIFIED: absence after a short
search]. If one appears in the SDK 37 reference later, it beats everything here.

---

## 4. What open-source projects do

| Project | Licence | What it teaches us |
|---|---|---|
| [Lagoon](https://github.com/ashyrr07/lagoon) | GPL-3.0-or-later | Reads `FLAG_PROMOTED_ONGOING` in its listener [SRC-CODE]. Cutout from `currentWindowMetrics` insets (`boundingRectTop`) plus manual calibration [SRC-CODE]. Its accessibility config is deliberately minimal: `canRetrieveWindowContent="false"`, only `typeWindowStateChanged`, "never reads the screen" [SRC-CODE]. It does **not** detect or avoid OEM islands [SRC-CODE, nothing found]. Immersive mode is detected from its overlay window's root insets [SRC-CODE] |
| [DynamicSpot](https://forum.xda-developers.com/t/app-dynamicspot-iphone-14-pro-dynamic-island-for-android-ios-heads-up-peek-notifications.4496049/page-70) | closed source | Uses the AccessibilityService API to draw its popup; has a "Hide in foreground" option and per-app rules [COMMUNITY]. No documented capsule detection |
| [LiveBridge](https://github.com/appsfolder/livebridge) | GPL-3.0-or-later | Turns other apps' notifications into Live Updates on Android 16+ with "Notification Listener access"; separate builds for Samsung Now Bar and Xiaomi Hyper Island; no ColorOS mention. Its README doesn't say how it confirms promotion [COMMUNITY]. One open issue: the "Dynamic Island/Live alert disappears when tapping expanded Live Update on Realme P4x" ([#145](https://github.com/appsfolder/livebridge/issues/145)) |
| [ColorOS-Enhance](https://github.com/Howard-Tse/ColorOS-Enhance) | MIT (code) | An LSPosed module for ColorOS 16/17 (min API 36, scopes include `com.android.systemui`). Its source is the best public map of Fluid Cloud internals (§ 5) [SRC-CODE]. Root only, so a reference, not something to depend on |

---

## 5. The capsule's geometry on ColorOS 16/17

No official dimensions were found. A Chinese-language search for capsule sizes in dp returned only feature coverage
[UNVERIFIED: absence]. Everything below comes from **ColorOS-Enhance's source** (shallow clone, read 30 Nov 2026). It
shows how a third party, after reverse-engineering the firmware, models and re-implements the capsule. Treat it as a
strong hint and verify on the 15R.

**Where it lives.** The capsule is hosted by `com.oplus.systemui.statusbar.seeding.CapsulePluginContainerController`,
whose `capsulePluginContainer` ViewGroup holds views from a `com.android.systemui.plugins.statusbar.SeedlingPlugin`. The
content comes from a dynamically loaded "Seedling SDK" (`com.oplus.seedling.sdk.SeedlingSdk`). Live-alert classes sit
under `com.oplus.systemui.livealert.*`, and the capsule view class is named `CapsuleView`, with methods such as
`setCapsuleDrawableWidth(int)` and `setHidden(boolean)` (`CameraCardExpansion.java`, `NativeCapsuleSignals.java`,
`PluginClasses.java`) [SRC-CODE]. The module hooks `PhoneStatusBarView`, `CollapsedStatusBarFragment` and the status-bar
window state repositories, and offers a "status bar unbind" switch (状态栏解绑) for per-scene capsule placement
[SRC-CODE]. **Inference:** the small capsule is drawn **inside SystemUI's status-bar window**, not in a window of its
own. The settings intent `oplus.fluid.seeding.settings.main` (research/01) matches the "seeding" naming [INF].

**Size.** The module scales the native capsule from 50% to 200% in width and height. It caps the height at the larger
of the native height and the `status_bar_height` dimen (`CapsuleSize.java`, `NativeCapsuleSize.java`) [SRC-CODE]. The
native height therefore seems to be at most about the status-bar height [INF]. The width depends on the content (icon +
short text, or media). The module offers an optional maximum width [SRC-CODE]. Position offsets go to ±120 dp
horizontally and ±32 dp vertically from "the factory placement" (`CapsulePosition.java`) [SRC-CODE]. No absolute
numbers are given.

**Motion** (`CapsuleMotion.java`, `CapsulePresentationGeometry.java`) [SRC-CODE]:

- **Show**: a 50 ms "dot" phase, then a **300 ms body growth** using the "native expansion `PathInterpolator(0.3, 0,
  0.1, 1)`", then a **500 ms settle** from an expanded pose (scale 1.1) to full.
- **Hide**: "Panel ExpandEvent selects AnimatorDuration(150, 50)": a 150 ms linear body shrink, then a 50 ms dot.
- **Growing out of the camera**: "Keep the native baseline and height; contract the rounded mask horizontally instead
  of squashing SDK pixels." The width goes from a circle with diameter = the capsule height to the full width, and the
  centre x goes **from the camera's centre to the content's centre**. So the capsule starts as a circle on the lens and
  stretches sideways, and **its final centre need not be the lens**. The pill can be lopsided.

**Expanded cards** are a separate surface below the status bar, with a corner radius up to 96 dp in the module's
settings and margins where "0 dp = OEM spacing" [SRC-CODE]. ColorOS 17 restyled them with translucent glowing material
(research/01) [COMMUNITY].

**Visibility rules worth knowing** [SRC-CODE, from the module's docs and options]:

- ColorOS hides a capsule while its **source app is in the foreground** ("沿用 ColorOS 对来源应用在前台时的显隐逻辑").
  The module has an option to override this.
- Capsules behave differently per scene (fullscreen, recents, pull-down, landscape).
- The module has an option to shrink the capsule on the lock screen (off by default).

**What this means for the creature** [INF]:

- Model the hole as a stadium with **separate left and right extents** (aL, aR) and a radius R that can be larger than
  the hole's (research/03 § 3.1).
- Copy the system's timing: start growing when the capsule starts (300 ms, the same Bézier), with our own overshoot and
  settle in ~500 ms. Shrink fast (~200 ms).
- The capsule is drawn by SystemUI **above** our app overlay [INF from the window ordering of `TYPE_APPLICATION_OVERLAY`,
  see research/01], so the hair can sit slightly behind the capsule edge without visual errors.

---

## 6. Recommended approach

```mermaid
flowchart TB
    A[Tier 1: our own Live Update<br/>posted + FLAG_PROMOTED_ONGOING] --> F{capsule state}
    B[Tier 2: listener heuristics<br/>promoted flags, media playing, calls, timers<br/>minus source app in foreground, minus fullscreen] --> F
    C[Tier 3 optional, wave 2: accessibility probe<br/>SystemUI status-bar node bounds] --> F
    F -->|on + bounds| M[morph to measured pill]
    F -->|on, no bounds| K[morph to calibrated pill<br/>per capsule kind]
    F -->|unsure| U[neutral shy shape:<br/>compact hair on top, looks fine either way]
    F -->|off| O[circle]
```

1. **Tier 1, always on: our own Live Updates** [VERIFIED-DOC]. When LiveIsland posts its own update, we know the moment
   and can read the flag right after posting. Exact on/off. The creature can even *cause* the capsule ("look, I'm in the
   island now") and morph in sync. On ColorOS 17 the per-app Fluid Cloud switch is off by default (research/01). Whether
   that switch is the same thing as the AOSP promotion permission (and so is reflected in the flag) is
   [UNVERIFIED]: test item 6.
2. **Tier 2, if the user grants notification access: heuristics** [INF]. Score `P(capsule)` from:
   - other apps' ongoing notifications with `FLAG_PROMOTED_ONGOING`;
   - an active, playing media session (media becomes a Live Alert on OxygenOS/ColorOS 16, research/01);
   - ongoing call, stopwatch/timer and alarm notifications;
   - **minus** "the source app is in the foreground" (UsageStats);
   - **minus** fullscreen or landscape scenes.

   Read only flags, category, package (reduced to its category) and timing. Discard all text, as CLAUDE.md requires.
3. **Tier 3, optional, wave 2 with the accessibility host: exact bounds** [UNVERIFIED]. If test 1 shows the capsule in
   the status-bar node tree: on `TYPE_WINDOW_CONTENT_CHANGED` from `com.android.systemui` (throttled to ≤ 5 Hz), walk
   only the `TYPE_SYSTEM` status-bar window's tree, find the capsule node by class or view ID, and read
   `getBoundsInScreen`. Never read text, and say so in the disclosure. This conflicts with Lagoon's "never read window
   content" stance and with Play's accessibility policy, and Android 17 Advanced Protection revokes it, so it must stay
   opt-in, with tiers 1–2 as the fallback.
4. **Calibration** [INF]: measure the capsule sizes per kind (our own chip, media, call, timer) once on the 15R
   (test 4). Store them as defaults in the `oem` adapter, keyed by feature checks, not brand names. Let the user nudge
   them in the calibration screen that already exists for the hole.
5. **The unsure state** [INF]: when `P(capsule)` is in the middle, don't guess a pill. Go "shy": pull the hair in on top
   of the hole and keep the face below. That looks natural with or without a capsule.
6. **Never**: root hooks, reading other apps' notification text, or polling faster than the rate limit we already
   respect.

---

## 7. Gaps

- No official capsule dimensions, colours or timing for ColorOS 17. The values in § 5 are a third party's model.
- Whether the capsule node is exposed to accessibility, and under what class or view ID: unknown.
- Whether the ColorOS per-app Fluid Cloud switch maps to `FLAG_PROMOTED_ONGOING`: unknown.
- Which non-notification sources (charging, screen recording, navigation through OPPO's partner SDK) create capsules,
  and whether a listener can see them: unknown.
- Whether an app overlay can draw in the status-bar area on ColorOS 17 at all (the plan-wave-1 M3 open item). If it
  can't, the top half of the hair ball needs the wave-2 accessibility host anyway, which also makes tier 3 cheap.
- Whether `systemOverlays()` insets change when a capsule shows: unknown, and cheap to log.

---

## 8. Phone test checklist (OnePlus 15R, ColorOS 17)

Do these with a **test notification and a test screen**: dumps contain on-screen text, so never commit them.

| # | Test | How | Answers |
|---|---|---|---|
| 1 | **Is the capsule in the accessibility tree?** | Show a capsule (our tester's Live Update with the Fluid Cloud switch on). `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml`; search for `com.android.systemui` nodes near the top with "capsule", "seed" or "live" in the class or resource ID, and note `bounds` | tier 3 feasibility |
| 2 | Is it its own window? | `adb shell dumpsys window windows \| grep -iE 'StatusBar\|capsule\|seed\|fluid\|livealert'` with and without a capsule | confirms § 5's "inside the status bar" inference |
| 3 | Hole geometry | log `getCutoutPath()` bounds and `boundingRectTop` from the app; compare with a screenshot | hole calibration |
| 4 | **Capsule sizes and centre** | screenshots with each capsule kind; measure width, height and centre x relative to the lens in px → dp (`adb shell wm density`) | calibration table; symmetry |
| 5 | **Capsule motion** | `adb shell screenrecord --bit-rate 20000000 /sdcard/cap.mp4` while it shows and hides; step through the frames (ffmpeg) | check 50 / 300 / 500 ms and the centre shift |
| 6 | Flag vs Fluid Cloud switch | post our Live Update with the switch on, then off; log `FLAG_PROMOTED_ONGOING` and `canPostPromotedNotifications()` | tier 1 truthfulness |
| 7 | Listener sees other apps' flags | a second app (or a LiveBridge-style test app) posting a promoted Live Update; log the flag in our listener | tier 2 |
| 8 | Media → capsule | play music; log media session state vs whether the capsule shows | tier 2 rule |
| 9 | Calls, timers, alarms, screen recording, charging | trigger each; note which make a capsule, and whether the listener sees a matching notification | tier 2 coverage |
| 10 | Source-app foreground rule | open the source app; does the capsule hide, and how fast? | the suppression rule |
| 11 | Fullscreen, landscape, recents, pull-down | note capsule behaviour per scene | scene rules |
| 12 | Insets | log `rootWindowInsets.getInsets(systemOverlays())` and `statusBars()` in our overlay with and without a capsule | free signal? |
| 13 | OEM settings and broadcasts | `adb shell settings list global`, `… secure`, `… system` → grep `fluid\|seed\|capsule\|live_alert\|island`, before and after enabling; `adb shell dumpsys activity broadcasts \| grep -iE 'seed\|fluid'` | hidden state flags |
| 14 | Z-order | our `TYPE_APPLICATION_OVERLAY` creature under a capsule: is the hair drawn behind it, and can the overlay draw in the status-bar area at all? | the morph's visual assumptions (M3 open item) |
| 15 | Expanded card | tap or auto-expand a capsule into a card; what should the creature do (hide, shrink, peek)? | behaviour design |

Results go into `docs/research/notes/island/` as a new note, and the decisions table gets updated.
