# Apple Dynamic Island & Live Activities: Creative/Experimental Prior Art (2022 – Nov 2026)

Scope note: Research done 2026-11-29. Sources are primary where possible (Apple developer docs/HIG fetched as Markdown, App Store listings, GitHub), plus press (MacRumors, TechCrunch, Engadget, MacStories, iDownloadBlog, Inverse). Several items the brief named ("Island Ball", "Lumy", a "Doodle Jump"-style island game) could not be verified and are listed as gaps.

## 1. Games and pets: what was built, and is it inside the island (Live Activity) or an in-app animation around it?

### Takeaway
Nearly every "game in the Dynamic Island" is an in-app trick: the app runs full-screen and draws its own graphics next to the island cutout, using it as a target or stage. That only works while the app is in the foreground. Real Live Activity versions of games and pets show slow-changing state (score/HP, a pet sprite) and are limited by Apple's rules: system-controlled animation, budgeted updates, and an 8-hour lifetime. The pet that "lives in the island" started as an in-app animation and only later became a Live Activity.

### Cited Findings
**Hit the Island (Sept 2022)**
- Free Pong-style game released Sept 16, 2022 by Kriss Smolka (maker of WaterMinder/HabitMinder). You bounce a ball up from the bottom of the screen into the Dynamic Island to score; each hit is a point; the game speeds up and adds extra balls or shrinks the paddle. The island "reacts and animates when it's struck." On iPhones without a Dynamic Island, the notch is the target. MacRumors doesn't say whether it uses Live Activities. — [MacRumors](https://www.macrumors.com/2022/09/16/hit-the-island-dynamic-island-game-iphone-14-pro/)
- (Inference from the gameplay: real-time ball physics at game frame rates is impossible inside a Live Activity (see section 2), so this is an in-app full-screen game that treats the cutout as a collision target.)
- Other launch-era "island game" coverage exists (Tom's Guide on a Dynamic Island game concept; MacTrast and Digit roundups; the "Bouncy Hero - Go To Island" App Store listing; a "Pong Island" itch.io project). I only saw these as search-result titles and did not read them. — [Tom's Guide](https://www.tomsguide.com/news/theres-an-iphone-14-pro-dynamic-island-game-concept-and-it-needs-to-become-reality), [MacTrast](https://www.mactrast.com/2022/09/games-that-use-iphone-14-pros-dynamic-island-yes-please/), [Bouncy Hero App Store](https://apps.apple.com/us/app/-/id6443822058), [Pong Island itch.io](https://huguito-spain.itch.io/pong-island)

**Pixel Pals (Christian Selig: Apollo feature, then a standalone app)**
- Sept 2022: Apollo for Reddit added "Pixel Pals," a critter (cat, dog, hedgehog, fox, axolotl…) that sits on the iPhone 14 Pro's Dynamic Island **only while Apollo is open**. Engadget doesn't describe it as a Live Activity. Users of other iPhones could add the creatures as iOS 16 Lock Screen widgets. Selig: "I added a cat that lives up there like a tamagotchi." — [Engadget](https://www.engadget.com/apollo-reddit-iphone-14-pro-dynamic-island-pixel-pals-update-221206984.html)
- Pixel Pals as a Live Activity (iOS 16.1 era): the pet "runs around the outside edge of the Dynamic Island." Its Settings/Feed/Play buttons opened the main app, because at the time buttons in a Live Activity could not act in place. — [MacStories iOS 16.1 roundup](https://www.macstories.net/reviews/ios-16-1-and-apps-with-live-activities-the-macstories-roundup-part-1/)
- Apollo also added Live Activities for following comment threads (Oct 2022). I saw only the 9to5Mac headline/URL, not the article. — [9to5Mac](https://9to5mac.com/2022/10/26/apollo-reddit-follow-comments-live-activities/)
- Pixel Pals 2.0 (iOS 17, Sept 2023): pets run around the Dynamic Island, appear on the Lock Screen through Live Activities, and appear in StandBy. Interactive Home Screen widget minigames include PixelQuest, 2048, Eternal Scroll, and a fidget "Widget Spinner." Other features: friends, battles, "Morphs," and farming. Selig said PixelQuest needed procedural chunk loading because "loading the full massive map was crashing" (widget memory limits). Apollo shut down in 2023 over Reddit's API pricing. — [TechCrunch 2023-09-22](https://techcrunch.com/2023/09/22/pixepixel-pals-delivers-a-cute-and-clever-update-that-takes-advantage-of-new-ios-features)
- The standalone Pixel Pals app reached 50k subscribers after Apollo's shutdown (TechCrunch headline, Oct 2023). — [TechCrunch](https://techcrunch.com/2023/10/18/reddit-may-have-killed-apollo-but-the-developers-new-pixel-pals-app-has-hit-50k-subscribers)
- **Still alive (Nov 2026):** the App Store listing shows version 2.1 dated Nov 13, with 2.0.21 (11/11/2025) adding iOS 26 fixes. It has a 4.6★ rating from about 38K ratings, 18 animals, and requires iOS 18.3+. Changelog notes: pals made "slightly larger in the Dynamic Island" (2.0.21), and Live Activity/Dynamic Island bug fixes (2.0.19). Premium lets you pin two animals at once on supported devices and adds extras for "iPhone Duo" users ("Palccordion," "Food Launcher"). Pricing is inconsistent on the page: the description says $1.49/mo or $9.99/yr; the in-app purchase list shows $1.99/mo, $14.99/yr and $49.99 lifetime. — [App Store](https://apps.apple.com/app/id6443919232)

**Pixel Pets: Cute, Widget, App (Twinstar Creatives)**
- A virtual pet on the Home Screen, Lock Screen, and Dynamic Island/Live Activities; 8 pets with moods that need daily feeding and exercise. A reviewer asked for feeding from the Dynamic Island, which suggests that isn't supported. Rated 4.7★ from about 5.1K ratings; latest version 3.8 (Oct 29, year not shown). Freemium: $9.99 lifetime or a $4.99/mo subscription. — [App Store](https://apps.apple.com/us/app/pixel-pets-dynamic-island/id6444085825)

**Dynamic Games: Games on Island (Juyong Bak / SunDragon)**
- Mini-games "on Dynamic Island": Shoot the Island (fight the island), a spaceship-landing game, a block-building game, and a jumping game. Includes ticket and gacha pets and ad-supported continues. Latest version 1.3.3 from Feb 6, 2024 (looks dormant). 4.5★ from 17 ratings. The listing doesn't say whether it uses Live Activities. — [App Store](https://apps.apple.com/us/app/id6443782791)

**Dynamic Games: "Mini Games for Dynamic Island" (Beijing Ningdom Technology, 2025–26)**
- 11 mini-games (Bubble, Shooter, UFO, Spider, Smash, Stack, Miner, Gap, Breakout, Fall…) "inspired by Dynamic Island," controlled by tap, pull-and-release, hold, or tilt. First version 1.0.0 on 10/29/2025; still updated (v1.10.0). Ad-supported. Tilt and hold controls mean these are in-app games. — [App Store](https://apps.apple.com/us/app/id6754604670)
- Other island-game listings seen only in search results: "DynamicSmash" and "Dynamic Shooter." — [DynamicSmash](https://apps.apple.com/vc/app/dynamicsmash/id6738095901), [Dynamic Shooter](https://apps.apple.com/hn/app/dynamic-shooter/id6737578519)

**Pippet (Naveen Raj / PlayPal Apps, ©2026): the clearest hybrid design**
- "A creature lives in your Dynamic Island." You tap to fire at incoming asteroids, bombs, and bosses. The gameplay is in-app; **during a run, a Live Activity shows score and HP in the Dynamic Island** (on the Lock Screen and in Notification Center on devices without one). Endless survival with bosses, combos, power-ups, a daily challenge, 28 achievements, and 10 skins. $3.99 one-time Pro, no ads, collects no data, works offline. iOS 17+, 2.1 MB. — [App Store](https://apps.apple.com/lb/app/pippet/id6768132230)

### Inferences
- There are three technical patterns:
  - **(a) In-app "around the cutout" games.** Hit the Island, Dynamic Games, and Apollo's original Pixel Pals: full frame rate, but only while the app is open.
  - **(b) Live Activity "ambient" presence.** The Pixel Pals and Pixel Pets Live Activities: persistent, but low frame rate and system-animated.
  - **(c) Hybrid.** Pippet: play in-app, mirror the score and state to the island.
- For an Android island app (a system-overlay window drawn above other apps), pattern (a)'s full frame rate *and* pattern (b)'s persistence are both possible at once. Android removes the main constraint iOS developers fought against.
- The lasting hits are pets and companions (Pixel Pals still updated in Nov 2026, about 38K ratings) rather than arcade games (Dynamic Games 2022 dormant since 2024). "Something cute that lives there" kept people engaged longer than "a game that uses the cutout."

### Gaps
- "Island Ball," "Lumy," and a "Doodle Jump"-style island game: I found no reliable sources in this pass. "Lumy" may be a sun/golden-hour app rather than a game; unverified.
- Exact implementation of Hit the Island (Live Activity or not) is not confirmed by any source; it's inferred.
- Whether Hit the Island is still on the App Store in 2026: not checked.
- Generic Tamagotchi-style island pets, mostly Chinese-market listings such as "Pixel Pet Widget: Island Pet" (id6445975134), were seen in search but not examined.

## 2. Live Activities technical constraints (what limits developers hit)

### Takeaway
Live Activities are a server-driven or app-driven display of a small, strictly limited data payload. The system renders it, animates it with transitions of at most 2 seconds, gives it no network access, enforces an 8-hour lifetime and a 4 KB data cap, budgets push updates, and gives apps no control over when the island expands. Apple has tightened these rules over time; iOS 18 closed the "hole" that allowed near-real-time updates. Creative uses that worked did so by putting the moving parts into system-rendered primitives: timer text, progress views, and transitions.

### Cited Findings
**Lifetime and size**
- A Live Activity can be active up to **8 hours**. After that the system ends it and removes it from the Dynamic Island, but it can stay on the Lock Screen up to 4 more hours (**12 hours max**). — [Apple: Displaying live data with Live Activities](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- "Static and dynamic data for a Live Activity, including data for ActivityKit updates and ActivityKit push notifications, can't exceed a combined size of **4 KB**." — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)

**Sandbox and assets**
- "Each Live Activity runs in its own sandbox, and, unlike a widget, a Live Activity **can't access the network or receive location updates**." Updates must come from the app through ActivityKit or from ActivityKit push. — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- Image assets must be no larger than the presentation size; "If you use an image asset that's larger … the system might fail to start the Live Activity." — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)

**Animation**
- "The system **ignores any animation modifiers** — for example, withAnimation and animation(_:value:) — and uses the system's animation timing instead." Built-in transitions: opacity, move(edge:), slide, push(from:), numericText(countsDown:). Custom timing curves are allowed for data changes. No animations run in Always-On reduced luminance. — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- HIG: Live Activities "use system and custom animations with a **maximum duration of two seconds**." — [Apple HIG: Live Activities](https://developer.apple.com/design/human-interface-guidelines/live-activities.md)

**Interactivity**
- Buttons and toggles must use App Intents (iOS 17+) and do nothing in CarPlay. — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- Before that (iOS 16.1), Live Activity buttons generally just opened the app. MacStories called this "a limitation of how Live Activities work." — [MacStories](https://www.macstories.net/reviews/ios-16-1-and-apps-with-live-activities-the-macstories-roundup-part-1/)

**Starting**
- An app generally must be in the foreground to start a Live Activity. Exceptions: a `LiveActivityIntent` (e.g. a Control Center control), push-to-start, and scheduled starts (which require an AlertConfiguration). "Transient" Live Activities (`ActivityStyle.transient`) appear in the extended presentation while a task is active and end when the user locks the phone, collapses the island, or taps outside it. — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)

**Push budgets and frequency**
- "The system allows for a certain budget of ActivityKit push notifications per hour." Priority 10 counts against the budget and may be throttled. Priority 5 "doesn't count toward the budget."
- `NSSupportsLiveActivitiesFrequentUpdates` raises the limit for things like basketball games, but users can turn it off in Settings.
- Push-to-start became available after iOS 17.1. Broadcast channels arrived in iOS 18, and you can't start an activity with a broadcast.
- No numeric budget is published.
- Source for all of the above: [Apple: ActivityKit push notifications](https://developer.apple.com/documentation/activitykit/starting-and-updating-live-activities-with-activitykit-push-notifications.md)
- Push-to-start has its own fixed on-device budget. Apple DTS: "The budget is fixed and there is nothing you can do to increase it… If you need to push to start more than 10 activities, you would need to expand the time." Frequent-updates doesn't help push-to-start. — [Apple Dev Forums thread 799505](https://developer.apple.com/forums/thread/799505)
- **iOS 18 crackdown:** Apple removed the "more frequent updates" switch. Updates arrive roughly every 5–15 s instead of near-continuously. Apple to developer Nico (bike-speed app): "Live Activities were never intended to be used to create real-time experiences… That we allowed this was a hole in the API. That hole is fixed in iOS 18." Apple cited disk writes ("NAND wear") and syncing to Apple Watch. Countdown/timer text is unaffected because the system renders it from an end date. — [iDownloadBlog](https://www.idownloadblog.com/2024/09/03/ios-18-live-activities-no-real-time-updates/)

**Presentation control**
- Apps cannot force the island to expand or stay expanded. Expansion comes from a long press, a brief moment after start or update, or an update with an `AlertConfiguration`. Update frequency and APNs priority only affect content delivery. (Source is a forum-thread answer, summarized.) — [Apple Dev Forums thread 780678](https://developer.apple.com/forums/thread/780678)

**Multiple activities and sizes**
- Multiple activities: the minimal presentation shows up to three in the island (one attached, others detached circles/ovals). `relevanceScore` picks which of an app's activities gets the island. — [HIG](https://developer.apple.com/design/human-interface-guidelines/live-activities.md), [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- 2026 docs: "iPhone 18 Pro displays two simultaneous Live Activities in the Dynamic Island," each compact with reduced width. A new `isDynamicIslandLimitedInWidth` environment value covers landscape, "iPhone Duo," and multiple activities. Limited-width layouts must fit a **28 pt circle** (HIG changelog Oct 13, 2026). — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md), [HIG](https://developer.apple.com/design/human-interface-guidelines/live-activities.md)
- **Size specs (pt):**
  - 430×932 screen: compact 62.33×36.67; minimal 36.67–45×36.67; expanded 408×84–160; Lock Screen 408×84–160.
  - 393×852 screen: compact 52.33×36.67; expanded 371×84–160.
  - The system may truncate a Live Activity taller than 160 pt.
  - Sources: [HIG](https://developer.apple.com/design/human-interface-guidelines/live-activities.md), [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)
- Where Live Activities appear now: Lock Screen, Dynamic Island, StandBy (scaled 2×), Mac menu bar (clicking opens iPhone Mirroring), Apple Watch Smart Stack, CarPlay Dashboard. — [HIG](https://developer.apple.com/design/human-interface-guidelines/live-activities.md)

### Inferences
- **What worked despite the limits:**
  - Timers and countdowns (system-rendered `Text(timerInterval:)` / numericText).
  - Progress bars and ETAs, where the system interpolates between updates.
  - Pets as a few sprite frames swapped through image content transitions.
  - Scores that change rarely.
- **What failed:** real-time telemetry (bike speed), smooth custom animation, and games at frame rate.
- **Android island lesson:** the iOS limits are policy choices (battery, NAND wear, privacy, attention), not physics. An Android overlay app *can* do real-time, but should borrow the good parts:
  - Glanceable compact/minimal/expanded states.
  - Priority/relevance arbitration between several activities.
  - Stale-date handling.
  - A cap on update/animation cost (e.g. idle at low FPS, animate briefly on change).
  - The same three-tier layout and roughly the same point sizes, which give a proven visual grammar.

### Gaps
- Apple never published a numeric push budget or local-update rate. Figures like "~10 push-to-starts" and "5–15 s in iOS 18" are developer observations.
- I did not confirm iOS 26/27-specific ActivityKit API changes beyond what the 2026 docs show (Mac menu bar, CarPlay, 2-up on iPhone 18 Pro, limited width, WWDC26 session 223 listed in HIG resources but not read).

## 3. Notable creative/hacky uses (apps, brands, AI, Apple itself) and the macOS notch-app scene

### Takeaway
The best-loved Live Activities track a task with a clear end (flights, recipe timers, rain arrival, rideshare). Clever niche ones repurpose the island as a bookmark or quick-reference surface (Drafts, LookUp). Brand abuse (Duolingo ads) drew a backlash. On the Mac, a flourishing open-source/indie "notch island" scene (boring.notch, Atoll, NotchNook, MediaMate, Alcove, DynamicLake) is the closest prior art to an Android overlay island: it is *not* constrained by ActivityKit and shows what people build when there are no limits.

### Cited Findings
**iOS 16.1 launch-wave apps (MacStories roundup)**
- LookUp: copy a word while reading, tap the island to see its definition ("a brilliant implementation for a specific purpose").
- Soor: live-updating lyric line on the Lock Screen.
- Flighty: departure and progress on the left, gate or remaining time on the right; "eliminating that sort of constant checking."
- CARROT Weather: a Live Activity starts only when precipitation is forecast within the hour, with a storm intensity graph.
- Crouton and Pestle (cooking): step timers, stacked timers, and next/previous recipe step buttons.
- Drafts: a pinned document as a Live Activity "bookmark."
- Slopes: ski stats.
- TV Remote: remote controls in the island.
- Source for all of the above: [MacStories](https://www.macstories.net/reviews/ios-16-1-and-apps-with-live-activities-the-macstories-roundup-part-1/)

**Mascots and brand misuse**
- Duolingo (around Jan 2026) reportedly used a Live Activity on the Lock Screen and Dynamic Island to show a "Super offer" subscription ad, breaking the HIG rule "Don't use a Live Activity to display ads or promotions." Users were angry (comments called Duolingo "literally the worst"; some uninstalled). MacRumors could not reproduce it. No Apple or Duolingo response was reported. — [MacRumors 2026-01-02](https://www.macrumors.com/2026/01/02/duolingo-dynamic-island-ad/); also [heise](https://heise.de/-11128917), [Michael Tsai](https://mjtsai.com/blog/?p=50656)

**AI assistants**
- ChatGPT voice mode supports Live Activities on iOS ("keep talking with ChatGPT while using other apps") once "Background conversations" is turned on. The article doesn't describe the island UI; publication date not captured. — [Thurrott](https://www.thurrott.com/a-i/338971/chatgpts-voice-mode-now-supports-live-activities-on-ios)
- Perplexity launched an iOS voice assistant in April 2025 (headline only; island use unverified). — [MacRumors 2025-04-24](https://www.macrumors.com/2025/04/24/perplexity-voice-assistant-ios-app/)

**Apple's own transient uses**
- The Music app shows an extended island presentation when audio starts, to offer AirPlay handoff, and ends it when you leave the app. This is now available to developers as `ActivityStyle.transient`. — [Apple](https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities.md)

**macOS notch apps (prior art for an always-on overlay island)**
- **boring.notch** (TheBoredTeam), GPL-3.0, about 11.1k stars and 1.1k forks, about 1,327 commits, 258 open issues:
  - Features: hover-to-expand notch with music controls and visualizer, calendar, file shelf with AirDrop, and a macOS HUD replacement (volume/brightness).
  - Planned: reminders, mirror, charging indicator, weather, lock screen widgets, an extension system.
  - Built in SwiftUI. Uses the open-source MediaRemoteAdapter to read Now Playing on macOS 15.4+ (Apple locked down the private MediaRemote framework). Has an XPC helper.
  - Unsigned, so users must bypass Gatekeeper (Homebrew install avoids the warning). Requires macOS 14+.
  - Source: [GitHub](https://github.com/TheBoredTeam/boring.notch)
- **Atoll** (Ebullioscopic/Atoll, formerly "DynamicIsland"), GPL v3, credits boring.notch as its foundation:
  - Its own "Live Activities" for media, Focus, screen recording, mic/camera privacy indicators, Bluetooth devices, battery/charging, and download progress (beta).
  - Lock screen widgets for media, timer, battery, and weather.
  - Source: [GitHub](https://github.com/FI-153/Atoll)
- **NotchNook** (lo.cafe): media controls with album art and waveform beside the notch, Calendar, Shortcuts, Mirror (webcam preview), and a drag-a-file-to-the-notch Tray or AirDrop. $3/mo or $25 one-time; also on Setapp. Critiques: notch shape looks "visually jarring" on external displays; Now Playing preview covers fullscreen apps; calendar bugs. **MediaMate**: iOS-style volume/brightness HUDs with a "Notch" style; $9.20; "stable and well-designed with smooth animations." — [MacStories](https://www.macstories.net/reviews/notchnook-and-mediamate-two-apps-to-add-a-dynamic-island-to-the-mac/)
- Other Mac island apps seen only in search results: Alcove, DynamicLake ("DynamicLake 2"), NotchIsland, Pulse Island, DynamicNotch, NotchDash. — [Product Hunt DynamicLake](https://www.producthunt.com/posts/dynamiclake), [AlternativeTo Alcove](https://alternativeto.net/software/alcove/about), [AlternativeTo NotchNook](https://alternativeto.net/software/notchnook/)

### Inferences
- The Mac scene shows which features people want first when nothing restricts them:
  - Now Playing with a visualizer (number one everywhere).
  - Replacements for system HUDs (volume/brightness).
  - A file drop shelf.
  - Calendar "next event."
  - Battery/charging and Bluetooth device states.
  - Privacy indicators.
  - Timers and download progress.
- These map directly onto Android notification and MediaSession data.
- The Mac apps' recurring pain points are also warnings for an Android overlay app: covering fullscreen content, odd behavior on external screens or other cutout shapes, reliance on private APIs (MediaRemote lockdown, which on Android corresponds to notification-listener and accessibility permission risk), and signing/distribution friction.

### Gaps
- I did not find primary sources on Uber, food delivery, sports-score, Spotify, or step-counter Live Activities beyond a passing mention (Inverse notes that Uber was late to adopt).
- I did not research Apple's "easter eggs" in the island (e.g. Face ID/AirDrop animations).
- Alcove and DynamicLake features and pricing were not verified (search titles only).
- Pricing and status of NotchNook in 2026 were not checked.

## 4. Community ideas, criticisms, and Apple's best practices

### Takeaway
Critics early on said the island was an underused gimmick that depended on slow developer adoption and had awkward gestures. Developers hit a wall when Apple ruled that Live Activities are "never intended" for real-time use. Apple's HIG pushes a strict ethos: tasks with a defined start and end, glanceable, no ads, alerts only when essential, and don't draw attention to the island. These are useful defaults for an Android island app that wants to avoid the "distraction" criticism.

### Cited Findings
**Criticism**
- Inverse argued the feature underdelivered:
  - Developers couldn't fully use Live Activities and the island at the iOS 16 launch.
  - Uber only adopted it months later.
  - "One of its most popular use cases is a pet app inside a Reddit client."
  - Long-press-to-expand and tap-to-return are counterintuitive.
  - It compared the island to the Touch Bar and 3D Touch as features Apple might abandon.
  - Source: [Inverse](https://www.inverse.com/tech/iphone-14-pro-dynamic-island-failure)
- Other critiques seen as titles only: "The Dynamic Island was the biggest iPhone mistake in years" (Digital Trends); "biggest new feature or latest gimmick" (PhoneArena); "still underutilized" (iMore); MacRumors forum threads "I'm using the Dynamic Island less than I expected" and "So the Dynamic Island is basically pointless." — [Digital Trends](https://digitaltrends.com/mobile/the-dynamic-island-was-biggest-iphone-mistake-in-years), [PhoneArena](https://www.phonearena.com/news/The-Dynamic-Island-the-iPhone-14-Pros-biggest-new-feature-or-Apples-latest-gimmick_id143134), [iMore](https://imore.com/iphone/iphone-14-pro/the-iphone-14-pros-dynamic-island-is-still-underutilized-and-this-wwdc-video-proves-it), [MacRumors forums](https://forums.macrumors.com/threads/im-using-the-dynamic-island-less-than-i-expected.2362814/page-3)
- Developer frustration: the bike-speed developer called his metric "worthless" after iOS 18's throttling. — [iDownloadBlog](https://www.idownloadblog.com/2024/09/03/ios-18-live-activities-no-real-time-updates/)
- User backlash at ads in the island (Duolingo case above). — [MacRumors](https://www.macrumors.com/2026/01/02/duolingo-dynamic-island-ad/)

**Apple HIG best practices** (all from [HIG: Live Activities](https://developer.apple.com/design/human-interface-guidelines/live-activities.md))
- "Offer Live Activities for tasks and events that have a defined beginning and end… don't exceed eight hours."
- "Don't use a Live Activity to display ads or promotions."
- "Avoid displaying sensitive information"; show a harmless summary or redact.
- "Don't add elements to your app that draw attention to the Dynamic Island." This explicitly discourages the "around the cutout" in-app gimmick.
- Medium or heavier text weights.
- Concentric margins: use `ContainerRelativeShape` to match the island's corner radius; never draw to the edge.
- Compact content snug against the camera, with balanced leading and trailing views that read as one unit.
- Minimal presentation should show live data (e.g. Timer shows remaining time), not just a logo.
- The island background is always black and opaque (it can't be customized); use bold brand colors and a tinted key line.
- Animations ≤ 2 s, used to reinforce updates; animate layout changes by moving existing elements.
- Interactivity: prefer a single, simple, direct control.
- "Update a Live Activity only when new content is available"; "Alert people only for essential updates."
- Prefer one rotating Live Activity over many.
- End immediately when done; a 15–30 min dismissal window is usually enough.
- Offer an App Shortcut / Action-button start, and make it easy to turn off. Otherwise "people may choose to turn off Live Activities in Settings altogether."

### Inferences
- Patterns that keep users happy and that an Android island app could adopt as product rules:
  - Opt-in per source.
  - No ads, ever.
  - Defined-lifetime "sessions."
  - Alert-expansion only for important events.
  - A privacy redaction mode.
  - One rotating slot per category.
- Playful features (pets, mini-games) earned goodwill when **user-chosen**, as Pixel Pals is. Commercially pushed content (Duolingo) did the opposite.
- The "gimmick" critique was mostly about *lack of content*. An Android app that pulls from existing notification and media-session data avoids the iOS adoption problem from day one, because it doesn't need each developer to adopt an API.

### Gaps
- I did not reach Hacker News or Reddit (r/iOSProgramming, r/apple) threads directly. Search surfaced press and MacRumors forums instead, so community wishlists (e.g. "let me pin any app," "real-time widgets," "games in island") are not sourced here.
- No Dribbble or Twitter concept work was collected.
