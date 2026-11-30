# OEM "island" systems on Android (focus: OPPO/OnePlus ColorOS 17 Fluid Cloud / Live Alerts) and what third-party apps can use — as of Nov 2026

Version legend used throughout: **[CO15]** = ColorOS 15-era info, **[CO16]** = ColorOS 16 / OxygenOS 16 (Android 16, 2025), **[CO17]** = ColorOS 17 (Android 17, 2026). "Confirmed" = primary docs or reproducible developer logs; "Reported" = press/community.

## 1. Does ColorOS 16/17 map standard Android Live Updates (promoted ongoing notifications / ProgressStyle) into Fluid Cloud for any app, or only whitelisted apps?

### Takeaway
Yes, for any app, including sideloaded, non-partner, debug-signed APKs. On ColorOS 16+ (and OxygenOS 16 before it), an app that posts a standard Android 16+ Live Update (`requestPromotedOngoing`, `shortCriticalText`, optional `ProgressStyle`, `POST_PROMOTED_NOTIFICATIONS` declared) gets a Fluid Cloud / Live Alerts capsule. No OPPO approval is needed. The catch is that the user has to flip a per-app switch, which is off by default for third-party apps. There's no hidden whitelist for this path. The "partner" path (OPPO's proprietary push-based IntelligentIntent templates, section 2) is a separate, richer channel that needs OPPO's sign-off.

### Cited Findings
- **[CO16, OxygenOS]** Android Authority on OxygenOS 16: Live Alerts are OnePlus's version of Live Activities and show "important information in a pill around the hole-punch cutout." In OxygenOS 16, Live Alerts "now work with any third-party app that uses Android's new Live Updates API." Third-party notifications aren't shown as Live Alerts by default. The user must enable "Show Live Updates on Live Alerts" for each app. Media player notifications become Live Alerts automatically. — [Android Authority](https://www.androidauthority.com/oxygenos-16-features-3607625/)
- **[CO16, confirmed via dumpsys, China ROM]** A developer tested on an OPPO PLG110 running ColorOS 16.0.7.204 (CN01, Android 16) with a sideloaded, debug-keystore-signed APK. The app set `android.requestPromotedOngoing=true` and `android.shortCriticalText`, held `POST_PROMOTED_NOTIFICATIONS` (granted), used `setOngoing(true)` with no custom RemoteViews, and posted on a DEFAULT-importance channel. With the per-app switch off, `dumpsys notification` flags showed `ONGOING_EVENT|ONLY_ALERT_ONCE|NO_CLEAR|FOREGROUND_SERVICE` and no `PROMOTED_ONGOING`. With the switch on, the record gained `PROMOTED_ONGOING`, a status-bar capsule appeared (app icon plus "运行中"), and tapping it opened the app. Turning the switch off removed the capsule. The switch is independent of notification permission and works for sideloaded APKs. — [GitHub liguobao/ds-harness-remote #597](https://github.com/liguobao/ds-harness-remote/issues/597)
- **[CO16]** The same issue proposes README text saying ColorOS 16+ (OPPO, OnePlus, realme) uses Android 16 Live Updates "with no scene ID, env var, or build flag." It also says ColorOS 15 and earlier have no public Live Updates path, so tasks stay ordinary ongoing notifications. — [GitHub #597](https://github.com/liguobao/ds-harness-remote/issues/597)
- **[CO16+/Android 17, OnePlus device, confirmed via logs]** Trackr PR #4 (merged 30 Oct 2026) was tested on a OnePlus PLZ110 running Android 17 / ColorOS 16+. The root cause of "no Fluid Cloud" was a missing `POST_PROMOTED_NOTIFICATIONS` declaration in the manifest. `cmd appops get … POST_PROMOTED_NOTIFICATIONS` returned `ignore`, so the system rejected promotion even though the extras were set. After the fix: `granted=true`, the notification carried `PROMOTED_ONGOING`, the log showed `canPost=true promotable=true requested=true`, and the Fluid Cloud capsule appeared. The PR also:
  - checks `canPostPromotedNotifications()`;
  - deep-links to `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` with `EXTRA_APP_PACKAGE`, falling back to app notification settings and then app details;
  - can open the ColorOS-specific Fluid Cloud settings action `oplus.fluid.seeding.settings.main`;
  - keeps `shortCriticalText` to 7 characters or fewer;
  - uses a monochrome vector `smallIcon`, because the app icon rendered as a white block in the capsule;
  - uses `ProgressStyle.setProgressTrackerIcon` and `styledByProgress`;
  - respects the system's `MAX_PROGRESS_POINT_LIMIT = 4` for progress points.

  The PR doesn't use the word "whitelist"; the only gate is this permission plus the user switch. — [GitHub 5151561/Trackr PR #4](https://github.com/5151561/Trackr/pull/4)
- **[CO16+]** The indie app "岛不废" (daobufei), a Fluid Cloud toolbox for VPN latency, medication reminders and custom reminders, works without root or Shizuku. It needs notification, Fluid Cloud (enabled in system settings), and foreground-service permissions. It states: "走的是谷歌原生 Live Updates 路线，所以只支持 Android 16+；ColorOS 15 及以下装不了" ("it uses Google's native Live Updates route, so Android 16+ only; ColorOS 15 and below can't install it"). — [GitHub wangliaoqiongchen/daobufei](https://github.com/wangliaoqiongchen/daobufei)
- **[CO17, global, India review]** Fluid Cloud shows "live activities such as alarms, calls and file-sharing notifications." "Live Alerts support a wider range of applications, including Google Maps, Zomato, Swiggy, Rapido, Netflix, Chrome, ChatGPT, BookMyShow and Blinkit." — [Business Standard ColorOS 17 review](https://www.business-standard.com/amp/technology/tech-reviews/coloros-17-review-fresh-design-smarter-ai-tools-and-swift-animations-126111600937_1.html)
- **Context:** OnePlus is dropping OxygenOS and moving all devices to ColorOS with Android 17. — [9to5Google, Jul 2026](https://9to5google.com/2026/07/16/oneplus-software-updates-android-17-coloros/); [Android Central](https://www.androidcentral.com/phones/oneplus/oneplus-sets-android-17-rollout-dates-but-theres-a-bigger-change-coming); [9to5Google, Nov 2026 rollout list](https://9to5google.com/2026/11/05/the-android-17-coloros-17-update-november-2026-device-list/)

### Inferences
- **What a non-partner indie app gets on a OnePlus with global ColorOS 17:** a system-rendered Fluid Cloud / Live Alerts capsule built from a standard Live Update. That means a small icon, short critical text (about 7 characters or fewer), and, in the expanded/notification view, standard `ProgressStyle` or BigText-style content. The user must enable the per-app switch once. No OPPO account, approval or push channel is needed, and local, on-device posting works.
- **What partner apps get on top of that:**
  - they may be pre-enabled by default (Google Maps, Zomato, etc. appear to "just work" in reviews);
  - OPPO's richer proprietary templates (match scores, emphasized info, large graphic, symmetrical) via IntelligentIntent;
  - server-push creation/update through OPPO Push while the app is killed;
  - suggestion/"intent sharing" entry points.
- Whether third-party apps are on by default in ColorOS 17 isn't documented. Both ColorOS 16 developer logs and OxygenOS 16 press say they're off by default, so assume off for sideloaded/indie apps.
- An indie app should declare `POST_PROMOTED_NOTIFICATIONS`, check `NotificationManager.canPostPromotedNotifications()`, and deep-link the user to the promotion settings (`Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS` or `ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS`). Custom RemoteViews should be avoided, because Android's Live Update promotability rules disallow custom views.

### Gaps
- No primary OPPO/OnePlus documentation in English confirms the ColorOS 17 global menu wording. The OxygenOS 16 wording was "Show Live Updates on Live Alerts", and on China ColorOS 16 it was "流体云显示实时活动". The global ColorOS 17 label wasn't verified; the Business Standard review uses both "Fluid Cloud" and "Live Alerts".
- I found no report on whether ColorOS 17 renders `ProgressStyle` segments/points inside the expanded Fluid Cloud card or only in the shade. Trackr's PR implies progress points are rendered (it respects the 4-point limit), but visual acceptance was still pending.
- Couldn't fetch the KettuAI/Kettu #3181 issue (rate limited).

## 2. OPPO's proprietary Fluid Cloud developer access (OPPO Open Platform / OPPO Push / IntelligentIntent)

### Takeaway
OPPO runs a separate, partner-gated Fluid Cloud channel ("流体云" via OPPO Push "IntelligentIntent"). It has six scenario types and five style templates, and OPPO must confirm the use case and issue Fluid Cloud `client_id`/`client_secret`. Aliyun EMAS documents it for ColorOS 15+. This is the "partner" path and isn't realistic for a non-partner indie, especially outside China.

### Cited Findings
- **[CO15+] Scenario types (`entityName`):** TAXI (ride-hailing), DELIVERY (food delivery), PICKUP, MATCH (sports scores), NAVIGATION (driving navigation), TASK. — [Aliyun EMAS OPPO Fluid Cloud Push Guide](https://help.aliyun.com/document_detail/2997310.html)
- **Style templates:** "流体云目前共有5种样式模板" (Fluid Cloud currently has 5 style templates): progress visualization, match, emphasized information, large graphic, and symmetrical. Each has a detailed spec on OPPO's site. — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)
- **Prerequisites:**
  1. Integrate the SDK and the OPPO vendor channel.
  2. "Define your requirements per OPPO's access guide and get OPPO's confirmation."
  3. Obtain the Fluid Cloud `client_id` and `client_secret` from OPPO.
  4. Set up a test environment per OPPO's guide.

  No formal public self-serve approval workflow is described; the guide just says to contact OPPO. — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)
- **Payload:** `AndroidOppoIntelligentIntent` JSON. Required fields are `intentName`, `identifier`, `timestamp`, `serviceId`, `intentAction`, `actionStatus` (0 create, 1 update, 2 end) and `intentEntity` (`entityName`, `entityId`, `milestone`, `capsule`, `primary`). Optional fields are `secondaryData`, `extra` and `isSensitive`. "Other business fields must be synced with OPPO." `AndroidOppoDeleteIntentData` force-ends a card. Test vs production is set with `AndroidOppoIntentEnv` (1 test, 0 prod). — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)
- **Local path:** while the app process is alive, the same create/update/end actions can be sent through a ContentProviderClient. This still needs OPPO-issued credentials and serviceId. — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)
- **Support/limits:**
  - "流体云支持ColorOS15及以上的OPPO手机" (Fluid Cloud supports OPPO phones on ColorOS 15 and above).
  - On OS 15 the capsule shows for at most 5 minutes (varies by OS version).
  - The card is dismissed after a per-`entityName` timeout with no updates.
  - Troubleshooting asks you to check that the "intent sharing" (意图共享) switch is on.

  — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)
- **Region:** the Aliyun guide doesn't mention regions. — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)

### Inferences
- The "intent"/"serviceId" structure ties this to OPPO's Breeno / intelligent-services platform. It's a China-centric B2B integration (ride-hailing, food delivery) rather than an open SDK. On a global OnePlus, an indie developer should treat it as unavailable and use the standard Live Updates path from section 1.
- The six scenario names closely mirror Huawei's Live View scenarios (TAXI, DELIVERY, PICK_UP, SCORE, NAVIGATION), which suggests the Chinese OEMs converged on a common industry template set.

### Gaps
- I didn't fetch open.oppomobile.com directly. The exact approval criteria, SLA, and whether non-Chinese entities can apply are unverified.
- Whether IntelligentIntent Fluid Cloud works on global ColorOS 17 builds (which may lack HeyTap/Breeno services) is unknown.

## 3. What Fluid Cloud looks like and does (capsule, expanded card, interaction, system uses)

### Takeaway
Fluid Cloud is a system-rendered pill around the punch-hole camera that can expand into a card. Apps supply data, not UI: an icon, short text, progress, and template fields. ColorOS 17 restyled the cards with translucent, glowing material and a lit-up media progress bar.

### Cited Findings
- **[CO16, OxygenOS]** Live Alerts show info "in a pill around the hole-punch cutout"; media notifications automatically become Live Alerts. — [Android Authority](https://www.androidauthority.com/oxygenos-16-features-3607625/)
- **[CO17]** The review says:
  - "The cards now use translucent backgrounds and subtle highlights, with a glow appearing when users interact with them."
  - The media progress bar has "a moving light effect that follows the track as it plays" and "responds when users drag the playback control."
  - "Pausing or changing tracks triggers a ripple animation."
  - Fluid Cloud shows alarms, calls and file-sharing notifications.

  — [Business Standard](https://www.business-standard.com/amp/technology/tech-reviews/coloros-17-review-fresh-design-smarter-ai-tools-and-swift-animations-126111600937_1.html)
- **[CO16]** For a third-party Live Update, the capsule showed the app's small icon plus the `shortCriticalText`, and tapping it opened the app (content intent). — [GitHub #597](https://github.com/liguobao/ds-harness-remote/issues/597). A full-colour app icon renders as a white block, so use a monochrome small icon. — [Trackr PR #4](https://github.com/5151561/Trackr/pull/4)
- **[CO16/17, root module, community]** ColorOS-Enhance exposes capsule/card knobs, which hints at the system's internal model: size, scrolling text, position, border, corner radius, camera-area expansion, a lock-screen collapsed capsule, per-scene (fullscreen / recents / pull-down) behaviour, and a "media cloud" with a 6-band visualizer. — [GitHub Howard-Tse/ColorOS-Enhance](https://github.com/Howard-Tse/ColorOS-Enhance)
- **[CO15 proprietary]** The capsule lasts at most about 5 minutes on OS 15; the card follows scenario timeouts. — [Aliyun](https://help.aliyun.com/document_detail/2997310.html)

### Inferences
- The expanded card is system-rendered from either Live Update fields or IntelligentIntent template fields. Third parties can't inject custom layouts or animations; custom RemoteViews block promotion.
- Long-press usually opens app or notification settings and tap opens the app. Neither behaviour was confirmed in a primary source for ColorOS 17.

### Gaps
- No reliable source found on timers, screen recording, charging, or "navigation easter egg" behaviour specifically on ColorOS 17. Those are commonly claimed system uses but weren't verified here.

## 4. User setting: which apps can use Fluid Cloud / Live Alerts; can users enable arbitrary apps?

### Takeaway
Yes. The toggle is per app and applies to any app that posts promotable Live Updates. Apps that don't request promotion get nothing, and the user can't force them in without root or another workaround (see section 6).

### Cited Findings
- **[CO16 China]** Path: 设置 → 通知与状态栏 → [App] → 流体云显示实时活动 (Settings → Notifications & status bar → [App] → "Show live activities in Fluid Cloud"), with optional lock-screen and banner display positions. — [GitHub #597](https://github.com/liguobao/ds-harness-remote/issues/597)
- **[OxygenOS 16 global]** Per-app toggle "Show Live Updates on Live Alerts", off by default for third-party apps. — [Android Authority](https://www.androidauthority.com/oxygenos-16-features-3607625/)
- **[CO16+]** A Fluid Cloud settings hub is reachable through the intent action `oplus.fluid.seeding.settings.main`; per-app promotion goes through the AOSP `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`. — [Trackr PR #4](https://github.com/5151561/Trackr/pull/4)

### Inferences
- The toggle only makes a difference if the app asks for promotion (`requestPromotedOngoing`) and declares `POST_PROMOTED_NOTIFICATIONS`. For apps that don't, the user's only recourse is a notification-to-Live-Update bridge app or a root module.

### Gaps
- Exact global ColorOS 17 menu path/label not verified (see section 1).

## 5. Other OEMs: Xiaomi HyperIsland, Huawei Live View, Honor Magic Capsule, vivo Atomic Island, Samsung Now Bar

### Takeaway
- **Xiaomi** has a documented but permission-gated Focus Notification / Super Island API. Approval is by email, and it uses `miui.focus.param` JSON extras with rich templates.
- **Huawei HarmonyOS** (not Android) has a mature Live View Kit with per-scenario AppGallery Connect entitlements.
- **Samsung** maps standard Android 16 Live Updates into the Now Bar, though early One UI 8 builds hid this behind a developer option.
- **Honor and vivo** have little public documentation for a third-party island API.

ColorOS 16/17 is the most open of the Chinese OEMs, because any app's standard Live Updates work with a user toggle.

### Cited Findings — Xiaomi HyperOS (Focus Notifications / Super Island)
- Status is public beta. It's meant for ongoing services with a clear start and end (ride-hailing, delivery, package tracking, queuing, charging, navigation) and is "not suitable for marketing, advertising." — [Aliyun Xiaomi Super Island push](https://help.aliyun.com/en/document_detail/3037956.html)
- HyperOS 2 has Focus Notification (status bar, shade, lock screen, AOD, foldable outer screen). HyperOS 3 has Super Island with summary and expanded island states. — [Aliyun](https://help.aliyun.com/en/document_detail/3037956.html)
- **Gate:**
  1. Activate Super Island on the Mi Push portal.
  2. "Apply for Focus Notification permission by email."
  3. Apply for a `channel_id`.
  4. Design the template with the Template Library PDF.

  Check the permission with `hasFocusPermission`. — [Aliyun](https://help.aliyun.com/en/document_detail/3037956.html)
- **Local creation:** put the JSON in notification extras under `miui.focus.param` (`param_v2`, `param_island` with `islandProperty`, `bigIslandArea`, `smallIslandArea`, `shareData`, `baseInfo`, `hintInfo`, `extraInfo`). Images go in `miui.focus.pics`, actions in `miui.focus.actions`. Fields include `business`, `aodTitle`, `ticker`, `islandFirstFloat`, `enableFloat`, `timeout` (default 720 minutes), `updatable` and `sequence`. — [Aliyun](https://help.aliyun.com/en/document_detail/3037956.html)
- **Limits:**
  - images must be HTTPS, at most 100 KB each, aspect ratio between 16:9 and 1:1, at most 10 per notification;
  - FocusParam at most 3072 bytes;
  - the expanded state collapses after 5 seconds;
  - without dismissal logic the island disappears after 1 hour and the card after 12 hours;
  - drag-to-share supports "text + link."

  No animation constraints are documented (no custom animations). — [Aliyun](https://help.aliyun.com/en/document_detail/3037956.html)
- Trackr injects `miui.focus.param` only on Xiaomi devices, separate from its standard Live Update path, which suggests Xiaomi needs its proprietary extras. — [Trackr PR #4](https://github.com/5151561/Trackr/pull/4)
- **[Oct 2025, reported]** Hyper Island was blocked on cheaper Redmi phones. HyperOS 3.0.23 reportedly removes that block, but animations are disabled on low-RAM phones. — [Notebookcheck](https://www.notebookcheck.net/Hyper-Island-with-limitations-Xiaomi-lifts-HyperOS-3-restriction-for-Redmi-and-Redmi-Note-smartphones-but-with-major-caveat.1149107.0.html)
- **Libraries/tools:** HyperFocusApi (ghhccghk) and HyperNotification (gitee wzhhigh) exist as focus-notification helper libraries; I only saw them in search results and didn't verify their contents. — [HyperFocusApi mirror](https://2.ravana69.workers.dev/https/github.com/ghhccghk/HyperFocusApi), [gitee HyperNotification](https://gitee.com/wzhhigh/HyperNotification)

### Cited Findings — Huawei HarmonyOS Live View (实况窗)
- Applies to native HarmonyOS 5+ (not Android). You apply for Live Window entitlement per scenario in AppGallery Connect, and device whitelisting doesn't bypass entitlement checks. — [Aliyun HarmonyOS Live View push guide](https://help.aliyun.com/en/document_detail/2982112.html)
- **Scenarios:**
  - remote creation is limited to FLIGHT, TAXI, TRAIN, DELIVERY, QUEUE, RENT, EXPRESS, CHECK_IN, TRADE, SUBSCRIBE_TIMER and SCHEDULE;
  - PICK_UP, SCORE, TIMER, WORKOUT, NAVIGATION and PROGRESS are local-only.

  Templates are progress, emphasized text, side-by-side, match score, and navigation. — [Aliyun](https://help.aliyun.com/en/document_detail/2982112.html)
- **Limits:**
  - maximum lifetime 8 hours; the capsule hides after 2 hours without updates, and the Live View ends after 4 hours;
  - rate limits of 10 updates per 5 minutes for most scenarios (30 for taxi and sports);
  - tapping the capsule expands it into a floating card;
  - lock-screen immersive state.

  — [Aliyun](https://help.aliyun.com/en/document_detail/2982112.html)

### Cited Findings — Samsung Now Bar
- Originally only a handful of mostly Samsung apps could create live notifications. Google confirmed Samsung "will integrate Live Updates into its Now Bar". In One UI 8 Beta 3 this sat behind a developer option, "Live notifications for all apps." — [Android Authority](https://www.androidauthority.com/one-ui-8-live-updates-support-3573794)
- LiveBridge (a notification-to-Live-Update bridge app) ships a Samsung Now Bar build and Xiaomi Hyper Island compatibility. — [LiveBridge](https://appsfolder.github.io/livebridge)

### Cited Findings — Honor, vivo
- Honor: Aliyun has Huawei Live Window docs and HuaweiCentral reports train details coming to Honor's Magic Capsule, but I found no public Honor developer API spec. — [HuaweiCentral](https://www.huaweicentral.com/after-huawei-honor-phones-can-soon-get-train-details-on-magic-capsule/amp/)
- vivo: OriginOS 6 went global (2025) and OriginOS 7 is out. I found no public developer API for Atomic Island. — [GSMArena](https://m.gsmarena.com/vivo_announces_that_originos_6_is_going_global-news-69920.php)

### Inferences
- **Openness ranking for a non-partner indie app:**
  1. ColorOS 16/17 (and OxygenOS 16): any app, standard API, user toggle.
  2. Samsung Now Bar: standard API; the default state on stable builds isn't confirmed here.
  3. Xiaomi: proprietary extras plus email approval, so it's "open" on paper but gated.
  4. Huawei: entitlement per scenario, HarmonyOS-only.
  5. Honor and vivo: no public path found.
- A cross-OEM indie app should implement the standard Live Update first, then optionally add `miui.focus.param` for Xiaomi.

### Gaps
- Whether HyperOS 3 maps standard Android 16 Live Updates into Super Island without `miui.focus.param` wasn't verified.
- Whether One UI 8/8.5/9 stable allows all apps' Live Updates in the Now Bar by default wasn't confirmed (SamMobile's One UI 9 page failed to load).
- I didn't fetch the Honor or vivo developer docs (developer.honor.com, dev.vivo.com.cn).

## 6. Root/LSPosed modules or hacks that force arbitrary apps into Fluid Cloud / islands

### Takeaway
Several exist. On ColorOS 16/17, the LSPosed module ColorOS-Enhance converts any app's notifications into Fluid Cloud with per-app rules. On HyperOS 3, the LSPosed module HyperIsland does the same for Super Island. Non-root bridge apps (LiveBridge, HyperBridge) re-post other apps' notifications as Live Updates or focus notifications.

### Cited Findings
- **ColorOS-Enhance:**
  - needs root/LSPosed with libxposed API 102;
  - supports ColorOS 16/17 (API 36+);
  - "Notification conversion: converts notifications into Fluid Cloud" with per-app rules (including app clones), mainly tested on ColorOS 17;
  - hooks `com.android.systemui`, `com.android.settings`, `com.android.phone`, `system` and `com.heytap.colorfulengine`;
  - uses system-private interfaces, so behaviour varies with updates.

  — [GitHub Howard-Tse/ColorOS-Enhance](https://github.com/Howard-Tse/ColorOS-Enhance)
- **HyperIsland (1812z):** an LSPosed module for HyperOS 3 that "intercepts standard Android notifications from any app and shows them in Super Island and focus-notification styles," keeping the buttons. It adds a blacklist, Toast interception and optional AI summaries. — [awesome.ecosyste.ms entry](https://awesome.ecosyste.ms/projects/github.com%2F1812z%2Fhyperisland)
- **Hyper Bridge (`com.d4viddf.hyperbridge`, ItzDFPlayer):** described as "the missing bridge between Android notifications and the HyperOS HyperIsland." — [APKCombo](https://apkcombo.com/hyper-bridge/com.d4viddf.hyperbridge/)
- **LiveBridge:** "turns your regular notifications into glanceable Live Updates surfaces," on Android 16+. The page doesn't say whether root is needed. — [LiveBridge](https://appsfolder.github.io/livebridge)

### Inferences
- On ColorOS 17 a non-root bridge (NotificationListener plus re-posting as a promoted Live Update) should work, since ColorOS honours any app's Live Updates. That's the same model daobufei uses for its own content. This is an inference; it wasn't tested.

### Gaps
- No Coolapk, XDA or Weibo threads were reviewed directly. Community module coverage beyond GitHub is incomplete.
