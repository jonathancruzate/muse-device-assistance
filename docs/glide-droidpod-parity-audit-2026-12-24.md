# Cursor glide DroidPod parity audit, 2026-12-24

Jonathan's order Dec 24, 2026 3:52 AM ET: "Do it how droidpod does it",
replying to the glide visibility caveat from the v1.58.0 cursor live test.
Audit compared DA AgentOverlay.java plus TakeoverUi/ScreenGestures hooks
against DroidPod AgentOverlay.java, PhoneAccessibilityService aim paths, and
RpcDispatcher overlay start, at HyunSeob/droidpod commit
f4ad2f63164fd6d7e577d8ab4c93412dcf18564a (v0.14.0). MIT attribution in the
DA file header is unchanged.

## Verdict

No glide deviation found. DA already does it how DroidPod does it, parameter
for parameter and line for line in cursorGlide, samplePosition, drawCursor,
and onDraw cadence. No code change, no version bump: v1.58.0/code90 stands.

The weak capture in the live test is explained, and it is DroidPod-faithful
behavior: Jonathan unfolded the phone between tap 1 (900,95) and tap 2
(150,880). onSizeChanged calls clearCursor() in both implementations, so
tap 2 was a first glide: the 110 ms hop in from 34dp/44dp beside the target,
which is exactly the "enters from above the target in the last 100 ms"
the frames showed. There was no resting cursor at 900,95 to glide from,
because the resize had cleared it, same as DroidPod on the Duo.

## Deviation table

| Parameter | DroidPod | DA v1.58.0 | Match |
|---|---|---|---|
| Snap threshold | GLIDE_SNAP_DP 12, snap no wait | same | yes |
| Duration formula | round(50 + 0.16 * distDp) | same | yes |
| Duration clamp | 65..175 ms | same | yes |
| First glide | 110 ms, offset 34dp/44dp toward room | same | yes |
| Hard cap | GLIDE_CAP_MS 200 | same | yes |
| Handoff budget | 60 ms, drop glide if main busy | same | yes |
| Easing | glideEase = easeOutCubic * smooth(t/0.2) | same | yes |
| Idle dim | 0.45 alpha after 700 ms still, tau 0.05 up / 0.14 down, dim target 1 while gliding | same | yes |
| Cursor fade-in | CURSOR_FADE_MS 140, master fade 180 ms | same | yes |
| Cursor size | 20dp arrow, tip at touch point | same | yes |
| Press | down 90 ms, min hold 60 ms, up 170 ms, scale 0.70, overshoot 1.6 | same | yes |
| Burst | grow 180 ms, out 300 ms, 20dp hold, 34dp max, alpha 0.62 | same | yes |
| Drag trail | 55 ms, min 1.0 dp/ms | same | yes |
| Frame cadence | display rate while cursor/label/fade moves, about 60 fps highlight-only | same | yes |
| Glide before dispatch, caller waits | aimCursor glideTo blocks, then press, then dispatch | beginInputAndGlide blocks, onTapDown press, then dispatch, both lanes | yes |
| Resize clears cursor | onSizeChanged clearCursor | same | yes |
| Palette | DroidPod blues | Muse blue #0082FB family | deviation, Jonathan's Dec 24 order |
| Label text | "<agent> is controlling" | "Muse is tapping/swiping in <app>" | deviation, by design |
| Node-scroll nudge | 14dp nudge for scroll actions | absent, DA has no node-scroll verb | n/a, not glide |
| Settle modes | fast/none settle uses non-blocking moveTo | DA always waits (normal settle) | DA glides more, never less |
| Overlay start | RpcDispatcher posts onActionStart, glideTo returns 0 if not yet shown | start and glide in one main-thread post, attach guaranteed before glide | DA never drops for unshown overlay |
| Session hold | lease TTL, 10 s default | 180 s idle session | cursor persists longer in DA |

Gate pins already cover the glide constants and duration curve
(tools/ShellAllowlistTest.java v1.58 section, 703 PASS at ship).

## Proof still owed

A clean mid-screen glide capture was not taken on Dec 24 night: Jonathan
was going to bed, phone screen on with video playing in Before bed mode,
so no driving. Morning test, exact: lease device:fold8, harmless surface,
tap near one corner, wait 1 s (cursor resting, undimmed enough), tap the
opposite corner without folding/unfolding between taps, screenrecord at
native rate, extract at 60 fps, confirm cursor at intermediate positions
along the diagonal (expect about 66% of travel by 50 ms and 93% by 100 ms
under glideEase, full travel 175 ms at that distance). Then screen_stop,
restore foreground and screen_off_timeout, release lease.

Until that capture lands, glide parity rests on the source audit above,
which is exact, plus press and drag frame proof from the Dec 24 test.
