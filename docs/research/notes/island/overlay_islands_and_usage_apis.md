# Overlay-based custom "dynamic islands" on Android and usage-sensing APIs for an island pet (as of Nov 2026)

Scope note: research done 2026-11-29. Some GitHub pages (xNotificationSystem) could not be fetched because of rate limiting. Facts marked "general API knowledge" in Inferences were not re-verified from a source in this session.

## Q1. How do existing island apps work (DynamicSpot, open-source clones, window types)?

### Takeaway
Third-party islands are ordinary overlay windows drawn at the top of the screen around the camera. The best open-source example, **Lagoon** (GPL-3.0), has two modes. Standard mode uses a "display over other apps" overlay hosted by a NotificationListenerService. Enhanced mode is hosted by an AccessibilityService, because Android draws the status bar above normal app overlays and blocks taps in that strip. DynamicSpot, the best-known commercial app, depends on the Accessibility permission.

### Cited Findings
- **Lagoon** (github.com/ashyrr07/lagoon) is a "Free, open-source Dynamic Island for Android. No ads, no network, any phone." It is GPL-3.0-or-later, minSdk 31 (Android 12), targetSdk 36. It does not request the INTERNET permission. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon draws through "Display over other apps" (SYSTEM_ALERT_WINDOW). Standard mode hosts the island in `IslandNotificationListener`. Enhanced mode hosts it in `IslandAccessibilityService`. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon's README says Android draws the status bar above every app overlay, so a normal overlay can't receive taps in that strip. Standard mode works around this by placing the touch-sensitive pill about 12 dp below the status bar. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon's Enhanced-mode accessibility service sets `canRetrieveWindowContent=false` and only consumes window-state events, which give the foreground package name. This is a privacy-minimizing design. Standard mode "infers the foreground app from window insets." — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon's other permissions: POST_NOTIFICATIONS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE (optional keep-alive), RECEIVE_BOOT_COMPLETED, BLUETOOTH_CONNECT/SCAN, READ_PHONE_STATE, WRITE_SETTINGS, ACCESS_NOTIFICATION_POLICY, VIBRATE. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon status: under active development and not yet released. It is distributed as a FOSS APK on GitHub Releases with SHA256SUMS. F-Droid and Play listings are planned, and the Play flavor waits for Play's accessibility declaration approval. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Other GitHub projects found (not inspected in detail):
  - [Islandify](https://github.com/bughunter11/Islandify): "Kotlin + Jetpack Compose + Material 3", notifications, music, calls, charging.
  - [Dyna](https://github.com/ZenithFr/Dyna): "Nothing Island dynamic island Android app with Apple Dynamic Island behaviour".
  - [xNotificationSystem](https://github.com/MaiconErick/xNotificationSystem): "Dynamic-island style notification overlay for Android, kept alive by an AccessibilityService".
  - Smaller repos: [moongames0101-cmyk/dynamic-island](https://github.com/moongames0101-cmyk/dynamic-island), [Gr4nt-cell/Dynamic-Island](https://github.com/Gr4nt-cell/Dynamic-Island), [Indla26v](https://github.com/Indla26v/Dynamic-island-for-android-), [ayushrana-stw/dynamicisland](https://github.com/ayushrana-stw/dynamicisland), [Kim-Haruno/DynamicIsland](https://github.com/Kim-Haruno/DynamicIsland).
  - Source for this list: [GitHub search results](https://github.com/bughunter11/Islandify)
- **DynamicSpot** (Jawomo, package com.jamworks.dynamicspot):
  - It surrounds the front camera by default and can be repositioned.
  - Setup requires full accessibility controls, so the app can "access and control everything on your phone screen".
  - It is free, with a $4.99 Pro tier that unlocks the lock-screen island.
  - Source: [Android Authority](https://www.androidauthority.com/get-dynamic-island-on-android-phone-3211656)
- Under Android 17 Advanced Protection Mode, DynamicSpot is cited as an example of an app that becomes unusable because it is not an accessibility tool. — [Gadget Hacks](https://android.gadgethacks.com/news/android-17-beta-2-blocks-popular-automation-apps/)
- Android 12+ treats `TYPE_ACCESSIBILITY_OVERLAY` windows, created from an AccessibilityService context, as trusted and exempt from untrusted-touch blocking. — [Android Developers blog (Medium)](https://medium.com/androiddevelopers/untrusted-touch-events-2c0e0b9c374c)

### Inferences
- Why accessibility overlays matter (general API knowledge): since Android 8, `TYPE_APPLICATION_OVERLAY` sits below critical system windows such as the status bar. `TYPE_ACCESSIBILITY_OVERLAY` sits above them, so it can be touched and drawn over the status bar and cutout strip without Android's touch-blocking rules applying. This matches Lagoon's explanation.
- For full rendering control (a mascot, game or animations), either window type can host a custom View, ComposeView or SurfaceView/TextureView. The window type only changes z-order, touch rules and permissions, not what can be drawn.
- Lagoon's two-mode design is a good template for a privacy-respecting pet island. It uses an overlay plus a notification listener as the baseline, with an optional accessibility mode that only reads package names.
- No Samsung Good Lock island module was found in this research (see Gaps).

### Gaps
- Could not read xNotificationSystem's README (rate-limited). Did not read Islandify's or Dyna's source to confirm their window types.
- Found no source for a Samsung Good Lock "dynamic island" module. Good Lock has modules such as QuickStar and NotiStar, but no confirmed island module.
- DynamicSpot's exact window type is not documented publicly. That it uses an accessibility overlay is inferred from its accessibility requirement.

## Q2. How do islands get content (notifications, media, battery)?

### Takeaway
Islands use NotificationListenerService to mirror notifications, media sessions (reached through notification access), calls and timers. They add system broadcasts and other permissions for battery, Bluetooth and phone state.

### Cited Findings
- Lagoon uses notification access to read media sessions, notifications, and call and timer notifications. Notification access also keeps the island's host process alive. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Lagoon also uses Bluetooth permissions for devices, READ_PHONE_STATE for calls, and ACCESS_NOTIFICATION_POLICY for DND. Out of scope for v1: AppWidget hosting, Galaxy Buds battery, weather, and a plugin API. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- DynamicSpot shows recent notifications and phone status changes, lets the user choose notification types, and shows two pop-ups at once. — [Android Authority](https://www.androidauthority.com/get-dynamic-island-on-android-phone-3211656)

### Inferences
- These are general API knowledge, not re-verified:
  - `MediaSessionManager.getActiveSessions(ComponentName)` requires the caller to be an enabled NotificationListenerService. This is why islands pair music controls with notification access.
  - Battery and charging state can be read from the sticky `ACTION_BATTERY_CHANGED` broadcast and `ACTION_POWER_CONNECTED`/`DISCONNECTED` without any permission.
- A bound NotificationListenerService is system-managed and tends to be restarted by the system. This gives a long-lived host process without a foreground-service notification, which is useful against OEM killing.

### Gaps
- Did not verify the current MediaSessionManager docs for Android 16/17 changes.

## Q3. Limits and restrictions: status bar and cutout, touch passthrough, Android 12–17, restricted settings, Play policy

### Takeaway
The main constraints are:
- Normal overlays can't take touches over the status bar.
- Android 12+ blocks touches passing through other apps' windows unless the window is an accessibility overlay or has alpha ≤ 0.8.
- Android 15 requires a visible overlay before a background foreground-service start.
- Sideloaded apps hit "restricted settings": on Android 13 this covers Accessibility and Notification Listener, and on Android 15 it also covers overlay and Usage Access.
- Android 17's Advanced Protection Mode, which is opt-in, blocks non-accessibility-tool apps from AccessibilityService entirely.

### Cited Findings
**Untrusted touch (Android 12+)**
- On Android 12+, touches that pass through a window belonging to another app are blocked, regardless of targetSdk. — [Android Developers blog](https://medium.com/androiddevelopers/untrusted-touch-events-2c0e0b9c374c)
- `TYPE_ACCESSIBILITY_OVERLAY` windows are exempt. `TYPE_APPLICATION_OVERLAY` windows can pass touches through if window-level `LayoutParams.alpha` is at or below `InputManager.getMaximumObscuringOpacityForTouch()`, currently 0.8 and subject to change. View-level alpha doesn't count. — [Android Developers blog](https://medium.com/androiddevelopers/untrusted-touch-events-2c0e0b9c374c)
- Recommended patterns:
  - Shrink the window to the visible UI and use `FLAG_NOT_TOUCH_MODAL`, so touches outside go to the window behind.
  - Don't rely on hiding child views inside a big `FLAG_NOT_TOUCHABLE` window.
  - Blocked touches log "Untrusted touch due to occlusion by PACKAGE_NAME".
  - Source: [Android Developers blog](https://medium.com/androiddevelopers/untrusted-touch-events-2c0e0b9c374c)

**Android 15 overlay and foreground service**
- Apps targeting Android 15 that hold SYSTEM_ALERT_WINDOW can only start a foreground service from the background if they already have a *visible* `TYPE_APPLICATION_OVERLAY` window. Otherwise the start throws `ForegroundServiceStartNotAllowedException`. Visibility can be checked via `View.getWindowVisibility()` / `onWindowVisibilityChanged()`. Testing flag: `adb shell am compat enable FGS_SAW_RESTRICTIONS`. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- Android 15 also forbids BOOT_COMPLETED receivers from launching dataSync, camera, mediaPlayback, phoneCall, mediaProjection and microphone foreground services. Non-visible windows no longer count for background activity launch. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)

**Android 15 cutout and edge-to-edge**
- For apps targeting SDK 35, non-floating windows must use `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, and other modes are reinterpreted as ALWAYS. — [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- `SHORT_EDGES` should not be used for floating windows, and the reinterpretation applies only to non-floating windows. — [Display cutout guide](https://developer.android.com/develop/ui/views/layout/display-cutout)
- Keep fine-touch controls out of the cutout, because touch sensitivity may be lower there. — [Display cutout guide](https://developer.android.com/develop/ui/views/layout/display-cutout)

**Restricted settings (sideloading)**
- Android 13 blocks Accessibility and Notification Listener grants for apps sideloaded from browsers, messaging apps or file managers. — [Android Authority](https://www.androidauthority.com/android-15-restricted-settings-sideloading-3481098/)
- Android 15 expands the block, enabled by default, to:
  - accessibility, notification listener, device admin, **display over other apps** and **usage access**
  - the dialer and SMS default roles
  - the SMS runtime permission
  - Source: [Android Authority](https://www.androidauthority.com/android-15-restricted-settings-sideloading-3481098/)
- Apps installed through the session-based installation API, which third-party stores typically use, are not restricted. Users can still turn on the restricted setting manually from App info. — [Android Authority](https://www.androidauthority.com/android-15-restricted-settings-sideloading-3481098/)
- Lagoon's onboarding tells users to go to App info → "Allow restricted settings" before granting notification access or accessibility on Android 13+. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- **Obtainium evidence (anecdotal, older):** a GrapheneOS forum user found the accessibility toggle greyed out ("For your security, this parameter is now unavailable") for Bitwarden installed via Obtainium. It worked after reinstalling via Aurora Store. The thread does not explain why. — [GrapheneOS forum](https://discuss.grapheneos.org/d/1624-bitwarden-obtainium-and-accessibility-permission)

**Android 17 Advanced Protection**
- When Advanced Protection is enabled in Android 17, AccessibilityService access is restricted to verified apps categorized as Accessibility Tools. Reported October 2, 2026. — [The Hacker News](https://thehackernews.com/2026/10/android-17-advanced-protection-locks.html)
- Further details (from Android 17 Beta 2 reporting):
  - Apps with `isAccessibilityTool=true` in their service metadata are exempt, and their primary purpose must be helping people with disabilities.
  - Existing grants are revoked when the mode is turned on, and the UI shows "Restricted by Advanced Protection."
  - The suggested alternatives are Usage Stats, MediaProjection and notification listeners.
  - Source: [Gadget Hacks](https://android.gadgethacks.com/news/android-17-beta-2-blocks-popular-automation-apps/)
- Coverage says the Android 17 lock applies only if users opt into Advanced Protection. — [pk-sharma.com headline](https://www.pk-sharma.com/briefing/android-17-accessibility-lock-only-if-advanced-protection-is-on) (page not read in full)

**Play policy**
- Lagoon's Play flavor withholds Enhanced (accessibility) mode pending Play's accessibility declaration approval. This means Play requires a declaration for non-assistive accessibility use. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)

### Inferences
- For the user, who installs via Obtainium:
  - Expect to tap App info → ⋮ → "Allow restricted settings" before granting Notification access or Accessibility, and on Android 15+ possibly also overlay and Usage access.
  - Whether Obtainium's install path triggers the restriction may depend on Obtainium version and installer mode (Shizuku or the system installer). The only evidence found is the anecdote above.
  - The one-time manual toggle always works for the device owner.
- The safest architecture for longevity:
  - Build a baseline that needs no accessibility: an overlay below the status bar plus a notification listener plus UsageStats.
  - Make the AccessibilityService an optional "enhanced" layer, because Android 17 APM and Play policy both target accessibility use.
- An island pet that must sit exactly on the punch-hole and be tappable there practically needs `TYPE_ACCESSIBILITY_OVERLAY`. With `TYPE_APPLICATION_OVERLAY` it can be drawn there on many devices, since the status bar is mostly transparent, but taps in the status-bar strip go to SystemUI.
- Lagoon's README says the status bar is drawn above every app overlay. On some OEM builds the visible status-bar icons may then draw over the pet, which is worth testing.
- Touch passthrough for a game-like pet: make the overlay window wrap_content around the pet and use `FLAG_NOT_TOUCH_MODAL`, rather than a full-screen `FLAG_NOT_TOUCHABLE` window. Otherwise use alpha ≤ 0.8 for click-through windows.

### Gaps
- Android 16 overlay changes: no specific Android 16 overlay or accessibility behavior change was found in this session.
- Did not confirm whether Android 17 changes any accessibility behavior outside Advanced Protection Mode. Sources say APM only.
- Did not read the current Google Play Accessibility API policy text directly.
- Did not verify whether current Obtainium releases use the session installer in a way that avoids restricted settings on Android 15/16.

## Q4. Battery, performance and ColorOS background killing (ColorOS 16/17)

### Takeaway
ColorOS is among the most aggressive Android skins. It may stop background services, including accessibility services, at screen-off. Users need to enable Auto launch, set battery to "allow background", lock the app in recents, and keep a persistent notification. No ColorOS 17–specific overlay data was found.

### Cited Findings
- On ColorOS, dontkillmyapp reports:
  - background services are stopped each time the screen turns off, including accessibility services
  - fixes include Allow Auto Start-up, enabling the app in the startup manager and the floating app list (com.coloros.safecenter), turning off battery optimization, allowing background battery usage, locking the app in recents, and keeping a persistent notification
  - "all four core workarounds must be done together"
  - no developer-side solution is listed
  - this data is from the older Oppo F1S, and other models may be similar
  - Source: [dontkillmyapp.com/oppo](https://dontkillmyapp.com/oppo)
- Lagoon notes that some manufacturers aggressively kill background apps and offers an optional keep-alive foreground service (FOREGROUND_SERVICE_SPECIAL_USE). — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- ColorOS 16/16.1 product pages and coverage exist ([OPPO ColorOS 16](https://www.oppo.com/en/coloros16/); [Beebom on ColorOS 16.1 "Live Space" lockscreen](https://gadgets.beebom.com/news/coloros-16-1-update-launched-with-live-space-lockscreen-five-window-multitasking-new-ai-features)). These sources were not checked for overlay behavior.

### Inferences
- ColorOS has a "floating windows" permission list separate from AOSP's overlay toggle. The dontkillmyapp mention of a "floating app list" suggests the user may need to allow the app there too.
- Performance (general knowledge):
  - Keep the overlay window small.
  - Render the pet with a lightweight approach: a Canvas or Compose animation at a modest frame rate, or Lottie/Rive.
  - Pause animation when the screen is off (`ACTION_SCREEN_OFF`) and when a fullscreen or immersive app is detected.
  - A 60/120 Hz continuous animation in an always-on overlay will cost battery.
- OPPO's own "Live Alerts" / capsule UI on ColorOS is a system feature that a third-party overlay may visually collide with.

### Gaps
- No source confirms how overlays behave on ColorOS 17 specifically, or whether ColorOS 17 is released for the user's device. It needs hands-on testing.
- No battery measurements found for island apps.

## Q5. Can the overlay be positioned exactly around the punch-hole camera?

### Takeaway
Yes, approximately. The DisplayCutout API exposes the cutout's bounding rects and safe insets, and open-source islands combine automatic detection with manual calibration because OEM-reported values and rendering can be off.

### Cited Findings
- `WindowInsetsCompat.getDisplayCutout()` returns a DisplayCutout with "the safe insets and bounding box for each cutout". — [Display cutout guide](https://developer.android.com/develop/ui/views/layout/display-cutout)
- `layoutInDisplayCutoutMode` modes:
  - DEFAULT: render into the cutout only if the cutout sits within a system bar.
  - SHORT_EDGES: render into short-edge cutouts.
  - ALWAYS
  - NEVER
  - Source: [Display cutout guide](https://developer.android.com/develop/ui/views/layout/display-cutout)
- Lagoon reads the cutout from the system automatically (`CutoutDetector`, `IslandGeometry`, in dp). It also offers manual calibration of offset, size and radius, with hole, corner-hole and notch shapes. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- DynamicSpot surrounds the front camera by default. — [Android Authority](https://www.androidauthority.com/get-dynamic-island-on-android-phone-3211656)

### Inferences
- These are general API knowledge, not re-verified this session:
  - `DisplayCutout.getBoundingRectTop()` (API 29) gives a Rect in screen pixels.
  - `getCutoutPath()` (API 31) gives the exact shape.
  - `getSafeInsetTop()` gives the inset.
- Getting these values from an overlay service:
  - Read `WindowManager.getCurrentWindowMetrics().getWindowInsets().getDisplayCutout()` (API 30+).
  - Or attach a view and read its root window insets.
  - Set the overlay's `layoutInDisplayCutoutMode = ALWAYS` (or SHORT_EDGES), and use `gravity = TOP|START` with x/y from the rect.
  - Recompute on rotation and fold changes.
- Provide a manual calibration UI like Lagoon's, because OEM-reported rects sometimes include padding.

### Gaps
- Did not verify on-device accuracy of reported cutout rects on OPPO/OnePlus hardware.

## Q6. Which APIs can sense phone usage so the pet can react, and which respect privacy?

### Takeaway
The privacy-friendliest way to sense usage needs no accessibility at all:
- UsageStatsManager (Usage Access) for foreground app, app category and screen time
- screen on/off and battery broadcasts
- the step counter
- the notification listener and media sessions

An AccessibilityService can read on-screen content such as browser URLs, but that is the most invasive option, is the main target of Play policy and Android 17 APM, and should be avoided or limited to package-name-only events as Lagoon does.

### Cited Findings
- Lagoon shows a minimal-privilege accessibility pattern: `canRetrieveWindowContent=false`, consuming only window-state events (package name). Its non-accessibility mode infers the foreground app from window insets. — [Lagoon GitHub](https://github.com/ashyrr07/lagoon)
- Usage Stats and notification listener services are suggested alternatives for apps losing accessibility under Android 17 APM. — [Gadget Hacks](https://android.gadgethacks.com/news/android-17-beta-2-blocks-popular-automation-apps/)
- On Android 15, "usage access" is one of the special permissions blocked by restricted settings for sideloaded apps until the user allows it. — [Android Authority](https://www.androidauthority.com/android-15-restricted-settings-sideloading-3481098/)
- The UsageStatsManager and UsageEvents.Event API references exist ([UsageStatsManager](https://developer.android.com/reference/android/app/usage/UsageStatsManager); [UsageEvents.Event](https://developer.android.com/reference/android/app/usage/UsageEvents.Event)). A droidcon/ProAndroidDev tutorial covers reading app-usage history ([droidcon](https://www.droidcon.com/2022/02/08/accessing-app-usage-history-in-android/)). These pages were not fetched in this session.

### Inferences
These are general API knowledge, not re-verified this session.

- **UsageStatsManager** (PACKAGE_USAGE_STATS, granted via Settings → Usage access):
  - `queryEvents()` returns ACTIVITY_RESUMED/PAUSED (API 29+), SCREEN_INTERACTIVE/NON_INTERACTIVE and KEYGUARD events with millisecond timestamps.
  - It is not a push API. The app polls, for example every 1–5 s while the screen is on, and there can be small delays.
  - It is good for "which app is in front", per-app screen time, late-night use and session lengths, and for doomscrolling heuristics such as a long continuous session in one social app.
  - App category can come from `ApplicationInfo.category` (API 26+: GAME, SOCIAL, VIDEO, NEWS, PRODUCTIVITY, etc.) or a local mapping table.
  - It does **not** reveal URLs or content.
- **AccessibilityService:**
  - `TYPE_WINDOW_STATE_CHANGED` gives the package or class name in real time.
  - With `canRetrieveWindowContent=true` it can read browser URL bars and on-screen text. This is highly sensitive: it can capture passwords and messages, and it can conflict with Play policy and with Android 17 APM.
  - If used, restrict the config to `typeWindowStateChanged`, avoid content retrieval, and process on-device only.
- **NotificationListenerService:** notification counts and the source app, for example "pet notices a flood of notifications". It can see notification text, so treat that as sensitive and discard it.
- **MediaSessionManager** (needs the notification listener): playing or paused, and the track, so the pet can dance to music.
- **Screen on/off:** `ACTION_SCREEN_ON`/`OFF` and `ACTION_USER_PRESENT`, registered at runtime. Unlock counts and late-night use need no permission.
- **Battery:** `ACTION_BATTERY_CHANGED`, so the pet can be hungry when battery is low or eat while charging. No permission needed.
- **Step counter:** `Sensor.TYPE_STEP_COUNTER` requires the ACTIVITY_RECOGNITION runtime permission (Android 10+). Health Connect is an alternative, but it is a Google-centric dependency.
- **Browsing without accessibility:** there is no system API that gives a third-party app another app's URLs. The privacy-respecting option is the browser's own share intent or a bookmarklet to the pet app, which is opt-in per page.
- **Privacy design for a FOSS pet:**
  - Process on-device only, with no INTERNET permission (Lagoon is the model).
  - Store aggregates such as minutes per category per hour, not raw event logs.
  - Show a transparency screen of what the pet "knows".
  - Make each sensor opt-in.

### Gaps
- Did not fetch the UsageStatsManager docs, so exact event-latency figures and Android 16/17 changes to usage-stats APIs are unverified.
- No source checked on whether ColorOS restricts Usage Access or forcibly delays UsageStats events.

## Q7. Precedents: wellbeing pets, Android desktop pets / Shimeji, island pets

### Takeaway
On Android there are commercial, closed-source, ad-supported "notch/status-bar pet" apps such as **Yumo** and **Barpie**, plus Shimeji-style overlay apps. iOS has many Dynamic Island pet apps. No FOSS Android app was found that combines an island pet with usage-aware reactions, so that niche appears open.

### Cited Findings
- **Yumo: Status Bar & Notch Pets** (com.lexur.yumo, by One Music Player):
  - Animated pets around the camera notch and status bar, with tap reactions.
  - Characters "stay visible while you switch between apps".
  - Custom characters can be made from the user's images.
  - Free with ads and IAP, about 230K installs, 3.51★, released Aug 30, 2025.
  - Includes Firebase analytics.
  - Source: [AppGoblin Yumo](https://appgoblin.info/apps/com.lexur.yumo)
- **Barpie: Status Bar, Notch Pets** (com.barpie.statusbar.pets) is another Android listing in this category. It was not inspected. — [AppGoblin Barpie](https://appgoblin.info/apps/com.barpie.statusbar.pets)
- **Pixel Shimeji – Desktop Pet** (Lambda Technology) is an Android Shimeji-style overlay pet distributed via APKMirror. — [APKMirror](https://www.apkmirror.com/apk/lambda-technology-co-limited/pixel-shimeji-desktop-pet)
- Shimeji for Android listing: [SourceForge](https://sourceforge.net/app/shimeji/android/). On desktop there are FOSS pets such as WindowPet ([GitHub](https://www.Github.com/SeakMengs/WindowPet)) and Shijima / Shimeji for Linux ([Flathub](https://flathub.org/apps/io.github.bujjuisabee.shimelinux)).
- iOS island-pet precedents:
  - Pixel Pals, a Dynamic Island pet ([Digital Trends](https://digitaltrends.com/mobile/pixel-pals-app-iphone-14-pro-dynamic-island-pet-cute))
  - "Pixel Pet Widget: Island Pet" ([App Store](https://apps.apple.com/us/app/pixel-pet-widget-island-pet/id6445975134))
  - "Dynamic Island Pets: Meow" ([App Store](https://apps.apple.com/us/app/id6471071513))
  - Notch Pet for macOS ([App Store](https://apps.apple.com/us/app/notch-pet/id6455990267?mt=12))

### Inferences
- Yumo and Barpie show that a notch pet drawn via an overlay is viable on stock Android at scale. Their closed-source, ad- and analytics-laden nature is the gap a FOSS, no-network pet would fill.
- Wellbeing-pet precedents named in the brief (Forest, Finch, Habitica, Pou) were not researched in this session. From general knowledge:
  - Forest grows trees during focus sessions.
  - Finch is a self-care pet that grows as you complete goals.
  - Habitica gamifies habits (open source, but its server is network-based).
  - Pou is a classic care-for-pet game.
  - None of these, as far as known, live in the status bar or react to cross-app usage.
- FOSS wellbeing apps that use UsageStats or accessibility exist on F-Droid. Digipaws appears in an F-Droid forum thread about Android 14 permission problems ([F-Droid forum](https://forum.f-droid.org/t/cant-activate-permissions-for-digipaws-on-android-14/30539)). Their code is a useful reference for usage sensing, but it was not inspected.

### Gaps
- Did not verify Yumo's or Barpie's permissions (overlay vs accessibility). The listing page did not show them.
- Did not search F-Droid or IzzyOnDroid for FOSS island or pet apps. Lagoon says it is not yet on F-Droid.
- No primary sources gathered on Forest, Finch, Habitica or Pou.
