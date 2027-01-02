# Loupe — personal Android gallery (spec)

Goal: a minimal gallery where videos zoom exactly like photos (double-tap + pinch + pan, even while playing).
Audience: Sira only, sideloaded. Built by Devin; Claude writes the prompts.

Product reason to exist: VIDEOS zoom exactly like photos — double-tap zoom, pinch zoom,
pan, while still playing. Minimal, modern; every button is a pill.
Target device: Samsung A24 (sideloaded release build, `applicationId` `com.sira.loupe`).

## Stack
Kotlin, Jetpack Compose (Material 3), single activity, Navigation Compose, ViewModel +
StateFlow, coroutines, Coil 3 (incl. video frame thumbnails via `coil-video`; small ones come from
Android's own thumbnails), Room
(set up in phase 1; favorites land in phase 4), Media3 ExoPlayer (phase 3),
saket/telephoto zoomable (phase 2), ML Kit through Play services for text and QR codes. No Hilt — manual DI. minSdk 33, compile/targetSdk
latest stable. All versions pinned in `gradle/libs.versions.toml`; agents must not
upgrade them.

Package layout (`com.sira.loupe`):
- `data/` — `MediaRepository` interface + MediaStore impl, models, pure grouping/sorting/formatting
- `settings/` — the settings and how they are stored
- `ui/` — one package per screen (`timeline`, `albums`, `album`, `viewer`, `settings`, `trash`,
  `open`, `cleanup`), plus `grid`, `selection`, `player`, `viewer/frame`, `viewer/text`, `theme` and `components`

## Screens
Three tabs behind a floating pill nav (Pictures | Albums | Videos), plus Album grid,
Viewer, Settings, Appearance and Trash:
1. **Pictures** (start tab) — all images + videos as a timeline grouped by local day, except
   those in albums switched off under "Essential albums".
2. **Albums** — grid of square covers with the name and count inside them. "Recent" (today
   and the 6 days before, four photos as its cover, left out when empty) comes first, then
   "Favorites", then the MediaStore albums (images + videos grouped by bucket), newest first.
   Picking and merging albums: see "Merging albums".
3. **Videos** — videos only, same timeline layout and the same albums as Pictures.
4. Album — same grid without day headers, newest first.
5. Viewer — pager over the media source it was opened from.
6. Settings — opened by the gear beside each tab's title. See "Settings".
7. Appearance — opened from settings. See "Settings".
8. Trash — opened from settings. See "Trash".
9. Clean up — opened by the cards button beside the title of Pictures, Videos and albums. See "Clean up".

The title of a tab, album or page, with what is in it below, scrolls away with the content.
The back button stays in place.

## Media model
`id`, `contentUri`, `isVideo`, `dateTaken` (nullable; fallback `dateAdded`),
`durationMs`, `width`, `height`, `bucketId`, `bucketName` (nullable).
Images and videos are queried together. Grouping/sorting/formatting are pure,
unit-testable functions. Width and height are swapped for items MediaStore marks as
rotated. Album cover = newest item. Queries off the main thread; reload on app resume.

## Zoom (core) — identical for photos and videos
- Double-tap: 1x <-> 2.5x (1.5x, 2x or 3x in settings) centred on tap point, animated; with a
  locked frame it does something else, see "Frame lock". Pinch: 1x–6x
  (further if full resolution needs it). 1x is the fitted picture, whatever its size. Drag pans when
  zoomed, clamped to edges.
- Zoomed (>1x): pager swipe disabled. At 1x: swipe to next/previous item.
- Swipe an unzoomed photo or video down to close it. It follows the finger; let go early, or
  flick back, and it returns to its place. While text or a code is selected in a photo, a drag
  down doesn't close it.
- Swiping away resets that item's zoom. Single tap toggles controls. While zoomed, the top
  row shows how far.
- Photo strip above the actions: small pictures (27 x 36dp) of what comes before and after,
  the one on screen in the middle and a little bigger. It follows the pager. Drag, flick or tap
  it to go further; nothing plays until it is still. Hidden for a single item and on screens
  under 480dp high (a phone held sideways). On a video it shows only once paused, above the
  scrubber, and leaves on play or with the controls; used to go to
  another video, it stays until the controls leave.
- Video: zooming never pauses playback; play/pause/seek/loop never reset zoom.

## Video
- One ExoPlayer instance for the whole app (`ui/player`), attached to the current viewer
  page or the miniplayer; other pages show thumbnail.
- Render with TextureView (Compose transforms don't apply to SurfaceView).
- Loops and autoplays when the page settles, sound on; each can be changed in settings.
  With looping off, play at the end starts over.
- Opened or swiped to, a video has nothing over it. A tap shows the controls (auto-hide 3s while playing): white
  icons without pills in every theme, straight on the video, which is dimmed behind them, most at
  the top and bottom. Play/pause and back/forward 10s in the middle; at the bottom the scrubber
  with time and length under it, then favorite, crop, miniplayer, share and trash. Mute is at
  the top, beside rotation (which makes way while the video is zoomed). Photos keep their pills.
- Swiping up on an unzoomed photo or video opens its details. Details and the other
  panels can be dragged down to close.
- Holding back or forward 10s plays the previous or next video of the same grid.
- Hold anywhere on a playing video: 2x until released, zoomed or not. Skipping uses
  buttons, not double-tap, because double-tap is for zoom and the frame lock.
- Size the picture from the decoder, not MediaStore, which can report portrait videos
  with width and height swapped.
- The screen stays on while a video plays.
- Save this frame: while zoomed, or in a locked frame, a tap on the crop button saves the part of the picture on screen as a JPEG in
  `Pictures/Loupe`, at the video's own resolution. A note with the size and "View" shows for
  about 4 seconds; "View" pauses the video and shows the photo.

## Frame lock (videos)
Keeps a video on one part of the picture. The file is not changed (`data/LockedFrame.kt`,
`ui/viewer/frame`).
- Zoom in and tap "Lock" to start from what is on screen. Drag and pinch the video under the
  frame, pick a shape (As seen / Original / 1:1 / 4:5 / 16:9), then "Lock frame" or "Cancel".
- Remembered per video in SharedPreferences: next time it opens showing only the frame.
  Files from outside the phone's library keep theirs only while the viewer is open.
- Double-tap switches between the frame and the whole video, with the frame outlined.
  Zoomed further in by pinching, double-tap first goes back to 1x.
- The "Locked" pill opens a menu: show whole video, change frame, unlock. "Back to frame"
  shows when zoomed or on the whole video.
- Swiping away and back shows the frame again. The miniplayer shows the whole video.

## Miniplayer
- Opened only by its button in the bottom row of the viewer, never by a swipe; returns to the
  previous screen while the video plays on, uninterrupted, in a floating window above all screens.
- Resizes by pulling the arrows in its free top corner (only while the buttons are shown) or by
  pinching (always); tapping the arrows steps through larger sizes. From 144dp to all the width or
  height there is, 208dp at first, and remembered. The bottom corner at its side stays put. Too
  small for the skip buttons, it hides them. Close is in the other top corner.
- Buttons (play/pause, 10s, close, resize) fade out 2 s after the last touch while playing (longer
  if Android's accessibility timeout asks for it). They stay while paused or while a finger is on
  the video, and are hidden while it is dragged. A tap when they are hidden shows them; a tap when
  they are shown opens the video. Progress line.
- Drag to move. Let go with speed and it is thrown: it lands at position + speed x 0.25 s on the
  nearest side, with a small bounce, and stays on the screen; it can be caught in the air. Let go
  without speed, it goes to the nearest side at the same height. A throw never closes it.
- Keeps playing while browsing and viewing photos; opening another video replaces it.
- Back and forward 10s beside play; holding them plays the previous or next video.

## Floating over other apps
- Only a playing video that was put in the miniplayer with its button floats when Loupe is left.
  One in the full-screen viewer pauses and carries on when Loupe is back. Nothing floats by itself.
  Closing it or locking the phone pauses the video.
- With Android's "Display over other apps" permission it is Loupe's own window
  (`ui/player/FloatingWindow.kt`): the miniplayer's look, size and gestures (fading buttons, throw,
  resize as above); a tap when the buttons are shown opens Loupe.
  Its back and forward buttons skip 10s on a tap; held, they play the previous or next video, as
  in the miniplayer and the viewer. Loupe never asks for this by itself: the row is in settings.
- Without it, Android's picture-in-picture (`ui/player/FloatingVideo.kt`): back 10s, play/pause,
  forward 10s, and next where Android allows a fourth button. Android reports only taps there.
- Meanwhile Android's media controls show in the notification shade: seek bar, previous,
  play/pause, next (`ui/player/MediaControls.kt`). They go when Loupe is back. For Loupe's own
  window a foreground service holds the notification (`PlaybackService.kt`).
- Next and previous follow the grid the video was opened from, videos only, and stop at its ends.
  Back in Loupe, the miniplayer shows the video that was playing last.
- Not for videos opened from other apps; those still pause in the background.

## Orientation button (photos + videos)
Cycles Auto -> Portrait lock -> Landscape lock, with a short note saying which. Lasts while viewer is open; each viewer
starts at the rotation picked in settings (Auto by default).

## Actions (pill buttons in viewer)
One pill at the bottom, the same place for photos and videos.
- Share: ACTION_SEND with content URI.
- Every button acts on the item mostly on screen, also while pages still slide. After a tap or
  flick on the strip it is the one the strip is going to.
- Favorite: in-app only (Room), heart toggle. A heart stays when its file can't be found, for
  example with the memory card out; Favorites leaves it out until the file is back. File name,
  size, date and folder are kept with it, so that it finds its file again when Android builds
  its media list anew and gives every file a new id (`data/Favorites.kt`).
- Crop and rotate: see "Crop and rotate".
- Details: a sheet with the date and time, file name, size in pixels, file size, length of a
  video, and album. Tapping the album opens it.
- Trash: MediaStore.createTrashRequest, then remove from pager. Android's own confirmation is
  the only one; Loupe adds none. Recoverable for 30 days.

## Text and QR codes in photos
Photos only: a long press on a video plays it at 2x. The whole photo is read on the phone when it is
long-pressed, not before (`data/PhotoReader.kt`, `ui/viewer/text`).
- On a word: the word is chosen. Keep the finger down and drag, or drag the two handles, to choose
  more, in reading order. Copy, Share and Select all float beside it. Line breaks are kept.
- On a QR code: a card shows everything it says. A web address (http or https) can be opened or
  copied. A Wi-Fi code shows the network and its password, with Connect and Copy password (hidden in
  Android's copy preview). Connect opens Android's own panel, which asks before it saves and joins, so
  Loupe needs no Wi-Fi permission. Old WEP and company logins can't be joined that way and are only
  copied, like anything else. Loupe never opens a link before showing all of it, and never
  opens one with spaces or invisible characters in it.
- On neither: a short note says so. A wait of more than 0.4 seconds shows a note too.
- The other buttons hide meanwhile. A tap, back or swiping to another photo puts it away; pinching and
  panning don't, and the marks stay on the photo.
- Reads the Latin alphabet and Devanagari, up to 8 megapixels of the photo.
- A sharp photo of a screen shows the screen's own dots, which hide a QR code from the reader. When no
  code is found, it looks again at half and a quarter of the size.
- ML Kit through Google Play services, which downloads what it needs once (on a phone where no other app
  has done so, the first long press waits for it and needs internet). Loupe itself has no internet
  permission: the manifest takes out the ones ML Kit's library asks for, and the service through
  which it would send usage reports.
- Each reader is tried on its own. Latin text and QR codes don't wait for the Devanagari reader; it joins
  once Play services has it.

## Crop and rotate
For photos and videos, from the crop button. While zoomed, a tap saves what is on screen as a new
photo at full resolution instead, and holding the button opens this screen. The photo, or the video's frame on screen, moves under an upright frame (`ui/viewer/crop`).
- Drag to move the photo, pinch to zoom it, pull a corner to resize the frame. The frame never
  leaves the photo. Lines at the thirds show while a finger is down.
- A dial straightens up to 45 degrees each way in whole degrees; a button turns the photo a
  quarter to the left.
- Shapes: Free, Original, 1:1, 4:5, 16:9. Choosing one takes the largest frame of that shape.
- Reset shows once something changed. Cancel or back leaves everything as it was.
- "Save copy" writes a new JPEG in full size to Pictures/Loupe, dated now. The original is
  never changed. A crop without a tilt keeps the exact pixels (then saved at JPEG quality 95).
- Videos can have several crop areas. Scrub to a moment and tap + to start a new one there; the frame
  then moves on its own, and the saved video jumps to the new area at that time. From the second area on,
  a dot marks each start; on a start, the round button removes that area. All areas share one shape,
  tilt and quarter turn. Play shows the crop jumping along. Starts are at least 0.1 s apart and from the end.
- Videos: the copy is a new MP4 of the whole length with its sound, encoded again with Media3
  Transformer (`data/VideoCutter.kt`) at about the original's quality, also in Pictures/Loupe.
  A note counts up in the viewer; the copy goes on if the viewer closes, but stops if Android
  stops Loupe in the background. One copy at a time.

## Picking several items
- Long-press a thumbnail in any grid to pick it; keep the finger down and drag to pick
  everything in between, dragging back lets go again. Holding near the top or bottom
  scrolls on. Then taps pick and unpick.
- While picking, each day in Pictures and Videos has a round mark beside its name: a tap picks the
  whole day, or lets go of it if all of it was picked. A long press on a day starts picking with it.
- A close button, the count and "Select all" (until everything is picked) show at the top, the nav bar makes way for the action group:
  share (up to 500, `ACTION_SEND_MULTIPLE`), favorite (removes the heart if all have one),
  trash (one system confirmation, up to 2000).
- Back or close ends it; so does favoriting or trashing. Sharing keeps the picks.
- The logic is in `ui/selection` and knows nothing about the grid's layout.

## Merging albums
Albums tab only (`ui/albums`, `data/AlbumMerge.kt`).
- Long-press an album cover to pick it; then a tap picks or unpicks. Unpicking the last one ends
  picking. No dragging. A long press while picking does the same as a tap.
- Recent, Favorites and albums without a folder can't be picked: a long press does nothing, and
  while picking they are dimmed and a tap does nothing.
- While picking, the header shows "2 selected" in place of the title, the nav bar goes, and picked
  covers shrink and show the check mark as photos do. Back or the close button ends picking. Albums
  that no longer exist after a reload are let go.
- At the bottom: "Merge" with two or more picked; with one, "Pick another album"; "Merging…" while it runs.
- "Merge" opens "Keep which album?": one row per picked album, in tab order. The album with the most
  items is chosen first (the first of equal ones). An album can be kept only if every item that
  would move into its folder can go there (`data/AlbumMove.kt`); others are dimmed with
  the reason in place of the count.
- The sheet says how many items move and that the other albums disappear. Android asks once; if the
  user refuses, picking stays. Then the items move (`MediaRepository.move`), picking ends, the list
  reloads, and one line says what moved. Only one merge at a time.

## Essential albums
A page opened from settings, with a switch for every album (`data/EssentialAlbums.kt`).
- Pictures and Videos leave out what is in an album that is switched off, and so do Clean up opened
  from them, the viewer and the previews in settings. Nothing is moved or deleted.
- Albums, Recent and Favorites still show everything.
- All albums are on at first. "All albums" at the top switches every one. Only the ones switched off
  are remembered, by folder, so a new album shows until it is switched off.
- The album's own switch decides, so what is merged or moved into one that is off leaves Pictures.

## Clean up
Goes through a tab or album one item at a time, in a random order (`data/CleanUp.kt`, `ui/cleanup`).
The order stays the same during a visit, also after Undo or a look in the viewer. Each visit, and
"Go through them again", makes a new one.
- One big card with the whole photo, or a still of the video, on it. Swipe right to keep, left to
  delete. Past a quarter of the width, or with a flick, letting go decides; a flick back takes it back. A
  "Keep" or "Delete" label shows which it will be. The next card comes up from below.
- Buttons below do the same: Delete, Undo, Album, Keep. Undo goes back one by one to where this visit
  began, and takes back an album choice too.
- Album opens a sheet, "Move to album", with "New album" first and one row per album below it (cover,
  name, item count). Albums the item can't go to, and the one it is in now, are left out. Choosing one
  sends the card up and keeps the album as its place. "New album" asks for a name (1 to 60 characters,
  none of `/ \ : * ? " < > |`, no control characters, not starting with a dot) and creates
  "Pictures/<name>/" on the item's volume, or uses an existing album with that name, ignoring case.
- A tap on the card opens that item in the viewer, to zoom or play it.
- Nothing moves while swiping or choosing. The button at the top right counts what is to be deleted
  and moved (its icon is a check once there are moves) and opens the list; a tap there keeps an item
  after all. The list has a heading per group: "To delete", then "To <album>" for each album.
- The button at the bottom does the next step. With moves it is "Move N to <album>" (or "Move N to
  albums" for several), which moves the files with Android asking once for all of them (up to 2000).
  Moved items count as kept. Items that couldn't be moved stay in the list, with a notice saying how
  many. While files are moving the button says "Moving…", and those items can't be changed
  any more. Then "Move N to trash" asks Android once for all deletions (up to 2000), as before. The list
  stays while deletions are left; otherwise it closes, or leaves when it was opened on the way out.
- Every choice is remembered (SharedPreferences), also for the list when leaving without trashing.
  Kept and moved items don't come up again, in any tab or album, until "Go through them again" there.
  Choices stay on files that were edited, and follow files that Android gave new ids (same size and
  time). Only an edited file that was marked for deleting, or another file under the same id, is asked about again.

## Trash
Everything Android still has in its trash, last trashed first, in the same grid as an album,
with the days left on each thumbnail. Tap (or long-press and drag) to pick, then "Restore":
the system confirms and the items go back where they were. Loupe never deletes for good.
Hearts are dropped when an item is trashed in Loupe and do not come back.

## Moving through a grid
- Photos keep their own shape (`ui/grid/MosaicLayout.kt`): rows fill the width, 1dp apart, and
  are split so that their heights stay close to the chosen photo size. Unknown sizes count as
  square; very long or tall ones are cropped a little.
- A thin line inside every photo and album cover marks its edge, so that one in the page's own
  colour stays separate in every colour set and theme.
- The first day starts with one photo across the width, every second day after it with one
  photo beside two stacked ones (if it has three or more). Albums and trash start with one
  photo across.
- Photo size: Small / Medium / Large aim for rows of 105 / 180 / 235dp, with at most 6 / 6 / 2
  photos in a row. Pinching a grid changes it too (saved, same as the setting). Trash has no
  pinch.
- During a pinch (`ui/grid/PinchToResize.kt`) the grid zooms with the fingers, the pinched photo
  stays under them, and the rows fade from one size to the next. Letting go settles on the size
  the fingers were heading for (30% of the way is enough). Past S or L the grid gives up to 6%.
- Back to top: a pill above the nav bar once a tab is scrolled 420dp down. Tapping the
  current tab does the same.
- A handle on the right edge shows while scrolling, in grids at least 3 screens long (not in
  trash). Dragging it moves through the whole grid, naming the month and marking where each
  year starts.

## Opening from other apps
Loupe is offered for `content:` photos and videos (`OpenActivity`, `ACTION_VIEW`). It shows
the one item in the viewer, in the other app's task, without asking for media access; back,
or swiping a video down, returns there. Favorite and trash show only if the item is in the
phone's library and Loupe may see it. No miniplayer.

## Settings
Saved on every change (`settings/`, SharedPreferences) and applied at once. Unknown stored
values read as the default.
- Look: opens the Appearance page. Colours: **Aurora** / Sand / Lagoon / Plum / Rose / Ink, each
  shown as a small page in its own colours. Light or dark: Light / Dark / **Black** / Match phone
  (light or dark, as the phone is).
- Photos: essential albums (see there), photo size (Small / **Medium** / Large) and double-tap zoom (1.5x / 2x / **2.5x** / 3x),
  both with a preview made of the newest photos; starting rotation (**Auto** / Portrait /
  Landscape).
- Videos: play automatically (**on**), start muted (**off**), loop (**on**). Start muted
  only picks how a viewer starts: muting by hand lasts from video to video. A video coming
  back from the miniplayer keeps its play and mute state. "Float over other apps" opens
  Android's page for that permission.
- App: photo access (re-requests, or opens app settings when access is already full),
  trash, version.

## Permissions
READ_MEDIA_IMAGES + READ_MEDIA_VIDEO (runtime). If only partial access
(READ_MEDIA_VISUAL_USER_SELECTED), show what's available plus an "Allow all" pill
that re-requests. If denied: centered message + pill that opens app settings.
Refresh on resume.
"Display over other apps" is optional: see "Floating over other apps".

## UI (design rules — all phases)
Every button is a fully rounded pill or circle, minimal text, no app bars, edge-to-edge with
correct insets. Screens have a plain background in the theme's colour. The viewer is always
black, whatever the theme; its pills are plain and nearly solid, light grey in a light theme and
dark grey in a dark one, with thin icons (`components/Plate.kt`), modelled on Samsung Gallery. The chosen
frame shape shows in reversed colours. Its sheets and menus use the theme's card colour.

Themes (`ui/theme/Color.kt`): each of the six colour sets has a light and a dark version, a
`Skin` with every colour a screen uses. Black is the dark version on a pure black background,
with cards and buttons one step darker. Default: Aurora + Black.

Font: Albert Sans (`ui/theme/Type.kt`), bundled in four weights, digits of one width. SIL Open
Font License, `docs/licenses/albert-sans-OFL.txt`.

Clear glass (`Modifier.frosted`, `ui/components/Frost.kt`), light in a light theme and dark in a
dark one, in the colours of the set (`Skin.glass`; not in the viewer, see above):
- Over scrolling content or media: 27dp blur of what is behind, then the set's `off` colour at
  66% (light) or its `card` colour at 74% (dark), 1.5dp white edge at 50% or 16%, soft shadow,
  `#0B0C0E` or white text and icons.
- In the miniplayer: white at 60%, no blur, because the video under it moves all the time.
- Selected tab or segment on glass: solid, the page's colour (light) or the `off` colour (dark). It has a faint dark edge (`Modifier.selectedOnGlass`), so
  that it shows when photos give the glass much the same colour.
- `GlassScreen` records its content once; glass outside the content redraws the part behind it,
  blurred once at a quarter of the size and shared by every pill. Glass inside the content gets no blur.

Where there is nothing to blur, buttons are flat: back in the theme's button colour, gear with
no fill, the one main action and the selected choice on a card in the theme's main colour.
Labels on thumbnails (length, heart, days left) are white text with a shadow, no pill. Content
fades into the background under the status bar once scrolled.

Sizes: buttons 44dp, gear, scrubber and miniplayer 48dp, main action 52dp, skip 52dp,
play 72dp, action pill 52dp. Titles: tab 32sp, album 26sp, settings pages 28sp.
Shared parts are in `ui/components`: `GlassScreen`, `TabTitle`, `AlbumTitle`, `BackButton`,
`PillButton`, `PrimaryButton`, `PillIconButton`, `PillLabel`, `Segments`, `RowGroup`, `IconRow`.

Visual reference: `docs/wireframes/` (static mockups of the first
version; this file is authoritative for look and behaviour). Nav bar behaviour reference:
`docs/reference/NAVBAR-ANIMATION.md` ("Classic" style only).

## Nav bar (Classic port)
Floating, centred, intrinsic-width pill over tab content; hidden on every other page and
while picking items. Loupe values (3 tabs: Pictures | Albums | Videos):
- slot = clamp((screenWidth − 106) / 3, 56, 88); width = slot*3 + 8; pad 4;
  height 58; corner radius = height/2. While the tab under it scrolls, the bar shrinks to 90%
  around its middle and springs back 150 ms after it stops (dampingRatio 0.75, stiffness 380);
  the back-to-top button keeps its 8dp gap above the bar.
- Clear glass (see "UI"). Bottom = navigation-bar inset + 12dp. No edge fade behind it.
- Back-to-top button: a 45 x 31dp pill, in the middle, 8dp above the bar. The bar stays where it is. The
  miniplayer and the date handle keep clear of it.
- Cells: text only, 15sp, same colour selected or not; one shared lens pill springs
  between tabs (dampingRatio 0.73, stiffness 420), stretches with velocity,
  grows on press.
- Long-press 220ms + drag = slide-to-select (selects on release); plain tap
  selects immediately; the current tab goes to the top. No haptics, no ripple, no tap scale.

## Motion
Snappy springs, shared via `ui/theme/Motion.kt`, so an interrupted move carries on
smoothly. Tabs slide 32dp the way the nav lens moves; albums grow out of the tapped cover.
A tapped photo or video grows from its tile to its place in the viewer while the grid darkens
(`ui/viewer/Opening.kt`). Its thumbnail stays on top until the viewer has its own picture there,
and the viewer uses the grid's list, so no black or spinner shows in between. Appearance slides in from the right over settings. Pills and
thumbnails spring down slightly while pressed (nav bar cells excepted).

Going back takes 320 ms on one curve for every part of a page (`Motion.goBack`), because Android's
back gesture moves through it by time. A photo or video flies from where it is, also when zoomed or
dragged down, to its tile in the grid, which has scrolled there if you swiped to another item; an
album flies to its cover (`ui/theme/FlyBack.kt`). Without a tile to go to, pages fade back into the
middle. Room for the system bars stays the same while the viewer hides them, so grids don't jump.

**Fit rule:** media is always fitted by its own aspect ratio (`ContentScale.Fit` in
Compose, the decoder's own shape for video) — never cropped or stretched. Applies
to the viewer and anywhere media is shown at non-thumbnail size. The one exception is a
locked frame, which is itself fitted and hides the rest of the video.

## Out of scope v1
Changing files in place, search, cloud sync, trimming.

## Roadmap
- **Phase 1:** DONE — project setup, permissions, MediaStore repository,
  Albums + Album grids, viewer placeholder route.
- **Phase 1.5:** DONE — three-tab structure — floating pill nav
  (Pictures | Albums | Videos), Pictures timeline (start tab), Videos tab,
  Albums tab, viewer route keyed by source (All | Videos | Album(id)).
- **Phase 1.5.1:** DONE — wireframe alignment: accent #7AA7FF, outline nav
  icons, headers with counts, album cards, duration pill with play icon.
- **Phase 2:** DONE — viewer — HorizontalPager over the SOURCE the viewer was
  opened from (All / Videos / Album(id)) + photo zoom (telephoto).
  Double-tap 1x<->2.5x at tap point, pinch 1x-6x, pan clamped; swiping disabled
  while zoomed; zoom resets when swiping away; single tap toggles controls.
- **Phase 3:** DONE — video in viewer — one ExoPlayer for the current page on
  TextureView (Compose transforms don't apply to SurfaceView), same zoom, zoom
  survives play/pause/seek, always loops, autoplay on page settle, auto-hiding
  pill controls (play/pause, scrubber+time, mute, rotation pill Auto ->
  Portrait -> Landscape, back to Auto when leaving viewer). Immersive mode when
  controls hidden.
- **nav-classic:** DONE — Classic floating nav bar port (see "Nav bar" above).
- **Phase 4:** DONE — viewer action bar — Share (ACTION_SEND with
  content URI + read grant, via chooser), Favorite (in-app only, Room
  `favorites(mediaId PK, addedAt, name, size, modifiedAt, folder)`, heart toggles instantly, Favorites album
  pinned first with newest-favorite cover), Trash
  (`MediaStore.createTrashRequest` system confirmation; on confirm remove from
  pager immediately — next item, or previous if last, back if empty — and drop
  from favorites; never permanent delete).
- **0.5:** DONE — polish, built-in video player with miniplayer, frosted look,
  settings.
- **0.6:** DONE — picking several items, trash screen, pinch to resize and date handle,
  opening from other apps; new look with themes, mixed-size grids, Recent album, details,
  save this frame, frame lock.
- **0.7:** DONE — crop and straighten for photos and videos, clean up,
  merging albums, text and QR codes in photos, video over other apps, resizable miniplayer.
- **0.8:** DONE — smoother going back, album opens from details, tab bar shrinks while scrolling,
  miniplayer only from its icon.
