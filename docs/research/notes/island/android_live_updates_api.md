# Android Live Updates (Promoted Ongoing Notifications): Capabilities and Limits for Third-Party Apps (as of Nov 2026)

Scope note: the target environment is a Java app using NotificationCompat (androidx.core 1.19.1), ProgressStyle, setRequestPromotedOngoing(true), setShortCriticalText, a chronometer countdown, and compileSdk/targetSdk 37. Labels used in this file: **[DOC]** = official Google documentation, **[AOSP]** = AOSP source or commit, **[PRESS]** = tech press or community reporting, **[INF]** = my inference, **[MEM]** = recalled from prior knowledge and not re-verified in this session (treat as unconfirmed).

Version timeline (important for "only true on older versions" flags):
- Android 16 (API 36, stable around June 2025): `Notification.ProgressStyle` shipped, but Live Updates promotion was disabled by default. Promoted-style notifications were treated as standard ones. — [Android Authority, QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- Android 16 QPR1 beta on Pixel: promotion became functional once the app declared `POST_PROMOTED_NOTIFICATIONS` and requested promotion. — [Android Authority, QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399). Android 16 QPR1 on Pixel added Live Updates on the AOD, lock screen, heads-up and status bar. — [Android Authority, Metric Style](https://androidauthority.com/android-17-live-updates-metric-style-template-3669117)
- OneSignal's docs say promotion "requires Android 16 QPR1 (API 36.1) or higher" and that `setRequestPromotedOngoing` / `EXTRA_REQUEST_PROMOTED_ONGOING` need API 36.1. — [OneSignal](https://documentation.onesignal.com/docs/android-live-notifications). [INF] API 36.1 is usually associated with Android 16 QPR2, not QPR1, so this mapping may be wrong. The API 36→37 diff lists `EXTRA_REQUEST_PROMOTED_ONGOING` and `isRequestPromotedOngoing()` as added between 36 and 37, which fits a 36.1 introduction. — [API diff 37](https://developer.android.com/sdk/api_diff/37/changes/android.app.Notification)
- Android 17 (API 37): adds `MetricStyle`, `Notification.Metric`, semantic style annotations, `EXTRA_PREFER_SMALL_ICON`, `ProgressStyle.Point.setSemanticStyle`, and bridged-notification metadata. — [API diff 37](https://developer.android.com/sdk/api_diff/37/changes/android.app.Notification)
- androidx.core: 1.17.0-alpha01 (June 18, 2025) added `NotificationCompat.ProgressStyle` and `NotificationCompat.Builder.setRequestPromotedOngoing()`. 1.18.0 (Mar 11, 2026) added `NotificationCompat.ProjectedExtender`. 1.19.0-alpha01 (Apr 8, 2026) added the `EXTRA_PREFER_SMALL_ICON` constant and "support for MetricStyle, semantic style, and related APIs in NotificationCompat". 1.19.0 went stable on June 3, 2026. 1.19.1 (Sept 23, 2026) only updated a lifecycle-runtime dependency. — [androidx.core releases](https://developer.android.com/jetpack/androidx/releases/core)

---

## 1. Allowed styles and what each can show (incl. MetricStyle)

### Takeaway
Promotion is limited to five templates: no style ("Standard"), BigTextStyle, CallStyle, ProgressStyle, and (Android 17+) MetricStyle. All rendering is system-template-driven. MetricStyle is new in API 37 and shows up to 3 label/value metrics, with typed values (int, float, text, date, time, timer/stopwatch/countdown) and a per-metric semantic color role. BigPictureStyle, MessagingStyle, InboxStyle, MediaStyle and DecoratedCustomView are not on the allowed list.

### Cited Findings
- [DOC] "Must be Standard Style, `BigTextStyle`, `CallStyle`, `ProgressStyle`, or `MetricStyle`." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [AOSP-derived, third-party book] `hasPromotableCharacteristics()` requires: promotion requested, ongoing, has a title, a promotable style (none/null, BigTextStyle, CallStyle, ProgressStyle, MetricStyle), not a group summary, no custom views, not colorized. — [AOSP Internals book, ch. 28](https://aospbooks.github.io/aosp-internal-book/28-notifications/)
- [DOC] The older codelab lists the valid styles as "`ProgressStyle`, `CallStyle`, `BigTextStyle`, or no style at all", which is the pre-Android 17 list without MetricStyle. — [Live Updates codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)
- [DOC] ProgressStyle is "a highly customizable progress bar with segments, points, a custom tracker icon, and custom icons at the start and end of the progress bar." Added in API 36. — [ProgressStyle reference](https://developer.android.com/reference/android/app/Notification.ProgressStyle)
- [DOC] ProgressStyle anatomy: Header subtext (`setSubText`), header time (`setWhen`), content title, content text, progress bar (`ProgressStyle`), action buttons (`addAction`). — [Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- [DOC] MetricStyle: "Android 17 introduces the `MetricStyle` notifications template to support health and fitness apps, timers, and travel app use cases." It "Supports using the `setContentTitle` method", "Doesn't show the context text", "Supports up to 3 action buttons", "Supports measurement of up to 3 metrics", and "Each `Notification.Metric` requires a label, value, and an optional unit." — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style)
- [DOC] MetricStyle rendering: "Metric units are appended to the label in the expanded state." In the collapsed state, "the second line shows the metrics contents concatenated into a single line. The second and third metric appear only if they fit completely when concatenated." "The unit is omitted in the collapsed state." "Each metric receives equal horizontal space, regardless of its content." — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style)
- [DOC] MetricStyle as a Live Update: "No need to provide `setContentTitle` because the metric value is used instead. If no title is provided, the app name is shown." "If `setSubtext` is provided, it is shown in the header line, rather than moved to a new line as for other promoted styles." "Action buttons have the same pill visual treatment." — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style)
- [DOC] MetricStyle class (API 37): "A notification style which shows up to 3 metrics when expanded. Metrics usually represent quantities that change over time, such as fitness information collected by a tracker, timers, weather information, etc." It must contain at least one Metric or `build()` rejects it. When promoted, one metric may appear in the status bar chip. It does **not** display the large icon set by `setLargeIcon`. Methods: `addMetric`, `setMetrics`, `getMetrics`, `setCriticalMetric(int index)` / `getCriticalMetric()`. The critical metric "may be used when the notification is displayed in other surfaces (such as a status bar chip)", and by default the first metric is critical. The constant `METRIC_INDEX_NONE = -1` means no metric is critical. — [MetricStyle reference](https://developer.android.com/reference/android/app/Notification.MetricStyle)
- [DOC] Reference sample: `new MetricStyle().addMetric(new Metric(new Metric.FixedInt(1979), "Steps")).addMetric(new Metric(Metric.TimeDifference.forStopwatch(startTime, FORMAT_CHRONOMETER_AUTOMATIC), "Time elapsed"))`. — [MetricStyle reference](https://developer.android.com/reference/android/app/Notification.MetricStyle)
- [DOC] `Notification.Metric` constructors: `Metric(MetricValue value, CharSequence label)` and `Metric(MetricValue value, CharSequence label, int semanticStyle)`. The label "should be 10 characters or fewer". The semantic style (UNSPECIFIED/INFO/SAFE/CAUTION/DANGER) colors the value "when the notification is promoted". Value subtypes: `FixedInt`, `FixedFloat`, `FixedText`, `FixedDate` ("a date"), `FixedTime` ("a clock time"), and `TimeDifference` ("a timer, a stopwatch, or a countdown to an event"). — [Metric reference](https://developer.android.com/reference/android/app/Notification.Metric)
- [PRESS] Metric Style shows "up to three distinct data points simultaneously" on the AOD, lock screen and status bar, including a dedicated status bar chip. The Clock app's Timer is the example. — [Android Authority](https://androidauthority.com/android-17-live-updates-metric-style-template-3669117)
- [DOC] NotificationCompat support for MetricStyle and semantic style arrived in androidx.core 1.19.0-alpha01. — [androidx.core releases](https://developer.android.com/jetpack/androidx/releases/core)

### Inferences
- [INF] The guide's "optional unit" and the reference constructors (no unit parameter) don't match. The unit probably lives on the value subtypes (for example a `FixedInt`/`FixedFloat` constructor overload with a unit string), but I could not confirm the subtype constructor signatures.
- [INF] `TimeDifference` (stopwatch/timer/countdown with a chronometer format) gives MetricStyle a system-ticking value, the same way `setUsesChronometer` does. That means a ticking timer in the chip and card without re-posting each second.
- [INF] For the developer's app, MetricStyle is the only template besides ProgressStyle that offers structured, glanceable data. A "dashboard" style island (three numbers plus a chip value) maps directly onto MetricStyle on API 37 devices.

### Gaps
- Exact constructor signatures and formatting options for `FixedInt`/`FixedFloat`/`FixedDate`/`FixedTime`/`TimeDifference` (unit, decimal places, `forTimer`/`forCountdown` factories) were not retrieved.
- Whether more than 3 metrics can be added (the reference says it "shows up to 3", so it reads as a display limit, not an enforced cap).
- Exactly how BigTextStyle and CallStyle render when promoted. No dedicated docs were found in this session.

---

## 2. Visual control: icons, colors, progress, semantic styles, actions; what is disallowed

### Takeaway
Apps control data, not layout. They can set the title, text, subtext, large icon (not shown by MetricStyle), small icon, tracker/start/end icons, segment and point colors (up to a limit), indeterminate state, actions, and (API 37) semantic color roles on text spans, metric values and progress points. Custom RemoteViews, `setColorized(true)` and group summaries disqualify promotion. The system owns the overall theme.

### Cited Findings
- [DOC] Disallowed: any `customContentView` (no RemoteViews), being a group summary (`setGroupSummary`), and `setColorized(TRUE)`. The channel must not be `IMPORTANCE_MIN`. A `contentTitle` is required, along with `FLAG_ONGOING_EVENT`. "OEMs can enforce additional criteria for Live update eligibility." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] Note that the ProgressStyle reference's own sample uses `.setColor(Color.GREEN).setColorized(true)`. That combination is *not* promotable. — [ProgressStyle reference](https://developer.android.com/reference/android/app/Notification.ProgressStyle)
- [DOC] Tracker icon: "An optional icon that can appear as an overlay on the bar at the point of current progress. Aspect ratio may be anywhere from 2:1 to 1:2; content outside that aspect ratio range will be cropped. This icon will be mirrored in RTL." Start/end icons: "An optional square icon... This icon will be cropped to its central square. This icon will NOT be mirrored in RTL layouts." — [ProgressStyle reference](https://developer.android.com/reference/android/app/Notification.ProgressStyle)
- [DOC] Progress math: progress is "in the same units as Segment.getLength()". "The max progress value is the sum of all Segment lengths." With no segments, the bar is "a single segment with length 100 and default color". `setProgress` on the Builder is overridden by the style. — [ProgressStyle reference](https://developer.android.com/reference/android/app/Notification.ProgressStyle)
- [DOC] `setStyledByProgress(true)` (the default) gives segments ahead of progress a not-filled look. With `false`, all segments look filled, "and it will be the app's responsibility to use #setProgressTrackerIcon or segment colors to make the current progress clear." `setProgressIndeterminate(true)` means "an initialization state without a known progress amount". If exactly one Segment is provided, "that segment's color will be used to style the indeterminate bar." — [ProgressStyle reference](https://developer.android.com/reference/android/app/Notification.ProgressStyle)
- [AOSP-derived, third-party book] Internal limits: `MAX_PROGRESS_SEGMENT_LIMIT = 10` and `MAX_PROGRESS_POINT_LIMIT = 4`. — [AOSP Internals book](https://aospbooks.github.io/aosp-internal-book/28-notifications/). [MEM] I recall the AOSP segment limit as 15, not 10. Treat the segment cap as unverified. The 4-point cap matches my recollection.
- [DOC] Codelab pattern: the tracker icon changes per state (none → shopping_bag → delivery_truck → check_circle), and the point list is trimmed per state. Custom segment/point colors are optional: "We only do this to apply custom colorization vs using the default colorization." — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)
- [DOC] Large icon guidance: rideshare apps "should set a vehicle image and the most accurate color of the vehicle... using `Notification.setLargeIcon()`." — [Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- [DOC] UX guidance: "Use a custom tracker icon to visualize state, which can be updated dynamically." Don't show empty states ("Thinking...", "Rerouting..."). The white dot at the end of the bar marks the journey's end for accessibility. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] Semantic styles (API 37): `Notification.createSemanticStyleAnnotation(int)` "Constructs an Annotation that can be used to span text in a Spanned CharSequence in some Notification text fields, and which may then be converted into styling of that section of text in order to indicate the semantic style." Roles: `SEMANTIC_STYLE_UNSPECIFIED` (default), `_INFO` ("should stand out... but doesn't fall on a scale"), `_SAFE` ("safety, non-urgency, timeliness... 'mild'"), `_CAUTION` ("caution, moderate urgency, tardiness... 'intermediate'"), `_DANGER` ("danger, extreme urgency or lateness... 'extreme'"). — [Notification reference](https://developer.android.com/reference/android/app/Notification)
- [AOSP-derived] Semantic roles have values UNSPECIFIED=0, INFO=1, SAFE=2, CAUTION=3, DANGER=4. They are gated by the flag `api_notification_semantic_style`, and "the platform maps each role to a palette that holds up under theming and accessibility settings." — [AOSP Internals book](https://aospbooks.github.io/aosp-internal-book/28-notifications/)
- [DOC] `ProgressStyle.Point` gained `setSemanticStyle(int)` / `getSemanticStyle()` in API 37. — [API diff Point](https://developer.android.com/sdk/api_diff/37/changes/android.app.Notification.ProgressStyle.Point)
- [DOC] `EXTRA_PREFER_SMALL_ICON` (API 37): "A boolean for extras requesting that the notification card show the small icon instead of the launcher app icon." — [Notification reference](https://developer.android.com/reference/android/app/Notification). It is also exposed in NotificationCompat 1.19. — [androidx.core releases](https://developer.android.com/jetpack/androidx/releases/core)
- [DOC] Actions: MetricStyle supports up to 3 action buttons in a pill treatment. — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style). [PRESS] In Feb 2026 Canary, actions became text inside a pill outline, the progress bar went full-width, and the app icon moved to the top. — [Android Authority Canary](https://www.androidauthority.com/android-canary-live-updates-new-look-3640753/)
- [DOC] Guidance on actions: provide useful actions like adding a tip or a dish. — [Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications). For background-monitored activities, include an **Unpin** action. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)

### Inferences
- [INF] Semantic styles are the **only** sanctioned way to color text in a promoted notification, since `setColorized` is banned and there are no RemoteViews. The system picks the actual colors, so an app can't get "brand red". It can only say "DANGER".
- [INF] BigPictureStyle is not promotable because it isn't in the allowlist. The image surfaces are the large icon (not in MetricStyle), the tracker icon (2:1 to 1:2 aspect), and the start/end icons (square-cropped). The tracker icon is the only "moving" image surface.
- [INF] `setColor()` (accent color, non-colorized) is not listed as disallowed. It likely tints the small icon and accents the same way it does in standard notifications, but no doc confirms how it affects the chip.
- [INF] Emoji in text fields: nothing found prohibits them. Text fields are CharSequence, so emoji should render via system fonts. Unverified for the chip specifically.

### Gaps
- Exact segment/point caps in the current AOSP (10 vs 15 segments) were not verified against source.
- No documentation was found on chip background color (whether it uses the app's `setColor`) or on Pixel versus OEM chip color logic.
- No official statement on emoji in `setShortCriticalText`.

---

## 3. The status bar chip

### Takeaway
The chip is system-rendered and holds at most 96dp: always an icon (the small icon) plus optional text. The text comes from `setShortCriticalText`, a `setWhen` countdown (2+ minutes in the future), a positive chronometer, or (MetricStyle) the critical metric. Text shows only under fit rules, and the app can't style it.

### Cited Findings
- [DOC] "The status chip always includes an icon, and optionally includes text." An indeterminate state shows the small icon (`setSmallIcon`). Max width is 96dp. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] Text rules: "The text will show only if the entire text can fit in the chip." "If less than 7 characters, show the whole text." "If less than half of the text will display, show the icon only." "If more than half of the text will display, show as much text as possible." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update). [INF] The first rule and the fourth rule contradict each other as written ("only if entire text fits" vs "show as much text as possible"). Test it empirically.
- [DOC] Use `setShortCriticalText` for critical info or absolute time. Use `setWhen`: "The when time triggers a countdown for the longevity of the notification, unless the notification is dismissed or updated." For a future time at least 2 minutes out, at 10:05 with when=10:10 the chip shows "5min". When `when` is in the past, "The text isn't shown." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] "`setUsesChronometer` and `setChronometerCountdown` can show a timer. The Chronometer timer is shown in the chip as long as it is positive." Use `setShowWhen(FALSE)` to hide the time on the notification. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] The codelab says the chip "by default just shows just the small icon". It uses `setShortCriticalText("Placing")`, `("Prepping")`, `("Arrived")` and `setWhen(now + 11min)` per state. "The `setWhen` method triggers a countdown that doesn't require the developer to continuously update, however, when updating a notification, it must be set and updated to reflect the current progression of things." — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)
- [DOC] MetricStyle: the critical metric (`setCriticalMetric`, default index 0) "may be used when the notification is displayed in other surfaces (such as a status bar chip)". — [MetricStyle reference](https://developer.android.com/reference/android/app/Notification.MetricStyle)
- [PRESS] Tapping the chip "will reveal the full progress notification." — [Android Authority QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- [MEM] The `Notification.Builder.setShortCriticalText` Javadoc suggests about 7 characters max with no guarantee of how much is shown. Not re-verified.

### Inferences
- [INF] Chip-content priority is not documented. A reasonable reading: an explicit `setShortCriticalText` or a positive chronometer/`when` countdown wins, otherwise the icon alone shows. When both `setShortCriticalText` and a chronometer are set, test which wins on Pixel. The developer's test app is the right place for that.
- [INF] Since the indeterminate/icon-only chip shows `setSmallIcon`, swapping the small icon on each update is the only way to change chip imagery. Small icons are rendered as monochrome alpha masks (standard Android status-bar rule), so color is not controllable.

### Gaps
- Documented precedence between shortCriticalText, chronometer, `when` countdown and the MetricStyle critical metric.
- Whether semantic-style spans inside `setShortCriticalText` color the chip text (unknown).
- OEM chip width and behavior (Samsung) versus Pixel.

---

## 4. Expanded view and tap behavior

### Takeaway
The expanded or promoted card is entirely system-rendered from the notification template. Apps can't supply their own layout, since custom RemoteViews disqualify promotion. Promoted cards are expanded by default and can't be collapsed. A tap fires the normal `contentIntent`. No doc describes a bubble or floating UI launched from a Live Update.

### Cited Findings
- [DOC] Promoted cards are "Expanded by default" and "Uncollapsible". Any `customContentView` (RemoteViews) is not allowed. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [PRESS] On Pixel lock screen and AOD the card is "fully expanded", and on AOD it's shown as "a clean outline". — [Android Authority QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- [PRESS] Tapping the chip reveals the full notification. — [Android Authority QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- [DOC] The codelab doesn't cover `contentIntent` or tap handling. — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)

### Inferences
- [INF] Tap flow: chip tap → system expands the card (system UI). Card body tap → `contentIntent` PendingIntent, as in any notification. Since `contentIntent` is a normal PendingIntent, it could launch an Activity that enters PiP or that uses a translucent or floating theme. That's standard Activity behavior, not a Live Update feature.
- [INF] Bubbles need `BubbleMetadata` plus a conversation (MessagingStyle and a shortcut). MessagingStyle isn't a promotable style, so a notification can't be both a Live Update and a bubble-capable conversation. A separate conversation notification could carry the bubble.
- [INF] An action button's PendingIntent could also launch an activity or broadcast. Actions are the only interactive controls in the card.

### Gaps
- No official statement on whether `BubbleMetadata` is ignored or disqualifying on a promoted notification.
- No doc on whether `fullScreenIntent` interacts with promotion.

---

## 5. Animation possibilities: update rate limits, animated drawables, frame-swapping

### Takeaway
Live Updates have no animation API. Motion comes from system-driven chronometers and `setWhen` countdowns (and the MetricStyle `TimeDifference`), and from re-posting the notification with new progress, icons or text. NotificationManagerService rate-limits **updates** per package: about 5/s by default in current AOSP (10/s in the original 2016 change, 50/s before that). Excess updates are silently dropped ("Shedding events"). Frame-by-frame icon animation through re-posting is therefore capped at a few fps at best, and it's against the spirit of the guidelines.

### Cited Findings
- [AOSP] Original commit (Android N era): a per-package enqueue-rate limit with `MAX_PACKAGE_ENQUEUE_RATE = 50f`. Over-rate notifications are dropped, logged at most every 5s: `"Package enqueue rate is " + appEnqueueRate + ". Shedding events. package=" + pkg`. The rate is an EWMA via `RateEstimator` in `NotificationUsageStats`. — [e/OS mirror commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/2a00df945d8044858380292f76cc21af438343cb)
- [AOSP] Follow-up commit "only rate limit notification updates": "Updates to progress bars are the main culprit in system". It lowered the default to `DEFAULT_MAX_NOTIFICATION_ENQUEUE_RATE = 10f` and applied the limit only when `mNotificationsByKey.get(n.getKey()) != null` ("this is an update, rate limit updates only"). — [AOSP commit a61f179](https://android.googlesource.com/platform/frameworks/base/+/a61f179c3d95e2b04b82dcc4ef824be1f6c4690a%5E%21/)
- [AOSP-derived, third-party book] Current value: `DEFAULT_MAX_NOTIFICATION_ENQUEUE_RATE = 5f` (5 notifications/s). `MAX_PACKAGE_NOTIFICATIONS = 50` active notifications per package. Separate toast limits: 3/20s, 5/42s, 6/68s. — [AOSP Internals book](https://aospbooks.github.io/aosp-internal-book/28-notifications/)
- [MEM] In modern NMS the update rate check skips updates where `hasCompletedProgress()` is true, so a final "100%" update isn't shed. The rate is overridable via `Settings.Global` "max_notification_enqueue_rate". Not re-verified this session.
- [DOC] Google guidance: "Update the progress experience frequently and accurately to match the actual progression of the journey." No interval is given. — [Progress-centric notifications](https://developer.android.com/about/versions/16/features/progress-centric-notifications)
- [DOC] "Use a custom tracker icon to visualize state, which can be updated dynamically." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] `setWhen` countdowns and chronometers tick without app updates. — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates); [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] `MetricStyle` `TimeDifference.forStopwatch(startTime, FORMAT_CHRONOMETER_AUTOMATIC)` gives a system-ticking stopwatch metric. — [MetricStyle reference](https://developer.android.com/reference/android/app/Notification.MetricStyle)
- [Community] A Stack Overflow question on animating an ongoing notification's status-bar icon with an animated drawable reports that "can't show animation or colors". It has no answers. — [SO mirror](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/53533521/android-show-animation-in-status-bar)
- [PRESS/vendor] OneSignal: "Frequent updates are fine". It recommends an `IMPORTANCE_LOW` channel with no sound or vibration so updates don't alert. — [OneSignal](https://documentation.onesignal.com/docs/android-live-notifications)

### Inferences
- [INF] Animated drawables: notification icons cross processes as `Icon` objects. SystemUI inflates them into its own views, and nothing in the API starts an `Animatable`. AnimatedVectorDrawable and animated WebP/GIF in small, large or tracker icons should be expected to render as a static first frame, or fail. The status bar small icon is also tinted as a monochrome mask. Test it, but don't plan on it.
- [INF] Frame-swapping by re-posting with different tracker or small icons works within the update rate limit (about 5/s, with EWMA smoothing). In practice, about 1–2 updates/s is the safe ceiling for a visible "animation". Above the limit, updates are silently dropped, so frames get skipped and the last state shown may be stale. Each re-post triggers inflation in SystemUI. On AOD, display update cadence is reduced, so rapid frames won't show there.
- [INF] Battery: each update is a Binder IPC into system_server plus a SystemUI re-inflation. Continuous multi-Hz posting from a foreground service keeps the CPU awake, at the cost of the app process plus SystemUI. Chronometer, `setWhen` and `TimeDifference` are the battery-free way to show motion.
- [INF] Progress movement along the bar (`setProgress` per update) and tracker icon position are the sanctioned "animation". Whether SystemUI animates the transition between progress values is not documented.

### Gaps
- Current AOSP NMS code was not read directly. The 5/s figure comes from a third-party AOSP book, and the `hasCompletedProgress` exemption is from memory.
- No official doc or test result on AnimatedVectorDrawable or animated WebP in the tracker icon.
- Whether OEMs (Samsung) apply additional throttling.

---

## 6. Updating from a foreground service, WorkManager, or FCM (app closed)

### Takeaway
A Live Update is an ordinary notification. Any component that can call `NotificationManager.notify()` with the same ID can update it: a foreground service, WorkManager, AlarmManager, or an FCM message handler while the app is backgrounded or killed. The vendor SDKs (OneSignal, Adobe, Pushwoosh) all drive Live Updates through push. Google's docs don't prescribe a mechanism.

### Cited Findings
- [DOC] The codelab uses a main-thread `Handler.postDelayed` demo and doesn't cover background mechanisms. — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)
- [Vendor] OneSignal: a push carries a `live_notification` payload (start/update/end). The `NotificationServiceExtension` intercepts it, calls `event.preventDefault(true)`, and calls `NotificationManager.notify(id, …)` with the same ID; `end` calls `cancel(id)`. The extension "only runs when a push arrives" and keeps no state, so each payload must carry the full state. Use the same `collapse_id` (FCM `collapse_key`) per instance, a short TTL on updates, and the default TTL on `end`. The payload cap is 4 KB. A backstop of `setTimeoutAfter` 4h covers a missing `end`. Dismissal state must be persisted, or the next update re-posts. — [OneSignal](https://documentation.onesignal.com/docs/android-live-notifications)
- [Vendor] Adobe Journey Optimizer and Pushwoosh also offer push-driven Android Live Updates. — [Adobe tutorial](https://developer.adobe.com/client-sdks/edge/adobe-journey-optimizer/live-activities/android/tutorial); [Pushwoosh](https://www.pushwoosh.com/products/live-updates/)
- [DOC] "Don't repost Live Updates that the user dismissed. Use `setDeleteIntent` to detect dismissed updates." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)

### Inferences
- [INF] The notification persists after the app process dies. The system keeps it, and system-driven chronometers keep ticking. Only *changes* need a live process.
- [INF] FCM: high-priority data messages give the app a short execution window, enough to call `notify()`. The FCM docs (not fetched) note that high-priority messages that don't result in user-visible notifications may be deprioritized. Updating a visible Live Update counts as user-visible.
- [INF] A foreground service (type such as `location`, `dataSync` or `specialUse`) is the reliable path for second-level updates. Its own FGS notification can *be* the Live Update. WorkManager's minimum periodic interval is 15 min, so it only fits coarse updates or one-shot expedited work. AlarmManager exact alarms need `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM`.
- [INF] Prefer `setWhen`, chronometer or `TimeDifference` for anything time-based, so the process doesn't need to stay alive.

### Gaps
- No Google doc explicitly endorsing FGS vs FCM for Live Updates was found.
- Whether a Live Update posted from an FGS gets special treatment (for example FGS notification non-dismissibility combined with promotion) is undocumented.

---

## 7. User controls, permission, checks, demotion, acceptable use and policy

### Takeaway
Promotion requires the normal (install-time, user-revocable) `POST_PROMOTED_NOTIFICATIONS` permission, plus a per-notification request. The system sets `FLAG_PROMOTED_ONGOING` only if the notification qualifies and the user hasn't disabled the feature for the app. Users can demote individual updates or turn the feature off per app. No automatic system demotion for "misuse" is documented. Google's usage rules are explicit (ongoing, user-initiated, time-sensitive), but I found no Live Updates-specific Play policy.

### Cited Findings
- [DOC] Required: the manifest permission `android.permission.POST_PROMOTED_NOTIFICATIONS` (non-runtime), and a request via `EXTRA_REQUEST_PROMOTED_ONGOING` or `NotificationCompat.Builder#setRequestPromotedOngoing`. — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] Codelab: the permission "is granted to your app on install, but it is still possible for the user to revoke this permission." `canPostPromotedNotifications()` checks device support, the permission and user allowance. `hasPromotableCharacteristics()` checks the notification's construction. — [Codelab](https://developer.android.com/devsite/codelabs/notifications-rich-experience-live-updates)
- [DOC] `hasPromotableCharacteristics()` "does not consider whether the user disabled Live Updates for the app in settings." `NotificationManager.canPostPromotedNotifications()` "checks whether your app can post a promoted notification". `Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS` "allows apps to send users to Settings to enable this feature." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] `FLAG_PROMOTED_ONGOING` "should be set by the system if this notification is a promoted ongoing notification, both because it hasPromotableCharacteristics() and the user has not disabled the feature for this app." `isRequestPromotedOngoing()` (API 37) reports whether promotion was requested. — [Notification reference](https://developer.android.com/reference/android/app/Notification)
- [AOSP-derived] `FLAG_PROMOTED_ONGOING = 0x00040000`, set only by the system. There's an OS-owned rule `RESERVED_ID_PROMOTED` (201) that "highlights promoted notifications". — [AOSP Internals book](https://aospbooks.github.io/aosp-internal-book/28-notifications/)
- [DOC] Users can "temporarily dismiss or demote a live update notification, to a standard notification." "Posting unwanted Live Updates might cause users to revoke an app's posting permission." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [PRESS] Pixel user toggle: long-press the notification → "Turn off", or use the app's notification settings page. — [Android Authority QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- [DOC] Usage criteria: **Ongoing** ("actively in progress, with a distinct start and end"). Good fits: navigation, calls, rideshare, food delivery. Bad fits: ads, promotions, chat messages, alerts, upcoming calendar events, and "quick access to app features (use an app widget or custom Quick Settings tile instead)". **User-initiated** ("Don't show ambient information... Don't allow activities triggered by other parties to generate Live Updates"). **Time-sensitive** (package tracking is inappropriate because "the user doesn't need to constantly monitor this"; a boarding pass only becomes one once boarding starts). — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] Android 17 widens the sanctioned use cases to "health and fitness apps, timers, and travel". — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style)
- [Policy, general] Google Play's general policies on notifications and on unauthorized use or imitation of system functionality exist. I found no Live Updates-specific clause. — [Play: Unauthorized Use or Imitation of System Functionality](https://support.google.com/googleplay/android-developer/answer/9969861?hl=en)

### Inferences
- [INF] Enforcement of the usage criteria is mainly social and UX: users demote or revoke, and OEMs "can enforce additional criteria". A persistent "island" app (always-on ambient info, quick launcher) would violate the documented criteria ("ambient information", "quick access to app features"). Expect user revocation, possible OEM filtering, and Play review risk under general notification and system-imitation policies.
- [INF] Checking `getNotification().flags & FLAG_PROMOTED_ONGOING` on `getActiveNotifications()` after posting is the runtime way to confirm promotion actually happened.

### Gaps
- No documented automatic system demotion heuristic (for example for overly frequent updates or long durations).
- No Play Console declaration form or policy text specific to `POST_PROMOTED_NOTIFICATIONS` was found.

---

## 8. Where Live Updates appear: Pixel vs Samsung One UI 8/8.5/9 Now Bar

### Takeaway
On Pixel (Android 16 QPR1+), Live Updates appear as a status bar chip, at the top of the shade, fully expanded on the lock screen and AOD (outlined), and as heads-up, and they bridge to some Wear OS devices. Samsung One UI 8 maps Android Live Updates into its Now Bar and Live Notifications. In early One UI 8 betas this needed a developer option ("Live notifications for all apps"). Reporting on One UI 9 says any app using the new layout shows automatically. Samsung's per-category or allowlist status is not clearly documented.

### Cited Findings
- [DOC] Promoted notifications "appear more prominently on system surfaces, including at the top of the notification drawer and the lock screen, and as a chip in the status bar." "Live Updates are bridged to some connected Wear OS devices." — [Live Updates guide](https://developer.android.com/develop/ui/views/notifications/live-update)
- [DOC] MetricStyle figures show AOD, promoted, expanded and collapsed states. — [MetricStyle guide](https://developer.android.com/develop/ui/views/notifications/metric-style)
- [PRESS] Pixel QPR1: fully expanded on the lock screen and on AOD as "a clean outline", plus "an always-visible status bar chip". A heads-up example is shown. — [Android Authority QPR1](https://www.androidauthority.com/android-16-qpr1-live-updates-3573399)
- [PRESS] Feb 2026 Canary redesign of the tile: full-width bar, app icon on top, pill actions. — [Android Authority Canary](https://www.androidauthority.com/android-canary-live-updates-new-look-3640753/)
- [PRESS] One UI 7 Live Notifications: "only a handful of apps, mostly from Samsung itself, could create them". One UI 8 uses the Android 16 Live Updates API. Google said at I/O 2025 that Samsung would bring Live Updates into the Now Bar. In One UI 8 Beta 3 the developer option "Live notifications for all apps" was required. Mishaal Rahman confirmed that Live Updates from compatible apps then appeared in the status bar and Now Bar. — [Android Authority One UI 8](https://www.androidauthority.com/one-ui-8-live-updates-support-3573794)
- [Vendor] OneSignal (2026): "Samsung may require the 'Live notifications for all apps' developer setting before third-party Live Updates appear in the Now Bar." — [OneSignal](https://documentation.onesignal.com/docs/android-live-notifications)
- [PRESS] One UI 9 (May 2026 report): Now Bar expands to health and fitness, timers and travel via Android 17 Metric Style. "any app that supports this new layout will automatically show up in the Now Bar in One UI 9.0". Uber is cited as a One UI 8 third-party example. — [SamMobile](https://www.sammobile.com/?p=16659637)
- [PRESS] Reports on One UI 8.5 adding Now Bar alarm and other items exist, but they weren't read in this session. — [SamMobile 8.5](https://www.sammobile.com/news/one-ui-8-5-two-more-additions-now-bar/); [PhoneArena](https://www.phonearena.com/news/one-ui-8-5-is-hiding-a-new-now-bar-upgrade-and-it-may-change-how-you-use-your-phone-daily_id176427)

### Inferences
- [INF] Samsung's Now Bar has historically been curated (Samsung apps plus selected partners). Whether stable One UI 8/8.5 shows *arbitrary* third-party Live Updates without the developer toggle is unconfirmed. One UI 9 reporting suggests open, template-based admission, at least for MetricStyle categories. Developers should test on real devices and treat Samsung behavior as OEM-specific ("OEMs can enforce additional criteria").
- [INF] On Pixel, eligibility is purely rule-based, with no allowlist.

### Gaps
- No Samsung developer documentation on Now Bar or Live Notifications eligibility was retrieved. Samsung's older Live Notifications partner program details weren't found.
- Whether One UI 8.5 stable removed the "Live notifications for all apps" developer toggle requirement.
- How Samsung renders ProgressStyle and MetricStyle (layout, chip width) versus Pixel.
- The direct SamMobile URL for the One UI 9 article failed to fetch; the `?p=` alias succeeded.
