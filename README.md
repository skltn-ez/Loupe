# Loupe

A small, dark Android gallery where videos zoom exactly like photos: double-tap, pinch and
pan, even while they play.

<p align="center">
  <img src="docs/screenshots/pictures.png" width="31%" alt="Pictures tab: a grid of photos with a floating bar for Pictures, Albums and Videos">
  <img src="docs/screenshots/photo.png" width="31%" alt="Photo viewer with share, favorite and trash buttons">
  <img src="docs/screenshots/video.png" width="31%" alt="Video viewer with playback controls, speed, miniplayer and a seek bar">
</p>

## Features

**Zoom**
- Double-tap to zoom in where you tapped, pinch to 6x or more, and drag to look around.
- Works the same on photos and videos. Zooming never interrupts a video.

**Browse**
- Pictures and Videos tabs grouped by day, and albums with Favorites pinned first.
- Pinch a grid to show 2 to 5 photos per row.
- Drag the handle on the right edge to jump through months and years.

**Watch**
- Hold anywhere on a video for 2x speed, or pick 0.5x, 1x, 1.5x or 2x.
- Skip 10 seconds back or forward, seek, mute, and lock the rotation.
- Swipe a video down to keep it playing in a miniplayer while you browse the rest of the app.

**Organize**
- Long-press and drag to pick several items, then share, favorite or trash them together.
- See what is in the trash, with the days left on each item, and restore it. Loupe never
  deletes anything for good.
- Open photos and videos from other apps in Loupe.

**Settings**
- Accent color, photos per row, double-tap zoom level and starting rotation.
- Autoplay, start muted and loop for videos.

**Private**
- Loupe does not ask for internet access. Favorites and settings are stored in the app.

## Requirements

Android 13 or newer.

## Build

You need JDK 17 or newer and the Android SDK (platform 36).

Every build, including debug builds and tests, needs a signing key. Add these to
`~/.gradle/gradle.properties`, never to the repo:

```properties
LOUPE_STORE_FILE=/path/to/your/keystore
LOUPE_STORE_PASSWORD=...
LOUPE_KEY_ALIAS=...
LOUPE_KEY_PASSWORD=...
```

Then (on Windows, use `gradlew.bat` in place of `sh gradlew`):

```sh
sh gradlew testDebugUnitTest lintDebug   # tests and lint
sh gradlew assembleRelease               # app/build/outputs/apk/release/
```

## Built with

Kotlin, Jetpack Compose, Media3 ExoPlayer, Coil, Room and
[Telephoto](https://github.com/saket/telephoto).

How everything should behave is described in [docs/SPEC.md](docs/SPEC.md).
