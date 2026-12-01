# The `watch` namespace, v1 (2026-11-18)

Wave 2, piece 2 of the Device Assistance capabilities build-out.
Design source: `wave2-scoping-2026-11-09.md` section 2.
Spike evidence: `wave2-watch-spike-2026-11-18.md`.
Implementation: `<workspace>/phone-toolkit/watch_plugin.py`
(allowlisted subcommands, JSON on stdout, summaries only, no raw
sensor series).

## Transport decision: server-side Health Connect

The namespace is served server-side from Health Connect, full stop.
It is not a Device Assistance phone-host plugin and it does not talk
to the watch, because the transports the scoping doc weighed no
longer exist or never applied:

- Scoping Option A (extend the hand-built watch app with a plugin
  poller on the muse-watch Worker) died with the retirement of
  2026-11-09. The hand-built Muse for Wear OS app was replaced by
  Meta's official Muse for Wear OS app, verified standalone by
  the user that night, and the muse-watch Worker, its KV namespace,
  and the muse-watch-poll hook were deleted. Reviving any of that
  to host a command queue would rebuild a retired stack to fetch
  data Health Connect already delivers.
- Scoping Option B (Wear Data Layer plus a phone companion) was
  already rejected in the scoping doc, and there is no custom
  watch app left for it to pair with.
- Scoping Option C (BLE direct) was already rejected: no supported
  API.
- The official Muse for Wear OS app exposes no API to Muse at
  all: no plugin surface, no notification posting, no find, no
  status read. It is a chat surface, not a device surface.

What remains, and what works today: the watch and phone sync sleep
and health data into Health Connect, and Muse reads it through the
Health Connect connector (`health-cli`, provider `healthconnect`).
That is the transport. Its limits are sync cadence (morning-after,
not live) and field availability, both measured in the spike.

## Verb table

| Verb | CLI | Returns | Status |
|---|---|---|---|
| `watch_status` | `watch_plugin.py status` | Health Connect record counts and latest sync per category, sleep freshness in hours, last completed night's merged sleep summary | Live, read-only. Reduced from the scoping payload: battery, charging, connectivity, and app version are not available from Health Connect and are not faked. |
| `watch_sleep_get` | `watch_plugin.py sleep_get [--date YYYY-MM-DD]` | For one night (default: last night): merged onset, wake, wall-clock duration, stage sums (deep, REM, core, awake seconds), session count, merged block count, worn proxy flag, trust flag | Live, read-only. Night window: 17:00 on the date to 12:00 the next day. |
| `watch_health_summary` | `watch_plugin.py health_summary` | Latest complete day: resting HR average, HR average and max, steps | Live, read-only. No daily HR minimum and no SpO2: neither is observed in this Health Connect data. |
| `watch_notify` | `watch_plugin.py notify <text>` | Typed `NOT_SUPPORTED` result | Not available. See the gate below. Nothing is sent or queued. |
| `watch_find` | `watch_plugin.py find` | Typed `NOT_SUPPORTED` result | Not available. See the gate below. Nothing is sent or queued. |

Deliberately out of v1, unchanged from the scoping doc: any
settings write, alarm setting, reply composition, and raw health
export.

## The worn flag is a proxy, stated plainly

`worn: true` means at least one session in the merged main block
carries sleep-stage detail. It does not come from a hardware worn
sensor, and Health Connect exposes none. It can be wrong in both
directions: a phone sleep app running in bed could produce stage
detail with the watch unworn, and the night of 2026-11-13 produced
a full 420 minute session with no stage detail at all (proxy false
on a real sleep night). The bedtime goal should treat the flag as
one piece of evidence about a night, never as a discard rule on its
own, which is a narrowing of the scoping doc's section 2.4 step 2
assumption that the flag would make the discard call possible.

## Stage sums double-count, stated plainly

Health Connect holds overlapping sessions from more than one source
for the same night. Stage seconds are summed across the merged
sessions, so they can exceed the merged wall-clock duration (core
alone summed to 19,780 seconds inside a 17,408 second span on
2026-11-15). Onset, wake, and duration are computed from the merged
span and do not double-count. Consumers should use stage sums for
shape (deep and REM present, rough proportions), not as a partition
of the night.

## The notify and find gate: the user decides

`watch_notify` and `watch_find` have no transport under the
official Muse watch app. Shipping them requires one of:

1. Revive a custom watch app (a new build alongside or instead of
   the official app) with its own network lane, reversing the
   2026-11-09 retirement decision, or
2. Accept the read-only v1 namespace (status, sleep, health) as
   the whole `watch` surface.

That is the user's call, not this plugin's. Until he makes it, both
verbs return a typed `NOT_SUPPORTED` result explaining exactly
this, and no code path pretends to queue or deliver anything.

## What it feeds: the bedtime goal dual-log

Per scoping section 2.4 step 1, candidate actuals are dual-logged
into the bedtime-prediction goal's `actuals.jsonl`
(`<workspace>/goals/predict-my-bedtime-automate-sleep-mode/hidden_files/actuals.jsonl`)
with source `watch-hc-candidate`, alongside the existing actuals.
Prediction scoring and the predictor were not changed.

First dual-log, run 2026-11-18 for the seven nights 2026-11-11
through 2026-11-17 (all seven merged to a trustworthy block of at
least 60 minutes; no night was skipped, and no date already had a
`watch-hc-candidate` line):

| Night | Candidate onset | Wake | Duration | Sessions merged | Worn proxy |
|---|---|---|---|---|---|
| 2026-11-11 | 2026-11-12 04:32:00 -05:00 | 09:41:00 | 309.0 min | 2 | true |
| 2026-11-12 | 2026-11-13 05:31:12 -05:00 | 08:46:36 | 195.4 min | 2 | true |
| 2026-11-13 | 2026-11-14 04:31:02 -05:00 | 11:31:02 | 420.0 min | 1 | false |
| 2026-11-14 | 2026-11-15 04:05:00 -05:00 | 09:25:00 | 320.0 min | 4 | true |
| 2026-11-15 | 2026-11-16 03:55:00 -05:00 | 08:45:08 | 290.1 min | 6 | true |
| 2026-11-16 | 2026-11-17 04:21:00 -05:00 | 07:53:00 | 212.0 min | 5 | true |
| 2026-11-17 | 2026-11-17 23:41:00 -05:00 | 2026-11-18 05:14:00 | 333.0 min | 3 | true |

## The 2-week comparison plan belongs to the bedtime goal

Scoping section 2.4 step 2 stands, with its owner unchanged: goal
`goal_8896372386b1` (Predict my bedtime, automate sleep mode), not
this plugin.

- Dual-logging continues nightly (morning-after) for about two
  weeks from 2026-11-18, appending one `watch-hc-candidate` line
  per night. This first run backfilled the seven nights above;
  forward nights are appended as their Health Connect data lands.
- After about 14 dual-logged nights, the bedtime goal compares
  candidate onsets against its existing actuals and its predictions
  for the same nights, and judges whether the watch candidates are
  consistently tighter or more plausible (for example, phone Sleep
  mode firing well after watch onset).
- Only the bedtime goal decides whether to switch its primary
  actual source. This plugin's job ends at delivering the merged
  data with its stated limits.
- Caveats the comparison must carry: the worn proxy is not a
  discard rule (see above), stage sums double-count, and wake can
  understate a return-to-sleep morning (2026-11-16).

## Explicit non-goal

No live "he is asleep" signal is wired into Night-mode actuation,
house mode, or anything else. Health Connect's morning-after
cadence could not support it anyway, and the bedtime goal's Phase 2
gates are its own. This namespace is a read surface and a data feed
for scoring, nothing more.

## Decision (2026-11-18, the user)

the user accepted the read-only v1: status, sleep_get, and
health_summary only. No custom watch app will be revived for
notify/find; those verbs stay typed NOT_SUPPORTED by decision, not
just by limitation.
