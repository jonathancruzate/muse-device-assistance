# DroidPod border + cursor: how it works, and the Device Assistance port

Research for Jonathan's order, 2026-12-24: "Find out how droidpod displays
the phone border and cursor when controlling a phone so we can add that to
device assistance and remove the activity pill."

Source read: HyunSeob/droidpod main at f4ad2f63164fd6d7e577d8ab4c93412dcf18564a
("Release DroidPod v0.14.0", 2026-12-24), file
`android-app/src/me/hyunseob/droidpod/AgentOverlay.java` (1,652 lines), plus
its callers in `PhoneAccessibilityService.java` and `RpcDispatcher.java`.
License: MIT, Copyright (c) 2026 HyunSeob. A port that copies substantial
code must carry that copyright and permission notice.

## The mechanism in one paragraph

It is not a system cursor, not `PointerIcon`, and not draw-over-apps. It is
one custom `View` (`AgentOverlay.OverlayView`) in a full-screen
`TYPE_ACCESSIBILITY_OVERLAY` window owned by DroidPod's accessibility
service, flagged `NOT_TOUCHABLE | NOT_FOCUSABLE | NOT_TOUCH_MODAL |
LAYOUT_IN_SCREEN | LAYOUT_NO_LIMITS`, `PixelFormat.TRANSLUCENT`, gravity
top-start, title `DroidPodOverlay`, no window animations,
`layoutInDisplayCutoutMode = ALWAYS` and `setFitInsetsTypes(0)` on API 30+,
so view coordinates equal physical screen coordinates including the bar and
cutout regions. Everything (border, label, cursor) is drawn by that one
view in `onDraw`, in screen coordinates, the same space `dispatchGesture`
uses. The view is `IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS`, so it
never appears in its own screen tree (also filtered by window title).

## The border ("edge glow")

- A blue line on the real display outline with an inward halo. Core line
  2.75 dp, halo 18 dp (22 dp inside the highlight). Colors: halo deep blue
  #1F6FEB, highlight #2E90FF, core #3888FF, highlight core #80C7FF.
- Per-corner radii come from `WindowInsets.getRoundedCorner(...)` on
  API 31+, falling back to the `rounded_corner_radius` dimen, then 16 dp.
- A brighter segment travels clockwise around the outline: one lap per
  3,200 ms, highlight length 15% of the perimeter, positioned by true arc
  length (straight runs plus radius times angle per corner), so it moves at
  even speed through corners with no seam.
- Rendering on API 33+ hardware canvas: an AGSL `RuntimeShader` using the
  signed distance to the rounded rectangle for the line and halo falloff,
  drawn only into four edge bands. Older releases, software canvases, and
  shader failures fall back to stacked strokes centred on the outline path
  (halo widths 18/10/5 dp at low alpha) with the highlight cut from the
  outline by `PathMeasure` in 10 slices.
- "Energy": while an action is in flight the glow lifts (core alpha
  0.46 to 0.55, halo 0.32 to 0.38, highlight up to 0.90), easing up in
  about 0.16 s and down in about 0.70 s. Fade in 180 ms, fade out 240 ms.
- Frame cadence: display rate while cursor, label, or a fade moves; about
  60 fps while only the highlight travels (every second vsync on 120 Hz).
  Frames stop when the overlay fades out and the view is removed.

## The cursor

- One arrow pointer, tip at the touch point, 20 dp, blue fill #2E86FF,
  white outline 1.75 dp round-joined, dark ink under-stroke for contrast on
  light content. Path is a symmetric arrowhead pointing up-left.
- Before an input, it glides from its resting place to the target and the
  caller waits for arrival: duration 50 ms + 0.16 ms per dp travelled,
  clamped 65 to 175 ms, snap without waiting under 12 dp, hard cap 200 ms
  added to any input, 60 ms handoff budget to the main thread (if missed,
  the glide is dropped and the press just places the cursor). First input
  of a session fades in 34/44 dp beside the target and hops in over 110 ms.
  Easing is cubic ease-out softened at the start. Fast/no-settle inputs use
  a non-blocking move instead, so no latency is added there.
- Press: compresses to 0.70 scale in 90 ms, holds for the real contact
  time (minimum visible hold 60 ms; node long-click 420 ms), springs back
  over 170 ms with ease-out-back overshoot, fill lightening while pressed.
  A radial click burst grows under the tip to 20 dp while held, then
  spreads to 34 dp and fades over 300 ms on release.
- Swipe/drag: follows the gesture path at constant speed (matching
  `dispatchGesture`), with a fading afterimage trail on fast drags
  (55 ms of travel, only above 1 dp/ms). Node scrolls with no finger path
  nudge 14 dp in the scroll direction and return.
- Idle: dims to 45% alpha after 700 ms still. Typing glides it into the
  field bounds and leaves it there if already inside.

## The status label, lifecycle, and guards

- A small dark pill drawn in the same overlay, "<agent> is controlling",
  32 dp tall, above the navigation inset. If an input lands near it, it
  slides up to sit 28 dp above the input; if that lift would exceed
  140 dp (a long swipe), it flips under the top inset instead. This label
  is part of the overlay, not a notification.
- Shown per action, not per session: `RpcDispatcher` starts it for an
  allowlist of screen actions (get_tree, screenshot, wait, click, type,
  clipboard, scroll, drag, pinch, key, global_action, open_app, open_url,
  notification_action, read_list, update) and ends it with the screen
  lease TTL (default idle hold 10 s) after the action. Minimum visible
  time 360 ms so quick calls register. `phone_release` fades it at once.
- Setting: `show_overlay`, on by default, a switch in the app.
- It hides immediately over protected apps and during pause/revoke, and it
  is blanked (`INVISIBLE` plus one vsync) around screenshot capture so the
  agent's own frames show the app, not the glow or cursor.

## Where Device Assistance already stands (v1.57.2)

- Same window type already: `TakeoverUi.FxView` rides a full-screen
  `TYPE_ACCESSIBILITY_OVERLAY` attached through
  `VoiceAccessibilityService.attachFxOverlay`, `NOT_TOUCHABLE |
  NOT_FOCUSABLE | LAYOUT_IN_SCREEN`, translucent. Missing versus DroidPod:
  `NOT_TOUCH_MODAL`, `LAYOUT_NO_LIMITS`, cutout-always, `setFitInsetsTypes(0)`,
  window title, and no-animations, so today the view may not cover the bar
  regions and a border would not sit on the physical edge.
- What it draws today: only transient effects after a successful input, a
  pink ring-plus-dot tap ripple (1,200 ms) and a swipe trail, hooked in
  `ScreenGestures` after dispatch. No persistent border, no cursor, no
  pre-input glide, no label. Session model: starts at first screen action,
  ends on `screen_stop`, stream end, or 180 s idle.
- The activity pill is the other surface: ongoing Live Update notification
  id 7413 ("Muse is driving this phone", channel `takeover_v2`, promoted,
  Now Bar). The message pill (id 7414, `pill_post`/`pill_clear`) is a
  separate proactive-message channel sharing the construction path.

## The port, concretely

1. Extend the existing overlay, do not add a second window: upgrade
   `attachFxOverlay` flags to the DroidPod set above, and grow `FxView`
   (or a sibling `AgentOverlay`-shaped class) to draw border, label, and
   cursor. Keep the pink tap ripple only if wanted; DroidPod's press burst
   replaces it.
2. Move the hooks earlier: `ScreenGestures.tap/swipe/findTap/typeText`
   currently notify after success. The cursor must glide before dispatch
   and wait (bounded, about 200 ms cap) for arrival, then press/drag in
   sync with the real contact, on both the accessibility lane and the
   Shizuku lane. `findTap` needs the hit point before the node action, not
   `lastFindTapPointPx` after it. Failure paths must not leave a pressed
   cursor or a stuck session: every visual step fails soft, exactly as
   `TakeoverUi` does today.
3. Session timing: keep DA's session (180 s idle, `screen_stop` ends it)
   or adopt DroidPod's per-action lease hold (about 10 s). DroidPod's reads
   better: the border means "control is held now", and it is gone seconds
   after the last action instead of lingering three minutes.
4. Screenshots: DA today replays the last point into the shot on purpose.
   DroidPod does the opposite and suppresses the overlay for capture. With
   a persistent border and cursor, suppression is the right call, or every
   frame Muse reads carries the glow and the pointer over the content.
5. Remove the activity pill: stop posting notification 7413 from
   `onAction`/`endSessionInternal`, cancel any live 7413 on upgrade/session
   end, and retire the takeover half of the promotion machinery. Open
   question for Jonathan: the message pill (7414) shares that machinery.
   Keeping it keeps `pill_post` as a proactive channel and keeps the
   Live Update code alive for messages only; removing both deletes the
   whole notification surface, the promoted-permission request in
   `MainActivity`, and the `local-phone-pill` skill's reason to exist.
6. Label text: DroidPod's in-overlay "<agent> is controlling" is the
   natural replacement for the pill's plain-words line. In DA that is
   "Muse is controlling", drawn in the overlay, dodging inputs the same
   way. It can also carry the action line ("Muse is tapping in Kindle")
   that the pill shows today, which DroidPod does not do.
7. Attribution and gates: MIT notice in the ported file header and the
   version doc. Gate suite gains pure-logic pins (glide duration, arc
   length, highlight window, label dodge) in the existing style; build,
   self_update install, and a live visual check on the Fold 8 (border on
   the physical edge in both fold states, cursor glide then tap, swipe
   follow, screenshot clean, pill gone) before it counts as done.
