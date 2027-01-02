<img src="docs/images/hero.webp" alt="Loupe on two phones. On one, a playing video of a jellyfish is zoomed to 2.5x. On the other is the Pictures screen in light Sand colours.">

Loupe is a photo and video gallery for Android. Videos zoom exactly like photos: double-tap, pinch
and pan, even while they play.

Android 13 or newer · [Download the APK](https://github.com/skltn-ez/Loupe/releases/latest) · [Build it yourself](#build)

<table>
  <tr>
    <td width="50%"><img src="docs/images/pictures.webp" alt="The Pictures screen: photos in rows of mixed sizes, grouped by day."></td>
    <td width="50%"><img src="docs/images/frame.webp" alt="Setting a frame on a video, so that it opens on that part of the picture."></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/albums.webp" alt="The Albums screen: Recent and Favorites first, then the albums on the phone."></td>
    <td width="50%"><img src="docs/images/pick.webp" alt="Three photos picked in the Pictures screen."></td>
  </tr>
</table>

## What it does

- **Zoom.** Double-tap where you want to look, pinch to 6x or more, and drag around. It works the same
  on photos and videos, and never interrupts a video.
- **Swipe down to close.** Pull a photo or video down to go back to where you were.
- **Pictures and Videos.** Grouped by day, in rows of mixed sizes where every photo keeps its shape.
- **Albums.** Recent and Favorites first, then the albums on your phone.
- **Essential albums.** Switch off albums like screenshots or chat images in Settings, and they no longer
  show in Pictures and Videos. They stay in Albums.
- **Move around fast.** Pinch the grid for smaller or larger photos, drag the handle on the right edge
  to jump through months and years, or tap the pill above the tabs to go back to the top.
- **Photo strip.** Small pictures under the one you are viewing show what comes before and after. Drag
  or tap them to go further.
- **Play.** Hold anywhere on a video for 2x. Skip 10 seconds, or hold the skip buttons for the previous
  or next video. Mute, and lock the rotation.
- **Lock the frame.** Keep a video on one part of the picture, in the shape you want. Loupe remembers it
  for that video and never changes the file. Double-tap to see the whole picture.
- **Save what you see.** Zoom in on a photo or video and tap crop. That part is saved as a new photo at
  full resolution.
- **Crop and straighten.** Crop, turn or tilt a photo or a video and save it as a copy. The original never
  changes. While zoomed, hold crop to get here. A video can change its crop at several moments: scrub, tap +.
- **Copy text from photos.** Hold a word in a photo, drag to choose more, then copy or share it. Works
  with Latin letters and Devanagari.
- **QR codes.** Hold a QR code in a photo to see its full link, then open or copy it. A Wi-Fi code can connect your phone.
- **Miniplayer.** Tap its button beside the seek bar and the video keeps playing while you browse the rest
  of the app. Pull its corner or pinch it to resize.
- **Float over other apps.** Leave Loupe with the miniplayer open while a video plays and it
  carries on in a small window. Allow "Float over other apps" in Settings for Loupe's own window,
  or Android's picture-in-picture is used.
- **Pick several.** Long-press and drag, or take a whole day or everything, then share, favorite or trash
  them together.
- **Clean up.** Tap the cards button beside a title and go through your photos one by one, in
  random order: swipe right to keep, left to delete, or send one to an album. You see the whole
  list again before anything moves or goes to the trash.
- **Details.** Swipe up on a photo or video to see when it was taken, file name, dimensions, file
  size and album. Tap the album to open it.
- **Trash.** See how many days each item has left, and restore it. Loupe never deletes for good.
- **Your look.** Six colour sets in light, dark, black, or the same as your phone.
- **Your way.** Photo size, double-tap zoom, rotation, autoplay, sound and loop are all in Settings.
- **Open from other apps.** Loupe can show photos and videos that other apps open.

<img src="docs/images/themes.webp" alt="The Settings screen in six of Loupe's looks: Sand, Lagoon and Rose in light, Plum, Ink and Aurora in dark.">

## Your photos stay yours

Loupe does not ask for internet access. Favorites and settings are stored in the app. Text and QR codes
are read on your phone by Google Play services, which downloads what it needs for that once.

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

Kotlin, Jetpack Compose, Media3 ExoPlayer, Coil, Room, ML Kit and
[Telephoto](https://github.com/saket/telephoto). The font is Albert Sans, under the
[SIL Open Font License](docs/licenses/albert-sans-OFL.txt).

- [docs/SPEC.md](docs/SPEC.md): how everything should look and behave
- [tools/readme/](tools/readme): how the pictures above are made

The pictures show the real app with sample photos from [Lorem Picsum](https://picsum.photos).
