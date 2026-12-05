# Census ground-truth inventory — 2026-12-05 (v1.48.0 evidence)

Empirical inventory on the Fold8 (phone-6e38847f, SM-F971U1), taken
2026-12-05 ~11:30 AM EST over the VM ADB lane (tailnet forwarder to
the HA-reported wireless endpoint 192.168.1.192:34179), while desired
= home (seq 280), observed Home / in_sync. Method: `dumpsys
notification --noredact`, `settings list global`, provider probes.

## 1. What the Routines app posts (pkg com.samsung.android.app.routines)

Two notification channels:

- `routine_channel_id_customized` — the custom notifications:
  id=1000 group summary, and **id=4, title "Device Status" — the
  dump itself** (transient, posts when the "Device status full"
  routine fires and on its own cadence while the phone is active).
- `routine_channel_id` — one **ongoing** notification **per running
  routine**, plus id=100 GROUP_SUMMARY ("Streaming video being
  played and 4 others running" = 5 total, exactly the census count).

Active per-routine notifications at inventory time (all
ONGOING_EVENT, channel routine_channel_id):

| id | title | text |
|----|-------|------|
| 147 | Switch Home mode running | "Until you stop it\nKeep your phone unlocked and 14 others" |
| 142 | Switch Sleep mode running | "Until you stop it\nTurn on mode: Sleep" |
| 113 | Streaming video being played running | "Dolby Atmos: On: Movie" |
| 117 | Bright video brightness running | "Video brightness: Bright" |
| 123 | Performance profile running | "Performance profile: Standard" |

Findings:

- **The running census is complete and untruncated**: 5 individual
  notifications = the group summary's "and 4 others" count. Title
  minus the trailing " running" is the routine name, exactly the
  vocabulary the dump's field 2 uses.
- **The "Turn on mode: X" text is NOT reliable**: it appears in
  Switch Sleep's text (few actions) but Switch Home's text buries
  its mode action inside "Keep your phone unlocked and 14 others".
  The TITLE ("Switch Home mode running") is the reliable switch
  signal, never the text.
- **Switch routines run concurrently across mode changes**: Switch
  Sleep's notification (posted 06:23:50 AM) persisted through Home
  (07:34), Morning, None, and Home (11:00) — a census of switches
  does NOT by itself say which Mode is active. Latest-posted-switch
  inference also fails: at 10:57 AM the active mode was Morning,
  whose "Turn on Wake-up time" routine is momentary and posts NO
  ongoing notification (none was in the shade), so the census alone
  would have guessed Sleep or Home — wrong.
- The dump's field 2 at the same moment read "Streaming video being
  played, Bright video brightness, or 4 others" (the truncated
  rendering that caused the v1.47 class of bugs).

## 2. The current Mode IS exposed — in Settings.Global

`settings list global` carries the system's own mode state:

```
mode_display_name=Home
mode_enabled=1
mode_id=7441404717713344617
mode_capability=1
mode_ringer=1, mode_ringer_time=60, mode_ringer_time_on=0
theater_mode_on=0
```

`mode_display_name` is the current Samsung Mode name (the same
scalar the dump's field 1 reports), `mode_enabled` distinguishes
"a mode is on" from none. Settings.Global is readable by ordinary
apps with no permission — this is a public read surface, not a
Samsung-private one. It is independent of any routine: **the
drifted-latch case is fully detectable** — mode_display_name names
the active Mode while the census shows whether its switch routine
is running; active-mode-without-switch = drifted latch, exactly the
Reconciler's definition, now with an untruncated running list.

## 3. The closed doors stay closed (re-checked)

- `content://…routines.modeinfoprovider/mode_info` via shell:
  SecurityException — requires
  `com.samsung.android.app.routines.permission.READ_MODE_INFO`
  (signatureOrSystem), even for shell uid 2000.
- `routineinfoprovider/routine_info`: same, READ_ROUTINE_INFO.
- No mode/routine binder service in `service list`.
- The app's own Probe.java RoutineInfoProvider attempt remains
  SecurityException on this build (Routines 5.1.x), as documented.

## 4. Design decision (v1.48.0)

Ground truth = **census-primary, two public surfaces, no routine
fired**:

- **Mode** ← Settings.Global `mode_display_name`/`mode_enabled`,
  re-read on every census rebuild and every 60 s bridge cycle
  (a post-fire cycle re-read is fresh truth for the v1.47 verify
  gate).
- **Running list** ← the per-routine ongoing notifications on
  `routine_channel_id` (non-summary), rebuilt from
  `getActiveNotifications()` on listener connect and on every
  Routines notification posted/removed. Complete by construction —
  the truncation class of bugs disappears.
- **Dump = fallback + shadow only**: DumpParser still parses the
  Device Status notification when it lands; its (mode, running) is
  stored separately and shadow-compared against the census (mode
  disagreements logged GT_SHADOW and reported). The dump becomes
  primary ONLY when the census is unavailable (listener not
  connected / never swept). **Nothing fires `status_full` to
  refresh ground truth in the new path** — and in fact nothing in
  the app ever fired it autonomously; it was the human/server
  refresh ritual around the old design.
- Store ground-truth keys (K_GT_*) keep their meaning; new keys
  carry the source (`gt_source` = census|dump), the census and dump
  snapshots, and the last shadow comparison. Reports carry
  `observed.source` and `observed.shadow`.

**status_full is fully retired as a ground-truth mechanism.** The
on-device "Device status full" Samsung routine is Jonathan's to
delete; the app no longer needs it fired for mode truth (the
routine_fire registry key stays for compatibility until he deletes
the routine).
