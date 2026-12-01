# Wave 2 watch spike: what Health Connect actually exposes (2026-11-18)

Scoping step: section 2.6 step 1 of `wave2-scoping-2026-11-09.md`.
Method: live reads through `/opt/hatch/bin/health-cli` with
`--provider healthconnect` on 2026-11-18 (status, sleep sessions
2026-11-04 to 2026-11-18, daily-metrics field discovery and queries).
No watch app was probed, for the reason in finding 1.

## Finding 1: the on-watch build target no longer exists

The scoping doc assumed the hand-built Muse for Wear OS app
(v1.0.1, `com.jonathancruzate.metamusewearos`) plus its muse-watch
Worker as the plugin's home. Both were retired 2026-11-09: the watch
now runs Meta's official Muse for Wear OS app (verified standalone
by the user), and the muse-watch Worker, its KV namespace, and the
muse-watch-poll hook were deleted. There is no custom on-watch code
left to extend, and the official app exposes no plugin or Health
Services surface to us. The spike therefore probed the one place
watch data verifiably lands now: Health Connect on the phone, synced
to Muse through the Health Connect connector.

## Finding 2: Health Connect coverage is complete and current

`health-cli status` (2026-11-18):

| Category | Records | Earliest (UTC) | Latest (UTC) |
|---|---|---|---|
| daily-metrics | 13,958 | 2026-09-18 04:00 | 2026-11-19 04:29 |
| sleep | 184 | 2026-09-18 06:23 | 2026-11-18 10:45 |
| workout | 61 | 2026-09-19 19:51 | 2026-11-18 02:16 |

Coverage for the 2026-11-04 to 2026-11-18 sleep window reported
`complete: true`. Sleep data was about 10 hours fresh at read time
(last sleep session ending 2026-11-18 10:45 UTC, read mid-afternoon
ET). Health Connect is a daily-cadence sync, not a live feed: onset
is available morning-after, which matches the bedtime goal's scoring
cadence and rules out any live asleep signal (already a non-goal).

## Finding 3: sleep stages exist

Sleep session fields include `sleep_deep_duration_sec`,
`sleep_rem_duration_sec`, `sleep_core_duration_sec`,
`sleep_awake_duration_sec`, `sleep_in_bed_duration_sec`,
`sleep_asleep_unspecified_duration_sec`, `sleep_efficiency`, and
`number_of_awakenings`. Of the 51 sessions in the 14-day window, 37
carry deep or REM stage detail. Stages survive the Health Connect
path. One exception matters: the single session for the night of
2026-11-13 (2026-11-14 04:31 to 11:31) carries no stage fields at
all, so stage presence varies by source app and night.

## Finding 4: sessions are heavily fragmented and overlapping

51 sessions cover 15 calendar days, typically 2 to 7 sessions per
night, from overlapping source records of the same sleep. Examples:

- Night of 2026-11-15: six sessions chain from 03:55 to 08:45 the
  next morning (starts 03:55, 03:59, 05:16, 06:15, 06:31, 08:05),
  plus an unrelated 17:32 to 20:03 evening nap the day before and a
  13:54 nap the day after that a naive date filter would swallow.
- Night of 2026-11-17: a 23:41 to 04:53 session, then fragments at
  04:58 and 05:10 separated by gaps of about 4.5 minutes and
  0 minutes, plus a detached 05:45 fragment.
- Fragment gaps inside one night were observed at 32 seconds and
  about 272 seconds.

Consequences for the merger (implemented in
`<workspace>/phone-toolkit/watch_plugin.py`):

- Night attribution must be a window (17:00 on the evening date to
  12:00 the next day), never a calendar date.
- Sessions are grouped into blocks with a 300 second gap tolerance,
  and the night's sleep is the longest block, so evening naps inside
  the window do not become the onset.
- Onset (earliest start of the main block) and wake (latest end) are
  reliable after merging. Stage seconds summed across overlapping
  source sessions double-count the same minutes (the 2026-11-15
  main block sums to 19,780 core seconds inside a 17,408 second
  span), so stage sums are reported as source sums, never as a
  partition of the night.

## Finding 5: earliest-onset extraction is trustworthy, with one caveat

After merging, all seven nights 2026-11-11 through 2026-11-17
produced a single dominant block of 195 to 420 minutes with a clean
earliest onset. Onsets were 04:32, 05:31, 04:31, 04:05, 03:55,
04:21, and 23:41, consistent with the user's known late schedule
and with the historical actuals in the bedtime goal (onsets between
23:42 and 04:24 in October). Caveat: the 2026-11-16 night has a
second block at 08:10 to 09:31 after a 17 minute gap, likely a
return to sleep; the longest-block rule keeps the 04:21 onset,
which is the value the bedtime goal consumes, but wake for that
night may understate the final rise by up to about 1.5 hours.

## Finding 6: heart rate and steps are available; SpO2 is not

Observed daily-metric fields (the complete observed set):
`active_energy_burned_kcal`, `basal_energy_burned_kcal`,
`body_fat_percentage`, `body_mass_kg`,
`distance_walking_running_meters`, `hr_average_bpm`, `hr_max_bpm`,
`resting_hr_average_bpm` (192 records), `step_count` (2,879
records), `total_energy_burned_kcal`.

- Resting HR: yes, `resting_hr_average_bpm` (64.0 bpm on
  2026-11-17, 62.0 on 2026-11-18).
- HR range: partial. Average and max exist; `heart_rate_min` is a
  known field with no observed data, so no daily minimum can be
  reported.
- Steps: yes, `step_count` (11,989 on 2026-11-17).
- SpO2: `oxygen_saturation_*` fields exist in the schema but none
  are observed. Not exposed in this data.

## Finding 7: no worn sensor, no battery, no connectivity

Health Connect carries no watch battery, charging, connectivity,
app version, or hardware worn state. The scoping doc's
`watch_status` payload cannot be served from this transport. The
only worn evidence available is indirect: a session carrying stage
detail implies a tracking device was worn (or a phone sleep app ran
in bed). The plugin exposes that as an explicitly labeled proxy
flag, and the 2026-11-13 night (stageless, proxy false) shows it
can read false on a real sleep night.

## Spike verdict

Health Connect already carries trustworthy merged onset, wake, and
stage detail on a morning-after cadence. Per the scoping doc's own
section 2.4 fallback, `watch_sleep_get` therefore narrows to the
merged onset/wake plus the worn proxy, served server-side, and the
Worker and on-watch build steps (scoping 2.6 steps 2, 3, and 5 in
their original form) are moot. Notify and find have no transport at
all under the official watch app; see the namespace doc for that
gate.
