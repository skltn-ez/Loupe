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
- One ExoPlayer instance attached to the current page only; other pages show thumbnail.
- Render with TextureView (Compose transforms don't apply to SurfaceView).
- Always loop (REPEAT_MODE_ONE), autoplay when page settles.
- Controls (pills, auto-hide 3s): play/pause, scrubber + time, mute, rotation.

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
for behaviour).

**Fit rule:** media is always fitted by its own aspect ratio (`ContentScale.Fit` in
Compose, player resize mode `FIT` for video) — never cropped or stretched. Applies
to the viewer (phases 2–3) and anywhere media is shown at non-thumbnail size.

## Out of scope v1
Editing, search, timeline, cloud sync, trimming, saving zoomed frames.

## Roadmap
- **Phase 1:** project setup, permissions, MediaStore repository, Albums + Album
  grids, viewer placeholder route.
- **Phase 1.5 (this phase):** three-tab structure — floating pill nav
  (Pictures | Albums | Videos), Pictures timeline (start tab), Videos tab,
  Albums tab, viewer route keyed by source (All | Videos | Album(id)).
- **Phase 2:** viewer — HorizontalPager over the SOURCE the viewer was opened
  from (All / Videos / Album(id)) + photo zoom (telephoto).
  Double-tap 1x<->2.5x at tap point, pinch 1x-6x, pan clamped; swiping disabled while
  zoomed; zoom resets when swiping away; single tap toggles controls.
- **Phase 3:** video in viewer — one ExoPlayer for the current page on TextureView
  (Compose transforms don't apply to SurfaceView), same zoom, zoom survives
  play/pause/seek, always loops, autoplay on page settle, auto-hiding pill controls
  (play/pause, scrubber+time, mute, rotation pill Auto -> Portrait -> Landscape, back
  to Auto when leaving viewer). Immersive mode when controls hidden.
- **Phase 4:** share (ACTION_SEND), in-app favorites (Room), delete via
  `MediaStore.createTrashRequest` (recoverable), polish.
