# Device Assistance Wave 2, piece 3: weekly health read (execution record, 2026-11-18)

Built in one continuous run under the user's 2026-11-18 "Do it all"
order, from the design in `docs/wave2-scoping-2026-11-09.md` section
3. No new cron. The DA connector and the DA skill were not touched in
this handling (the parent owns those).

## What was built

`<workspace>/phone-toolkit/da_health_read.py`, a deterministic,
zero-model sibling to `phone_audit.py`. Each run:

- Preserves the previous `state/da-health-latest.json` as
  `state/da-health-prev.json`, then writes the new latest. On the
  first run there is no prior file, so no prev exists yet; the prev
  appears from the second run on.
- Report freshness and `parse_ok` from the latest phone report.
- Version: installed version from the report's
  `shell_bridge.self_update` (fallback context: the phone audit)
  against the newest build in `app/build.sh` plus its APK mtime. A
  phone behind the latest build for over 7 days is a `version_lag`
  defect.
- Shell bridge: `paired`, `self_test_ok`, `on`, `voice_enabled`,
  `voice_active`. A `self_test_ok` flip from true to false week over
  week is severity high; `voice_active` true is a low defect whose
  signature repeating across two consecutive weekly reads surfaces
  it as the v1.5.2 voice state desync recurring.
- Tailscale: `up`, `down_since`, `down_count` with the week over
  week delta, `last_recovered_ms`.
- ADB and self-heal: endpoint, `endpoint_at`, `wireless_debugging`,
  `secure_settings_granted`, `self_heal_armed`, and whether the
  endpoint changed against the previous week.
- Crashes: see the lane note below.
- Shield: if no shieldbridge report exists, the single line
  `shield: not reporting yet (known gap)`, never a defect. A report
  does exist today, so the mirror fields are recorded instead (see
  the first run below).

Surfacing (scoping 3.3): state is always written; the `surface`
list holds only severity-high defects (BridgeService crash loop of
5 or more in 7 d, report silence over 24 h, `self_test_ok` flipped
to false, `parse_ok` false at read time) and defects whose
signature also appeared in the previous weekly read. Recoveries are
listed in state only, never alerted. A needs-you dedup key
(`da-health:<signature>`) is attached only to a surfaced defect
flagged as needing the user; none of the current defects are.

## Lane used today (investigated, not assumed)

The app has been relay only since the 2026-11-09 transport cut, so
the Worker KV report copy is frozen history and was not used.
Reports were read live from the box device relay on the Hetzner VPS
(tailnet 100.85.53.70:8792) through SSH and the box side helper
`~/device-relay/req.sh`, the same lane `phone-bridge-cmd.sh` uses:

- `GET /phone-bridge/report` (phone)
- `GET /phone-bridge/report?device=shield-bridge` (Shield)

The VM endpoint at 127.0.0.1:8793 (`device-tools.js`) was probed
and is DOWN (`curl /health` returns nothing); the script probes it
opportunistically and records the result, never requires it.

Crashes ride the relay through `phone-bridge-cmd.sh`: one singly
enqueued `dropbox_print` command, status polled by id. Honest
limit, recorded in the state file on every read: the command
channel returns only the last 16 KB of stdout (`LoopbackAdb`
TAIL_BYTES), and dropbox output is far larger, so the parsed crash
count is a lower bound over that tail, not a full 7 d census. If
the channel is unreachable or the command does not complete, the
crash section records `unread`; unread is never reported as zero,
and a second consecutive unread week surfaces `crashes_unread` as
a channel health finding under the repeat rule.

## The phone_audit.py stale package bug (found, recorded, fixed)

`phone_audit.py` `CRITICAL_APPS` still listed the old package
`com.jonathancruzate.metamusephonebridge` ("Muse Phone Bridge").
The app was renamed to `com.jonathancruzate.metamusedeviceassistance`
on 2026-11-05, so the latest audit (2026-11-18 01:34 ET) reports the
Device Assistance app as not installed. That reading is the audit
bug, not the phone: the relay report from the same day shows the
renamed app running and reporting. The health read records this as
the low defect `phone_audit_stale_package` in its state, and
`phone_audit.py` was fixed in this same handling (package and label
now `com.jonathancruzate.metamusedeviceassistance` / "Muse Device
Assistance"). The next nightly §13 audit will census the real
package; until a fresh audit lands, the defect signature stays on
record, which is correct: the state file on disk still carries the
stale reading.

## First live run (2026-11-18 15:45 ET)

`python3 <workspace>/phone-toolkit/da_health_read.py` exited 0 and
wrote valid JSON to `state/da-health-latest.json`:

- Phone report: present, received 2026-11-18T20:38:56Z, age 390 s
  at read time, kind heartbeat, `parse_ok` true, observed mode
  Sleep, verdict unknown.
- Shell bridge: paired true, `self_test_ok` true, on true,
  `voice_enabled` true, `voice_active` false.
- ADB: endpoint 192.168.1.153:45241, wireless debugging true,
  secure settings granted true, self-heal armed true, no endpoint
  change (no prior week to diff against).
- Tailscale: installed and up, `down_count` 2, `down_since` 0,
  delta unavailable on the first run.
- Version: installed 1.25.0 (versionCode 36, from the report's
  `self_update`, stage installed) against built 1.26.0
  (versionCode 37, APK built 2026-11-14). Behind the build by
  4.54 days, under the 7 day threshold, so no `version_lag`
  defect yet; if the phone is still on 36 at the next weekly read
  after 2026-11-21, it becomes one.
- Crashes: status read, command `cmd-bf9b1faf-41c2-46e5-a5d5-ceb8f27c5812`
  completed ok; 0 DA entries in the returned tail (lower bound,
  tail limited, see the lane note). An earlier manual probe in this
  handling (`cmd-d2305069-ddae-403c-b5d8-5ea86ffaac95`) confirmed
  the same shape: the tail is dominated by large system dropbox
  entries.
- Shield: a shieldbridge report exists (received
  2026-11-09T15:05:02Z, age 798,024 s, about 9.2 days, so stale),
  TV profile, model SHIELD Android TV, `parse_ok` false in that
  old report, shell bridge all false, tailscale up. Recorded as
  mirror fields with `is_defect` false, per the task rule that the
  Shield half is never counted as a defect in this read.
- Defects: one, `phone_audit_stale_package` (low). Surface list:
  empty (first week, nothing severity high, nothing repeated).
  Recoveries: none. VM endpoint: down.

## Tending wiring (verified by read-back)

- Cron `nightly-automations-review` (Tending): one paragraph added
  at the end of section 13, after the existing weekly settings
  snapshot sentence. It names the Sunday-night weekly leg alongside
  section 12, the script path, both state files, the silent unless
  surface discipline, the findings ledger as the surface home, and
  the needs-you rule with dedup-key `da-health:<signature>`.
  Verification: after `cron.update`, a fresh `cron.view` body was
  diffed mechanically against the pre-edit body; removing the
  inserted paragraph reproduces the original body byte for byte
  (delta exactly 1,431 characters, the new paragraph). No other
  text changed. Schedule unchanged (daily 01:22, next run Thu
  2026-11-19 01:22 EST per the update result).
- Skill `local-tending`: the section 13 row now names the weekly
  DA health read leg, its script, both state files, the executor
  shape (worker shell script leg; finding classification agy,
  economy), and the surfacing and unread rules.

## Parent verification addendum (2026-11-18, main agent)

A same-day verification re-run exposed a repeat-rule flaw: the second
run treated the first run (minutes old) as the "previous weekly read",
so the low stale-package defect surfaced as "two consecutive weekly
reads". Fixed in `da_health_read.py`: the repeat leg now counts only
when the previous read is at least 48 hours old. Re-verified with a
third run at 15:51 ET: report age 729 s, parse_ok true, defects still
list `phone_audit_stale_package` (the on-disk audit predates the
phone_audit.py fix; it clears as a logged recovery after the next
Tending audit), surface list empty.
