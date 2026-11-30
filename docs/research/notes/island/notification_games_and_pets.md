# Games, Animations and Virtual Pets in Tiny Android System Surfaces (Notifications, Status Bar, QS Tiles, Widgets, AOD, LED matrices) + Wild Ideas

Research date: 2026-11-29. Tool budget was limited: several sub-areas (Samsung AOD pets, Wear OS complications, Widgetable/Finch/Pou on Android, Chrome Dino) were only partly checked and are listed under Gaps.

## 1. Notification games and animations: what has been done, and what rate limits stop them

### Takeaway
People have shipped real games inside the Android notification drawer, but they are turn-based or event-driven, not frame-animated. The best examples are Google's Android Experiments entries HungerMoji (2016) and ShortStories (2017). AOSP throttles notification *updates* to about 5 per second per package, so "animation by re-posting" tops out at roughly 4–5 fps. That limit applies to the whole app across all its notifications, not to each notification.

### Cited Findings
**Rate limits (AOSP `NotificationManagerService`, read directly from source on the GitHub `aosp-mirror/platform_frameworks_base` main branch):**
- Constants: `static final int MAX_PACKAGE_NOTIFICATIONS = 50;` and `static final float DEFAULT_MAX_NOTIFICATION_ENQUEUE_RATE = 5f;`. The over-rate log is throttled with `MIN_PACKAGE_OVERRATE_LOG_INTERVAL = 5000; // milliseconds`. — [AOSP NotificationManagerService.java (GitHub mirror)](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- The enforcement code (inside `checkDisqualifyingFeatures`) carries the comment "Rate limit updates that aren't completed progress notifications". It only fires when the post is an **update**, meaning the key already exists among posted or enqueued notifications. It skips notifications where `hasCompletedProgress()` is true and auto-group summaries. When `mUsageStats.getAppEnqueueRate(pkg) > mMaxPackageEnqueueRate`, it calls `registerOverRateQuota`, logs `"Package enqueue rate is " + appEnqueueRate + ". Shedding " + key + ". package=" + pkg`, and returns false. The update is silently dropped. — [AOSP NotificationManagerService.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- The whole block is skipped for system notifications (`isSystemNotification`) and for notifications posted by a registered listener (`isNotificationFromListener`). — [same source](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- The 50-notification cap applies to new and outstanding notifications that are not FGS/UIJ (`if (!n.isFgsOrUij())`). Its log line is `"Package has already posted or enqueued " + count + " notifications.  Not showing more."`. — [same source](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- The limit can be tuned through `Settings.Global.MAX_NOTIFICATION_ENQUEUE_RATE`, which is read at boot and observed for changes (`mMaxPackageEnqueueRate = Settings.Global.getFloat(...)`). It is visible in dumpsys as `mMaxPackageEnqueueRate=`. — [same source](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- The rate is an exponential moving average of time between posts, not a fixed window. `RateEstimator` uses `RATE_ALPHA = 0.7` and `MINIMUM_DT = 0.0005`, and starts with an interarrival time of `1000.0` seconds ("assume something generous if we have no information"). Each step computes `0.7*iat_old + 0.3*dt`, and `rate = 1/iat`. — [AOSP RateEstimator.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/service/notification/RateEstimator.java)
- `NotificationUsageStats` comments say the rate is updated *after* the rate check, so that "enqueueing at slightly above the acceptable rate" doesn't lock an app out permanently. Usage stats also track `numUndecoratedRemoteViews` per package. — [AOSP NotificationUsageStats.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationUsageStats.java)
- Sound and vibration have a separate limit: `AlertRateLimiter.ALLOWED_ALERT_INTERVAL = 1000` ms, so one alert per second per package. — [AOSP AlertRateLimiter.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/AlertRateLimiter.java)
- Toasts have their own multi-window limit: 3 per 20 s, 5 per 42 s and 6 per 68 s. With the Notification Assistant enabled, posting is delayed by 200 ms (`DELAY_FOR_ASSISTANT_TIME`). — [AOSP Internals Book, ch. 28 Notifications](https://aospbooks.github.io/aosp-internal-book/28-notifications/)
- The AOSP Internals Book confirms that the 5/sec enqueue rate and the 50 active notifications per package are the main per-app limits. — [AOSP Internals Book](https://aospbooks.github.io/aosp-internal-book/28-notifications/)

**Shipped notification games (Android):**
- **HungerMoji**, an Android Experiments I/O Challenge entry, "takes place within the system notification drawer". You feed an emoji that lives in a notification by dismissing "offending" notifications and collecting bonus-point notifications. It shipped on Play and has a demo video. — [GitHub mikeroelens/HungerMoji](https://www.github.com/mikeroelens/HungerMoji); [Experiments with Google](https://experiments.withgoogle.com/hungermoji)
- **ShortStories** by Nick Rout (May 2017) is a text adventure built from Android System UI. Notifications present each scenario, themed by type with their own colors, icons, vibration patterns, sounds and emoji icons. Launcher **App Shortcuts** are the choice buttons. A dialog lists achievements. Stories are defined in XML (Story/Choice/Scenario/Achievement/Finish). It needs Android 7.1+ and is Apache-2.0. — [GitHub ricknout/shortstories](https://www.github.com/ricknout/shortstories); [Experiments with Google](https://experiments.withgoogle.com/shortstories)
- **Home Screen Arcade** runs Invaders, Block Drop (a Tetris-like), Maze-Man (Pac-Man) and Pinball on the home screen. The game is drawn in a **live wallpaper** (`GameWallpaperService` `onDraw` to Canvas). **Widgets are the controllers**, sending broadcasts to the wallpaper service. **Score, level and status are shown in a heads-up notification.** GPL-3.0. — [GitHub StringMon/homescreenarcade](https://github.com/StringMon/homescreenarcade); [Experiments with Google](https://experiments.withgoogle.com/home-screen-arcade)

**Precedents on other platforms:**
- iOS 8 widgets: Overglide was "a game contained inside the iOS Notifications Center". — [PhoneArena](https://www.phonearena.com/news/Pull-down-and-play---Overglide-is-a-game-contained-inside-the-iOS-Notifications-Center_id62763); [TidBITS: "Overglide Pushes the Limits of iOS 8 Widgets"](https://tidbits.com/2014/11/21/funbits-overglide-pushes-the-limits-of-ios-8-widgets/). Steve the Jumping Dinosaur was "a simple game you can play from the iOS notification center". — [TechCrunch 2016](https://techcrunch.com/2016/04/19/steve-the-jumping-dinosaur-is-a-simple-game-you-can-play-from-the-ios-notification-center). Other examples include PePe – Notification Game Widget ([App Store](https://apps.apple.com/us/app/pepe-notification-game-widget/id1124657067?uo=4)) and Widget Bomb ([App Store](https://apps.apple.com/be/app/widget-bomb/id1475855829)).
- macOS Big Sur: Neil Sardesai built a playable Flappy Bird inside an interactive notification with the UserNotificationsUI framework. Mouse clicks stand in for taps, and the game is based on a PlayCanvas clone by Will Eastcott. — [MacRumors, Apr 2021](https://macrumors.com/2021/04/11/flappy-bird-interactive-macos-notification)

### Inferences
- **Practical frame-rate ceiling for "flipbook" animation by updating one notification:** about 5 updates per second, sustained, for the whole package. The check is `rate > 5`, and the estimate is an EMA, so steady posting at ≤4–5 Hz stays under it. With alpha 0.7, a few faster posts in a row get through before the EMA catches up. The cold-start interarrival of 1000 s also means a brief burst is tolerated after a long idle period. Anything faster gets silently dropped ("Shedding"). Budget about 4 Hz to leave headroom, and remember every notification the app owns shares that budget.
- **Exploits and loopholes that are visible in source (I have not tested them, so they may break on OEM builds):** (a) the rate check only applies to *updates*, so posting a *new* key each frame is not rate-limited, but it is capped at 50 outstanding notifications and churns the shade; (b) updates with completed progress are exempt; (c) system apps and notification listeners are exempt; (d) on a test device, `adb shell settings put global max_notification_enqueue_rate <n>` should raise the limit, since the setting is read from `Settings.Global`. Do not rely on any of these in production.
- Sound and haptics are limited to about one alert per second, so a rhythm or Morse game can't drive buzzes through notification alerts faster than 1 Hz. Use the `Vibrator` API directly from the app process instead.
- Every successful notification game found is **event- or turn-driven** (dismissing notifications, choosing actions), not real-time. That matches the throttle. When the visuals needed real frame rates (Home Screen Arcade), the developers moved rendering to a surface that isn't throttled (a live wallpaper) and kept notifications for HUD/status.
- The older log text reportedly read "Shedding events". The current main branch logs `Shedding <key>`. Search hits on /e/OS forks matched the older wording, but I did not open them to confirm.

### Gaps
- I couldn't confirm the exact date of the GitHub `aosp-mirror` snapshot I read. It already contains Android 16 `ProgressStyle` and references `isFgsOrUij`, so it is at least Android 16-era. OEM skins (One UI, HyperOS, ColorOS) may change these values, and I found no source on that.
- I found no source measuring real frame rates achieved by animated-notification hacks. The ~4–5 fps figure is derived from source code, not benchmarked.
- I did not verify whether SystemUI does any extra coalescing, or whether status-bar chip / Live Update rendering throttles beyond `NotificationManagerService`.
- Chrome's offline Dino game is not playable from a notification as far as I found. I found no Android "Snake in the notification shade" app with a usable source.

## 2. Widgets, Quick Settings tiles, status bar, AOD, LED matrices and watch surfaces: games and pets

### Takeaway
Virtual pets have lived in tiny surfaces for a long time. Android's own Neko easter egg (Android 7, and again in 11) is a Quick-Settings-tile-plus-notification pet collector. There are home-screen Tamagotchi widgets (Tamago, 2013) and, in 2026, a Tamagotchi on the Nothing Phone's Glyph LED matrix. Widgets get frequent updates only from user interaction or app-driven pushes; scheduled updates are limited to 30-minute periods.

### Cited Findings
- **Android Nougat "Android Neko"** (Neko Atsume clone): you enable it from the Settings version easter egg and add the "Android Neko" Quick Settings tile. Tapping the tile shows an empty dish; you add food and "eventually a cat will appear". Cats are numbered, kept in a list opened by long-pressing the tile, and can be renamed and shared. — [Android Police, Jul 2016](https://www.androidpolice.com/2016/07/18/gotta-catch-em-android-7-0-easter-egg-basically-pokemon-go-cats/); also [GSMArena](https://www.gsmarena.com/android_nougat_easter_egg_is_a_neko_atsume_clone-blog-19480.php). Android 11 brought back a cat-collecting game. — [Gadget Hacks](https://android.gadgethacks.com/how-to/unlock-android-11s-easter-egg-cat-game-0326882)
- **Neko7** (community remake/port) is played from a notification drawer tile next to Wi-Fi/Bluetooth. You choose food, close the app, and "you get a notification when the kitty comes". It is compatible with the sibling project Neko11. — [GitHub queuejw/Neko7](https://github.com/queuejw/Neko7)
- **Tamago** (XDA, Oct 2013, Android 4.0+) is a Tamagotchi that lives as a home-screen widget rather than a standalone app. It needs real-time care (feed, heal, play), evolves with good care, sleeps on its own, responds to touch, can follow silent mode, and only asks for vibration permission. — [XDA Developers](https://www.xda-developers.com/tamago-tamagotchi-widget-for-android/)
- **NonoGotchi (beta, March 6, 2026)** is a virtual pet for the Nothing Phone 3 **Glyph LED matrix**, and the Phone (4a) Pro's 13×13 matrix "makes things interesting". It has five life stages (Egg to Adult) and feed/clean/play/pet buttons on screen. Shaking the phone or pressing back wakes it. Live weather shows on the Glyph as rain, snow or sun. Haptics make it "tap and purr". It is closed and in Play private testing, with no source. — [Nothing Community](https://nothing.community/d/53855-nonogotchi-beta-a-tamagotchi-for-your-glyph-display)
- Commercial pet widgets on iOS include **WidgetPet!** ([App Store](https://apps.apple.com/au/app/widgetpet/id1533559619)), **Widgetable** (lock-screen widgets with shared pets; [App Store](https://apps.apple.com/us/app/widgetable-lock-screen-widget/id1641107226?uo=4)) and **Pex: Pixel Pet Watch & Widget** ([App Store](https://apps.apple.com/kh/app/pex/id6465689770)). I only saw the listing titles, not the details.
- A desktop analogue is *Nanomon Virtual Pet*, "a desktop game the size of a Discord notification". — [Epic Games Store news](https://store.epicgames.com/news/adopt-a-friend-in-nanomon-virtual-pet-a-desktop-game-the-size-of-a-discord-notification)
- **Widget update rules:** `updatePeriodMillis` doesn't support values under 30 minutes. For more frequent updates, use `WorkManager` (which has App Standby Bucket limits) or update in response to user interaction. `partiallyUpdateAppWidget` is meant for lightweight text or visibility changes. Don't swap images through partial updates, because image allocations pile up in the cached RemoteViews and "can push the widget over the system bitmap memory limit on Android 17 (API level 37) and higher." The docs give no numeric quota for `updateAppWidget`. — [Android Developers: Create an advanced widget](https://developer.android.com/develop/ui/views/appwidgets/advanced)
- **Quick Settings tiles** are an official API (`TileService`) for custom app tiles. — [Android Developers: Quick Settings tiles](https://developer.android.com/develop/ui/views/quicksettings-tiles)

### Inferences
- The Neko easter egg is the closest first-party precedent for a "pet in system UI": a tiny surface for the interaction (the QS tile), a delayed random reward delivered through a notification, and a collection screen. It maps directly onto an island or Live Update loop: put out food, wait, then a chip or notification announces a visitor.
- Widgets suit stateful pets that change on taps or events, not continuous animation. Home Screen Arcade's split (widget as controller, other surface as renderer, notification as HUD) is a reusable pattern.
- NonoGotchi shows the market finds 13×13-ish pixel displays enough for a pet. A Live Update chip or ProgressStyle bar has even fewer "pixels" (see section 5).

### Gaps
- I did not research Samsung AOD pet/sticker features, Pixel AOD, or Wear OS complication/tile pets in this pass. I also did not check the Android listings for Widgetable, Finch or Pou, or whether they have notification-based pets.
- I found no example of a Quick Settings tile *game* beyond Neko. Tile icon/label changes through `Tile.updateTile()` could in theory animate, but I found no source documenting achieved rates.
- I found no documented "status bar icon animation hack" for third-party apps. Status bar small icons are static per post, so animating one would mean re-posting, which hits the 5/s update limit.

## 3. Tamagotchi mechanics that fit an island or Live Update

### Takeaway
The proven mechanics are slow decay of needs, delayed or random events, evolution stages, care actions, and reactions to the device (shake, weather, silent mode, haptics). All of them run on the order of seconds to hours, far below the ~5 Hz notification budget. Action buttons are the right input for feed, play and clean.

### Cited Findings
- Tamago: real-time care (feed/heal/play), evolution on good care, autonomous sleep, touch interaction, and respecting silent mode. — [XDA](https://www.xda-developers.com/tamago-tamagotchi-widget-for-android/)
- NonoGotchi: five growth stages, feed/clean/play/pet, wake on shake or back button, live weather on the pet display, haptic "tap and purr", and a hidden easter egg. — [Nothing Community](https://nothing.community/d/53855-nonogotchi-beta-a-tamagotchi-for-your-glyph-display)
- Neko: put food out, then a random delayed visitor arrives and is announced by notification, followed by collect, rename and share. — [Android Police](https://www.androidpolice.com/2016/07/18/gotta-catch-em-android-7-0-easter-egg-basically-pokemon-go-cats/); [Neko7](https://github.com/queuejw/Neko7)
- ProgressStyle notifications support `addAction()` buttons. The docs recommend "useful actions that streamline the journey" and frequent updates as state changes. — [Android Developers: Progress-centric notifications (Android 16)](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- Live Update / promoted-ongoing eligibility (`Notification.hasPromotableCharacteristics()`): it must be colorized, an ongoing event, have a title, not be a group summary, have **no custom views** (`!containsCustomViews()`), and use a promotable style. — [AOSP Notification.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)

### Inferences
- Suggested island mapping:
  - **Hunger/mood bars** go in ProgressStyle segments.
  - **"Feed", "Play" and "Pet"** become notification actions that fire PendingIntents to a BroadcastReceiver, update state, and re-post.
  - **Decay** runs on a coarse schedule (WorkManager or AlarmManager every N minutes), which costs nothing against the rate limit.
  - **Device reactions** use broadcasts the app can still receive: charging (`ACTION_POWER_CONNECTED`), screen on/user present, step counter, time of day.
  - **Life stages** swap the large icon or tracker icon.
- Because custom RemoteViews disqualify promotion, the pet's "face" has to come from standard fields: the small and large icon, the ProgressStyle tracker icon, title or text with emoji, and the short critical text in the chip. Emoji faces (like HungerMoji's) are a natural fit.
- The Neko pattern of "set it up, wait, get surprised" fits Live Updates' model of a long-running ongoing activity better than a twitch game does. One open question: a permanent pet may not count as a legitimate "ongoing activity" under Live Update policy. Other researchers should cover policy.

### Gaps
- I found no shipped example of a Tamagotchi implemented specifically as an Android 16 Live Update or promoted ProgressStyle notification as of this research date.
- I did not verify Google Play policy on whether an always-on pet qualifies for Live Update promotion.

## 4. Turn-based or idle games that fit within ~5 updates per second and action buttons

### Takeaway
Existing examples confirm that branching choices (ShortStories), dismiss/collect mechanics (HungerMoji) and status-HUD notifications (Home Screen Arcade) work. Idle clickers, rock-paper-scissors, trivia, choose-your-own-adventure and reflex countdowns all fit easily within the throttle, because each user action produces one update.

### Cited Findings
- ShortStories proves multiple-choice adventures driven by system UI. Choices were launcher App Shortcuts rather than notification actions, and the scenarios were notifications with themed vibration and sound. — [GitHub ricknout/shortstories](https://www.github.com/ricknout/shortstories)
- HungerMoji proves gameplay made of notification-level gestures: dismissing bad notifications and collecting bonus ones. — [GitHub mikeroelens/HungerMoji](https://www.github.com/mikeroelens/HungerMoji)
- Home Screen Arcade shows a notification working as a live score and level HUD for a game rendered elsewhere. — [GitHub StringMon/homescreenarcade](https://github.com/StringMon/homescreenarcade)
- Updates that reach completed progress are exempt from the enqueue-rate check (`!r.getNotification().hasCompletedProgress()`). — [AOSP NotificationManagerService.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java)
- Alerts are limited to one per 1000 ms. — [AOSP AlertRateLimiter.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/AlertRateLimiter.java)

### Inferences
- **Fits well (1 update per action or per tick of ≥250 ms):**
  - Idle clicker, where the "Tap" action adds currency and the progress bar fills toward the next upgrade.
  - Rock-paper-scissors, with three action buttons.
  - Trivia: question in the title, up to three answer actions, which is the usual visible action count.
  - Choose-your-own-adventure, ShortStories-style but using actions instead of App Shortcuts.
  - Higher/lower, and dice or slot spins shown as a 3–5 frame tumble at about 4 Hz.
  - Reflex game: "Wait..." becomes "TAP NOW!" after a random delay, and the reaction time is measured from the action PendingIntent's arrival. Expect tens to hundreds of ms of IPC latency noise.
  - Pomodoro pet, where the bar is the timer and the pet grows per session.
- **Fits poorly:** Flappy, Snake, Dino or anything needing ≥10 fps or continuous input. Live Updates also forbid custom views, so the macOS-style interactive notification isn't reproducible there.
- A trick for a "free" final frame: an update reaching completed progress (progress == max) bypasses the rate check, so a win or level-up moment can always post even when the app is near the limit.

### Gaps
- I found no published example of trivia, RPS or an idle clicker built purely on Android notification action buttons. They are plausible but undocumented.
- I didn't verify how many action buttons a promoted Live Update shows in the expanded shade or on the lock screen, or whether the status-bar chip itself is tappable for in-place actions.

## 5. Experimental and wild ideas (high temperature)

### Takeaway
The most interesting constrained "display" is Android 16 `ProgressStyle`. In source, it counts up to 15 valid segments toward its max, takes coloured points, and has a movable tracker icon. That makes it a crude 1-D pixel strip, health bar or visualizer, but SystemUI adjusts the colours for contrast, so exact colours aren't guaranteed. On-device LLMs (Gemini Nano through ML Kit GenAI APIs) exist and could voice a mascot, but I found no shipped notification-mascot example.

### Cited Findings
- ProgressStyle: segments "colorize a span of the journey", points "mark discrete milestones", and `setProgressTrackerIcon(Icon)` "sets the icon that moves along the progress bar". Each segment and point has `setColor()`. — [Android Developers: Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- In source, `ProgressStyle` defines `MAX_PROGRESS_SEGMENT_LIMIT = 15` and `MAX_PROGRESS_STOP_LIMIT = 5`, with `DEFAULT_PROGRESS_MAX = 100`. `getProgressMax()` sums only the first 15 valid (length > 0) segments. Points outside `[0, totalLength]` are dropped, and segments with length ≤ 0 are skipped. — [AOSP Notification.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)
- **Colours are adjusted:** `sanitizeProgressColor` "Finds steps and points fill color with sufficient contrast over bg (1.3:1) that has the same hue as the original color, but is lightened or darkened". A transparent colour falls back to the default. — [AOSP Notification.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)
- The tracker icon is scaled down to the tracker size (`mTrackerIcon.scaleDownIfNecessary(progressTrackerWidth, progressTrackerHeight)`) and converted to ashmem. — [AOSP Notification.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)
- Promotion requires no custom views. — [AOSP Notification.java `hasPromotableCharacteristics()`](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)
- Gemini Nano is available to Android developers on-device (AICore), with ML Kit GenAI APIs announced in August 2025. Google also blogged on Android on-device inference in July 2026. I saw these pages only as search results and did not read them. — [Android Developers: Gemini Nano](https://developer.android.com/ai/gemini-nano); [Android Developers Blog, Aug 2025](https://android-developers.googleblog.com/2025/08/the-latest-gemini-nano-with-on-device-ml-kit-genai-apis.html?hl=en); [Android Developers Blog, Jul 2026](https://android-developers.googleblog.com/2026/07/android-on-device-inference.html?debug=true)
- NonoGotchi pairs a tiny-display pet with haptics ("tap and purr") and live weather, which shows the multi-sensory approach in a shipped beta. — [Nothing Community](https://nothing.community/d/53855-nonogotchi-beta-a-tamagotchi-for-your-glyph-display)

### Inferences (speculative idea list; none verified as built)
1. **ProgressStyle as a 15-"pixel" strip.** Each segment is a pixel, its colour is the value (shifted by the 1.3:1 contrast adjustment), and its length is the width. Points add up to about 5 markers. That allows a 1-D Pong, a "health bar plus XP points" display, a lane-runner where the tracker icon dodges coloured obstacle segments at about 4 Hz, or a scrolling marquee.
2. **The tracker icon as a sprite.** Swapping the tracker Icon bitmap every update gives a walking pet moving along the bar: a 4 fps walk cycle plus progress = position. This may be the best "animated mascot in a Live Update" within the rules.
3. **Music visualizer.** Map FFT band energies to segment lengths or colours at ≤4 Hz. It would be choppy, but since rate limits apply per package, a media app doing this would starve its own other notifications.
4. **Morse or rhythm games** through direct `Vibrator` haptics in the app process (notification alerts are capped at 1/s), with action buttons as the tap input.
5. **LLM mascot.** A Gemini Nano or small local model writes one-line quips for the chip's short text or the title, triggered by events (charging, morning, step goal, long screen time). Generation is slow, but quips only need to change every few minutes, so latency doesn't matter.
6. **Neko-style "visitor" loop.** Put out food with a button, then a random creature arrives hours later as a promoted update. It is collectible and shareable.
7. **Pomodoro pet.** The ProgressStyle timer doubles as the pet's "growing" bar, the tracker icon is the pet, and segment colours mark work and break phases.
8. **Home Screen Arcade split for real-time play.** Render the real game in a live wallpaper or a tiny floating overlay, and use the island or Live Update purely as a HUD and controller.
9. **"Sacrificial" new-key frames.** The rate check only applies to updates, so new notifications could flash brief effects. This is limited to 50 outstanding and is very spammy. A curiosity, not a recommendation.

### Gaps
- I found no community discussion (Reddit, XDA, HN) of using ProgressStyle segments as a pixel display, or of LLM mascots in notification chips. The ideas above are original inferences.
- I couldn't confirm how many segments SystemUI actually *renders* (the 15 limit is confirmed in `getProgressMax()` only), the minimum rendered segment width, or how the status-bar chip, as opposed to the expanded notification, displays ProgressStyle.
- I didn't verify Gemini Nano device availability or quotas for background, notification-triggered use.

## 6. Open-source code to learn from

### Takeaway
There are few but useful repos: HungerMoji (a notification-drawer game), ShortStories (Apache-2.0, system-UI text adventure), Home Screen Arcade (GPL-3.0, widget controllers plus wallpaper renderer plus notification HUD), Neko7/Neko11 (QS tile pet with notification arrivals), and the AOSP sources for the exact limits and the official Live Updates sample.

### Cited Findings
- HungerMoji — [github.com/mikeroelens/HungerMoji](https://www.github.com/mikeroelens/HungerMoji) (license not shown on the repo page)
- ShortStories — [github.com/ricknout/shortstories](https://www.github.com/ricknout/shortstories) (Apache-2.0, Android 7.1+)
- Home Screen Arcade — [github.com/StringMon/homescreenarcade](https://github.com/StringMon/homescreenarcade) (GPL-3.0)
- Neko7 — [github.com/queuejw/Neko7](https://github.com/queuejw/Neko7) (license not stated on the page)
- Official Live Updates sample (linked from the ProgressStyle docs) — [android/platform-samples live-updates](https://github.com/android/platform-samples/tree/main/samples/user-interface/live-updates); see [Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- AOSP limits: [NotificationManagerService.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/NotificationManagerService.java), [RateEstimator.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/service/notification/RateEstimator.java), [AlertRateLimiter.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/notification/AlertRateLimiter.java), [Notification.java](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/app/Notification.java)
- A Jetpack Glance–tagged number-puzzle repo showed up in search ([github.com/ddxv/numberpuzzle](https://github.com/ddxv/numberpuzzle)), but I did not open it to confirm it is a widget game.

### Inferences
- For a Live Update pet, the most transferable code is probably ShortStories' XML-driven scenario engine (adapted to action buttons) combined with the platform Live Updates sample.

### Gaps
- I found no open-source Android 16 Live Update game or pet.
- I did not check the licenses of HungerMoji and Neko7 beyond the repo landing pages.
