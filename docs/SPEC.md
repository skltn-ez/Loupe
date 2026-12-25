# Loupe — personal Android gallery (spec)

Goal: a minimal gallery where videos zoom exactly like photos (double-tap + pinch + pan, even while playing).
Audience: Sira only, sideloaded. Built by Devin; Claude writes the prompts.

Product reason to exist: VIDEOS zoom exactly like photos — double-tap zoom, pinch zoom,
pan, while still playing. Dark, minimal, modern; every button is a pill.
Target device: Samsung A24 (sideloaded release build, `applicationId` `com.sira.loupe`).

## Stack
Kotlin, Jetpack Compose (Material 3), single activity, Navigation Compose, ViewModel +
StateFlow, coroutines, Coil 3 (incl. video frame thumbnails via `coil-video`), Room
(set up in phase 1; favorites land in phase 4), Media3 ExoPlayer (phase 3),
saket/telephoto zoomable (phase 2). No Hilt — manual DI. minSdk 33, compile/targetSdk
latest stable. All versions pinned in `gradle/libs.versions.toml`; agents must not
upgrade them.

Package layout (`com.sira.loupe`):
- `data/` — `MediaRepository` interface + MediaStore impl, models, pure grouping/sorting/formatting
- `ui/albums`, `ui/album`, `ui/viewer` (stub until phase 2), `ui/theme`, `ui/components`

## Screens
Three tabs behind a floating pill nav (Pictures | Albums | Videos), plus Album grid
Settings and Viewer:
1. **Pictures** (start tab) — all images + videos as a timeline grouped by local day.
2. **Albums** — grid of albums from MediaStore (images + videos grouped by bucket):
   cover, name, count. "Favorites" pinned first.
3. **Videos** — videos only, same timeline layout as Pictures.
4. Album — thumbnail grid, 3 per row unless settings say otherwise, newest first; videos show a duration pill.
5. Viewer — pager over the media source it was opened from.
6. Settings — opened by the gear pill on each tab. See "Settings".
7. Trash — opened from settings. See "Trash".

## Media model
`id`, `contentUri`, `isVideo`, `dateTaken` (nullable; fallback `dateAdded`),
`durationMs`, `width`, `height`, `bucketId`, `bucketName` (nullable).
Images and videos are queried together. Grouping/sorting/formatting are pure,
unit-testable functions. Album grid cover = newest item. Queries off the main
thread; reload on app resume.

## Zoom (core) — identical for photos and videos
- Double-tap: 1x <-> 2.5x (2x or 3x in settings) centred on tap point, animated. Pinch: 1x–6x
  (further if full resolution needs it). 1x is the fitted picture, whatever its size. Drag pans when
  zoomed, clamped to edges.
- Zoomed (>1x): pager swipe disabled. At 1x: swipe to next/previous item.
- Swiping away resets that item's zoom. Single tap toggles controls.
- Video: zooming never pauses playback; play/pause/seek/loop never reset zoom.

## Video
- One ExoPlayer instance for the whole app (`ui/player`), attached to the current viewer
  page or the miniplayer; other pages show thumbnail.
- Render with TextureView (Compose transforms don't apply to SurfaceView).
- Loops and autoplays when the page settles, sound on; each can be changed in settings.
  With looping off, play at the end starts over.
- Controls (pills, auto-hide 3s): play/pause, back/forward 10s, scrubber + time, mute,
  rotation, speed (1x -> 1.5x -> 2x -> 0.5x), miniplayer.
- Hold anywhere on a playing video: 2x until released, zoomed or not. Skipping uses
  buttons, not double-tap, because double-tap always zooms.
- Size the picture from the decoder, not MediaStore, which can report portrait videos
  with width and height swapped.
- The screen stays on while a video plays.

## Miniplayer
- Opened by its pill or by swiping an unzoomed video down; returns to the previous
  screen while the video plays on, uninterrupted, in a floating 208dp (long edge) window
  above all screens.
- Drag to move (settles on the nearest side), tap to return to the viewer, play/pause and
  close buttons, progress line.
- Keeps playing while browsing and viewing photos; opening another video replaces it.
- In-app only: playback pauses when Loupe goes to the background.

## Orientation pill (photos + videos)
Cycles Auto -> Portrait lock -> Landscape lock. Lasts while viewer is open; each viewer
starts at the rotation picked in settings (Auto by default).

## Actions (pill buttons in viewer)
- Share: ACTION_SEND with content URI.
- Favorite: in-app only (Room), heart toggle.
- Delete: MediaStore.createTrashRequest (system confirm, recoverable 30 days), then
  remove from pager.

## Picking several items
- Long-press a thumbnail in any grid to pick it; keep the finger down and drag to pick
  everything in between, dragging back lets go again. Holding near the top or bottom
  scrolls on. Then taps pick and unpick.
- The header shows the count and a close pill, the nav bar makes way for the action group:
  share (up to 500, `ACTION_SEND_MULTIPLE`), favorite (removes the heart if all have one),
  trash (one system confirmation, up to 2000).
- Back or close ends it; so does favoriting or trashing. Sharing keeps the picks.
- The logic is in `ui/selection` and knows nothing about the grid's layout.

## Trash
Everything Android still has in its trash, last trashed first, with the days left on each
thumbnail. Tap (or long-press and drag) to pick, then "Restore": the system confirms and
the items go back where they were. Loupe never deletes for good. Hearts are dropped when
an item is trashed and do not come back.

## Moving through a grid
- Pinch a grid to change photos per row (saved, same as the setting). The pinched row stays
  in place.
- A handle on the right edge shows while scrolling, in grids at least 3 screens long.
  Dragging it moves through the whole grid, naming the month and marking where each year
  starts.

## Opening from other apps
Loupe is offered for `content:` photos and videos (`OpenActivity`, `ACTION_VIEW`). It shows
the one item in the viewer, in the other app's task, without asking for media access; back,
or swiping a video down, returns there. Favorite and trash show only if the item is in the
phone's library and Loupe may see it. No miniplayer.

## Settings
Saved on every change (`settings/`, SharedPreferences) and applied at once. Unknown stored
values read as the default.
- Look: accent (blue `#7AA7FF` / green `#8FD3B6` / orange `#F2B880`), photos per row
  (2 / **3** / 4 / 5).
- Viewer: double-tap zoom (2x / **2.5x** / 3x), starting rotation (**Auto** / Portrait /
  Landscape).
- Videos: play automatically (**on**), start muted (**off**), loop (**on**). Start muted
  only picks how a viewer starts: muting by hand lasts from video to video. A video coming
  back from the miniplayer keeps its play and mute state.
- App: photo access (re-requests, or opens app settings when access is already full),
  trash, version.

## Permissions
READ_MEDIA_IMAGES + READ_MEDIA_VIDEO (runtime). If only partial access
(READ_MEDIA_VISUAL_USER_SELECTED), show what's available plus an "Allow all" pill
that re-requests. If denied: centered message + pill that opens app settings.
Refresh on resume.

## UI (design rules — all phases)
DARK ONLY. Every button is a fully rounded pill of frosted glass, minimal text, no app
bars, edge-to-edge with correct insets. Screens and the viewer sit on a blurred, dimmed
copy of a photo (the newest one; in the viewer, the current one) over `#0E0E0E`. The
copy is blurred once, at 64px, never live: each pill draws it again.

Frosted glass (`Modifier.frosted`, `ui/components/Frost.kt`):
- Over scrolling content or media: 20dp blur of what is behind, saturation 1.8, brightness
  0.68, `#181A20` at 44%, white sheen 16% -> 6%, 1dp white edge at 13-16%.
- On the already blurred backdrop (day headers, settings cards): white at 12%, no blur.
- On thumbnails and in the miniplayer: `#181A20` at 56%, no blur, so scrolling stays cheap.
- Selected tab: accent at 20%. Selected setting and the one main action on a screen: solid
  accent, `#0E0E0E` text.
- `FrostedScreen` records its content once; pills outside the content redraw the part
  behind them. A pill inside the content must not blur it.

Sizes: buttons 44dp, title 44dp, header counts and day headers 32dp, thumbnail labels 22dp,
viewer action group 52dp. The header (title, count, gear or back) floats over the content.
Shared parts are in `ui/components`: `FrostedScreen`, `ScreenHeader`, `PillButton`,
`PillIconButton`, `PillLabel`.

Visual reference: `docs/wireframes/` (static mockups; this file is authoritative
for behaviour). Nav bar behaviour reference:
`docs/reference/NAVBAR-ANIMATION.md` ("Classic" style only).

## Nav bar (Classic port)
Floating, centred, intrinsic-width pill over tab content; hidden on Album grid and
Viewer. Loupe values (3 tabs: Pictures | Albums | Videos):
- slot = clamp((screenWidth − 42) / 3, 52, 78); width = slot*3 + 10; pad 5;
  height 64 normal / 50 compact; corner radius = height/2.
- Frosted glass (see "UI"), two stacked shadows (black 0.45 blur 30 y12; black 0.30
  blur 4 y1).
- Bottom = navigation-bar inset + 12dp. Edge fade behind bar: #0E0E0E vertical
  gradient, height 104dp + inset, alphas [0.82,0.62,0.38,0.17,0.05,0] at stops
  [0,0.2,0.42,0.64,0.84,1].
- Cells: outline icon 21dp (22 compact) over 10.5sp label; tint lerps
  #C9CED6 -> accent by lens proximity; one shared lens pill springs
  between tabs (dampingRatio 0.73, stiffness 420), stretches with velocity,
  grows on press.
- Long-press 220ms + drag = slide-to-select (selects on release); plain tap
  selects immediately. No haptics, no ripple, no tap scale.
- Compact on scroll: delta > 4 down / < -4 up, near-top always full; spring
  (dampingRatio 0.9, stiffness 600) fold (height, slot x0.8, labels fade).

## Motion
Snappy springs, shared via `ui/theme/Motion.kt`, so an interrupted move carries on
smoothly. Tabs slide 32dp the way the nav lens moves; the viewer and albums grow out of the
tapped thumbnail or cover and shrink back into it (the viewer returns to the middle if you
swiped to another item). Pills and thumbnails spring down slightly while pressed (nav bar
cells excepted).

**Fit rule:** media is always fitted by its own aspect ratio (`ContentScale.Fit` in
Compose, player resize mode `FIT` for video) — never cropped or stretched. Applies
to the viewer (phases 2–3) and anywhere media is shown at non-thumbnail size.

## Out of scope v1
Editing, search, timeline, cloud sync, trimming, saving zoomed frames.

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
  `favorites(mediaId PK, addedAt)`, heart toggles instantly, Favorites album
  pinned first with newest-favorite cover and pruned stale ids), Trash
  (`MediaStore.createTrashRequest` system confirmation; on confirm remove from
  pager immediately — next item, or previous if last, back if empty — and drop
  from favorites; never permanent delete).
- **0.5:** DONE — polish, built-in video player with miniplayer, frosted look,
  settings.
- **0.6 (this phase):** picking several items, trash screen, pinch to resize and date handle,
  opening from other apps.
