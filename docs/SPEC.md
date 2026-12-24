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
and Viewer:
1. **Pictures** (start tab) — all images + videos as a timeline grouped by local day.
2. **Albums** — grid of albums from MediaStore (images + videos grouped by bucket):
   cover, name, count. "Favorites" pinned first.
3. **Videos** — videos only, same timeline layout as Pictures.
4. Album — 3-column thumbnail grid, newest first; videos show a duration pill.
5. Viewer — pager over the media source it was opened from.

## Media model
`id`, `contentUri`, `isVideo`, `dateTaken` (nullable; fallback `dateAdded`),
`durationMs`, `width`, `height`, `bucketId`, `bucketName` (nullable).
Images and videos are queried together. Grouping/sorting/formatting are pure,
unit-testable functions. Album grid cover = newest item. Queries off the main
thread; reload on app resume.

## Zoom (core) — identical for photos and videos
- Double-tap: 1x <-> 2.5x centred on tap point, animated. Pinch: 1x–6x. Drag pans when
  zoomed, clamped to edges.
- Zoomed (>1x): pager swipe disabled. At 1x: swipe to next/previous item.
- Swiping away resets that item's zoom. Single tap toggles controls.
- Video: zooming never pauses playback; play/pause/seek/loop never reset zoom.

## Video
- One ExoPlayer instance for the whole app (`ui/player`), attached to the current viewer
  page or the miniplayer; other pages show thumbnail.
- Render with TextureView (Compose transforms don't apply to SurfaceView).
- Always loop (REPEAT_MODE_ONE), autoplay when page settles.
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
Cycles Auto -> Portrait lock -> Landscape lock. Lasts while viewer is open; back to
Auto on exit.

## Actions (pill buttons in viewer)
- Share: ACTION_SEND with content URI.
- Favorite: in-app only (Room), heart toggle.
- Delete: MediaStore.createTrashRequest (system confirm, recoverable 30 days), then
  remove from pager.

## Permissions
READ_MEDIA_IMAGES + READ_MEDIA_VIDEO (runtime). If only partial access
(READ_MEDIA_VISUAL_USER_SELECTED), show what's available plus an "Allow all" pill
that re-requests. If denied: centered message + pill that opens app settings.
Refresh on resume.

## UI (design rules — all phases)
DARK ONLY. Grids `#0E0E0E`, viewer pure black. All buttons fully rounded pills; over
media they are translucent black (~50%) with white icons. One calm accent colour,
minimal text, no heavy app bars, edge-to-edge with correct insets. Shared
`PillButton`, `PillIconButton`, `PillLabel` in `ui/components`.

Visual reference: `docs/wireframes/` (static mockups; this file is authoritative
for behaviour). Nav bar behaviour reference:
`docs/reference/NAVBAR-ANIMATION.md` ("Classic" style only).

## Nav bar (Classic port)
Floating, centred, intrinsic-width pill over tab content; hidden on Album grid and
Viewer. Loupe values (3 tabs: Pictures | Albums | Videos):
- slot = clamp((screenWidth − 42) / 3, 52, 78); width = slot*3 + 10; pad 5;
  height 64 normal / 50 compact; corner radius = height/2.
- Background #1C1C1C @ 0.85 (no backdrop blur — dark-only simplification), 1dp
  border white @ 0.09, two stacked shadows (black 0.45 blur 30 y12; black 0.30
  blur 4 y1).
- Bottom = navigation-bar inset + 12dp. Edge fade behind bar: #0E0E0E vertical
  gradient, height 104dp + inset, alphas [0.82,0.62,0.38,0.17,0.05,0] at stops
  [0,0.2,0.42,0.64,0.84,1].
- Cells: outline icon 21dp (22 compact) over 10.5sp label; tint lerps
  #9CA3AF -> accent #7AA7FF by lens proximity; one shared lens pill springs
  between tabs (dampingRatio 0.8, stiffness 700), stretches with velocity,
  grows on press.
- Long-press 220ms + drag = slide-to-select (selects on release); plain tap
  selects immediately. No haptics, no ripple, no tap scale.
- Compact on scroll: delta > 4 down / < -4 up, near-top always full; 200ms
  ease-in-out-cubic fold (height, slot x0.8, labels fade).

## Motion
Quick and quiet, shared via `ui/theme/Motion.kt`: enter 200ms, exit 140ms. Tabs
cross-fade, albums slide in slightly, the viewer grows out of the grid. Pills and
thumbnails spring down slightly while pressed (nav bar cells excepted).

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
- **Phase 4 (this phase):** viewer action bar — Share (ACTION_SEND with
  content URI + read grant, via chooser), Favorite (in-app only, Room
  `favorites(mediaId PK, addedAt)`, heart toggles instantly, Favorites album
  pinned first with newest-favorite cover and pruned stale ids), Trash
  (`MediaStore.createTrashRequest` system confirmation; on confirm remove from
  pager immediately — next item, or previous if last, back if empty — and drop
  from favorites; never permanent delete).
