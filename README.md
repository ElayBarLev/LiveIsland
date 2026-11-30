# Live Island

A tiny test app that posts Android **Live Updates** (promoted ongoing notifications, Android 16+) to see how
ColorOS 17 / OnePlus shows them in its island (Fluid Cloud / Live Alerts). It's the starting point for a fully local,
procedurally generated mascot that lives by the camera hole.

Docs, design decisions, code review and research are in [`docs/`](docs/README.md).

## What it does

- **Show text island**: posts a Live Update whose status chip shows your text (`setShortCriticalText`)
- **5-minute timer**: a countdown chip (`setUsesChronometer` + `setChronometerCountDown`)
- **Delivery progress demo**: a `ProgressStyle` bar that moves forward every 3 seconds
- A status line showing `canPostPromotedNotifications()` and `hasPromotableCharacteristics()`

On ColorOS, turn on the app's Fluid Cloud / Live Updates switch in its notification settings. It's off by default for third-party apps.

## Build (local)

Needs JDK 21 and the Android SDK with platform 37.

```bash
./gradlew installDebug      # build + install to the connected phone
./gradlew assembleRelease   # signed APK in app/build/outputs/apk/release/
```

There's no CI. Builds, tests and releases run from the developer's PC. v1.0.3 on GitHub Releases is the last CI-built
version, and can be installed with Obtainium from `https://github.com/ElayBarLev/LiveIsland`.

## The bits that make it a Live Update

```java
new NotificationCompat.Builder(ctx, CHANNEL_ID)
    .setSmallIcon(R.drawable.ic_island)  // monochrome
    .setContentTitle("...")              // required
    .setOngoing(true)                    // required
    .setRequestPromotedOngoing(true)     // required
    .setShortCriticalText("Hi!")         // chip text, ≤ 7 chars
```

Plus `<uses-permission android:name="android.permission.POST_PROMOTED_NOTIFICATIONS" />` in the manifest.
No custom RemoteViews, not colorized, not a group summary, and the channel importance must be above MIN.
