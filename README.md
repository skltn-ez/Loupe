# Loupe

An Android gallery where videos zoom exactly like photos: double-tap, pinch and pan, even
while they play.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/pictures.jpg" alt="Pictures tab: photos of mixed sizes with a glass bar for Pictures, Albums and Videos"><br>Photos keep their shape</td>
    <td align="center" width="33%"><img src="docs/screenshots/albums.jpg" alt="Albums tab: square covers with the name and count inside"><br>Recent and Favorites first</td>
    <td align="center" width="33%"><img src="docs/screenshots/video.jpg" alt="A playing video zoomed to 2.5x, with glass controls"><br>Zoom while it plays</td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/frame.jpg" alt="Setting a 4:5 frame on a video"><br>Lock a video to a frame</td>
    <td align="center" width="33%"><img src="docs/screenshots/themes.jpg" alt="Appearance page with six colour sets and Light, Dark, Black and Match phone"><br>Six colour sets</td>
    <td align="center" width="33%"><img src="docs/screenshots/settings.jpg" alt="Settings page in the light Sand colours, with previews for photo size and double-tap zoom"><br>Settings with live previews</td>
  </tr>
</table>

## Features

**Zoom**
- Double-tap to zoom in where you tapped, pinch to 6x or more, and drag to look around.
- Works the same on photos and videos. Zooming never interrupts a video.

**Browse**
- Photos keep their own shape, in rows of mixed sizes with hairline gaps.
- Pictures and Videos tabs grouped by day. Albums start with Recent and Favorites.
- Pinch a grid to zoom smoothly between small, medium and large photos.
- Drag the handle on the right edge to jump through months and years, or tap the pill above
  the tabs to go back to the top.

**Watch**
- Hold anywhere on a video for 2x speed, or pick 0.5x, 1x, 1.5x or 2x.
- Skip 10 seconds back or forward, seek, mute, and lock the rotation.
- Lock a video to one part of the picture, in the shape you want. Loupe remembers it for that
  video, the file stays as it is, and a double-tap shows the whole picture again.
- Save the part of the video you see as a photo, at the video's own resolution.
- Swipe a video down to keep it playing in a miniplayer while you browse the rest of the app.

**Organize**
- Long-press and drag to pick several items, then share, favorite or trash them together.
- See when a photo or video was taken, its file name, dimensions, file size and album.
- See what is in the trash, with the days left on each item, and restore it. Loupe never
  deletes anything for good.
- Open photos and videos from other apps in Loupe.

**Make it yours**
- Six colour sets: Aurora, Sand, Lagoon, Plum, Rose and Ink.
- Light, dark, black, or the same as your phone.
- Photo size and double-tap zoom, each with a live preview, and the starting rotation.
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
[Telephoto](https://github.com/saket/telephoto). The font is Albert Sans, under the
[SIL Open Font License](docs/licenses/albert-sans-OFL.txt).

How everything should behave is described in [docs/SPEC.md](docs/SPEC.md).

The sample photos in the screenshots are from [Lorem Picsum](https://picsum.photos).
