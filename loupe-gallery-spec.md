# Loupe — personal Android gallery (spec v1)

Goal: a minimal gallery where videos zoom exactly like photos (double-tap + pinch + pan, even while playing).
Audience: Sira only, sideloaded. Built by Devin; Claude writes the prompts.

## Stack
Kotlin, Jetpack Compose (Material 3), single activity, Navigation Compose, ViewModel + StateFlow, coroutines,
Media3 ExoPlayer, Coil 3, saket/telephoto (zoom), Room (favorites). minSdk 33, compile/target = latest stable.

## Screens
1. Albums — grid of albums from MediaStore (images + videos grouped by bucket): cover, name, count. "Favorites" pinned first.
2. Album — 3-column thumbnail grid, newest first; videos show a duration pill.
3. Viewer — HorizontalPager over the album's items.

## Zoom (core) — identical for photos and videos
- Double-tap: 1x <-> 2.5x centred on tap point, animated. Pinch: 1x–6x. Drag pans when zoomed, clamped to edges.
- Zoomed (>1x): pager swipe disabled. At 1x: swipe to next/previous item.
- Swiping away resets that item's zoom. Single tap toggles controls.
- Video: zooming never pauses playback; play/pause/seek/loop never reset zoom.

## Video
- One ExoPlayer instance attached to the current page only; other pages show thumbnail.
- Render with TextureView (Compose transforms don't apply to SurfaceView).
- Always loop (REPEAT_MODE_ONE), autoplay when page settles.
- Controls (pills, auto-hide 3s): play/pause, scrubber + time, mute, rotation.

## Orientation pill (photos + videos)
Cycles Auto -> Portrait lock -> Landscape lock. Lasts while viewer is open; back to Auto on exit.

## Actions (pill buttons in viewer)
- Share: ACTION_SEND with content URI.
- Favorite: in-app only (Room), heart toggle.
- Delete: MediaStore.createTrashRequest (system confirm, recoverable 30 days), then remove from pager.

## Permissions
READ_MEDIA_IMAGES + READ_MEDIA_VIDEO; if only partial access (READ_MEDIA_VISUAL_USER_SELECTED), show an "Allow all" pill. Refresh on resume.

## UI
Dark only. Viewer true black; grids #0E0E0E. Every button fully rounded (pill), translucent dark pills over media.
Edge-to-edge; system bars hidden in viewer when controls are hidden. One accent colour, no clutter.

## Out of scope v1
Editing, search, timeline, cloud sync, trimming, saving zoomed frames.

## Build phases (one Devin session/PR each)
1. Project setup, permissions, Albums + Album grid, SPEC.md in repo.
2. Photo viewer: pager + zoom.
3. Video in viewer: ExoPlayer + same zoom + controls + loop + orientation pill.
4. Actions (share / favorite / delete) + polish.
