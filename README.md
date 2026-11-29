# Live Island

A tiny test app that posts Android **Live Updates** (promoted ongoing notifications, Android 16+),
to see whether ColorOS 17 / OnePlus shows them in its island (Fluid Cloud / Live Alerts).

## Install with Obtainium

Add this repo URL in Obtainium: `https://github.com/ElayBarLev/LiveIsland`.
Every push to `main` builds a signed APK and publishes a GitHub release.

## What it does

- **Show text island**: posts a Live Update whose status chip shows your text (`setShortCriticalText`)
- **5-minute timer**: a countdown chip (`setUsesChronometer` + `setChronometerCountDown`)
- **Delivery progress demo**: a `ProgressStyle` bar that moves forward every 3 seconds
- A status line showing `canPostPromotedNotifications()` and `hasPromotableCharacteristics()`

## The bits that make it a Live Update

```java
new NotificationCompat.Builder(ctx, CHANNEL_ID)
    .setSmallIcon(R.drawable.ic_island)
    .setContentTitle("...")            // required
    .setOngoing(true)                  // required
    .setRequestPromotedOngoing(true)   // required
    .setShortCriticalText("Hi!")       // chip text
```

Plus `<uses-permission android:name="android.permission.POST_PROMOTED_NOTIFICATIONS" />` in the manifest.
No custom RemoteViews, not colorized, not a group summary, and the channel importance must be above MIN.

## Build locally

`./gradlew assembleDebug` (needs the Android SDK with platform 37).
