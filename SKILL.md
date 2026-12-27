# Muse Device Assistance — ground truth, verified acks, ADB + Tailscale self-heal

> **2026-12-23 thin-skill split:** the installed skill copy is now a slim router (`local-muse-device-assistance`) indexing 25 thin per-action `local-phone-*` skills; this in-repo copy remains the single-file operational/history mirror. Verbatim pre-split monolith: installed skill `references/monolith-SKILL-2026-12-23.md`.

- **v1.58.0 (versionCode 90) DroidPod-style border + cursor overlay, both pills removed, 2026-12-24:** Jonathan ordered 2:11 AM ET ("Build it, remove both pills") after the DroidPod overlay research (`docs/droidpod-overlay-port-research-2026-12-24.md`); Muse blue accent addendum 2:14 AM ET. New `AgentOverlay.java` adapted from DroidPod AgentOverlay (MIT, Copyright (c) 2026 HyunSeob, commit f4ad2f6): single TYPE_ACCESSIBILITY_OVERLAY window, Muse blue (#0082FB family) edge-glow border with travelling highlight, gliding/pressing/dragging arrow cursor hooked before dispatch on Shizuku and accessibility lanes, in-overlay "Muse is controlling" label dodging inputs, screenshot suppression replacing replayLastPoint; stream frames include the overlay (MediaProjection AUTO_MIRROR limitation). Takeover pill 7413 and message pill 7414 deleted with all promotion/Now Bar code; pill_post, pill_clear, promoted_perm_grant removed and refuse as unknown (do not use); POST_PROMOTED_NOTIFICATIONS removed; upgrade cleanup cancels stale 7413/7414 and deletes takeover* channels. Coding via agy frontier ladder (opus-5-5-high quota, gemini-4-neon-high @ VPS served); Muse applied/gated/built/installed/verified. Gate ALL_PASS 703/0 (corrected compile with generated R.java). APK 6,335,824 bytes, SHA-256 `e80a9ad22171e662ca4e3b89262037304f6e32874422dc634fd5770b7322cc28`. Installed Fold8 over VM ADB lane under device:fold8 lease (self_update serve down), read back 1.58.0/code 90; fresh report boost_on true tier 2; visual proof screencaps in hidden_files/v1.58-overlay-2026-12-24/ (border + cursor + label up, gone after screen_stop); pill_post refused live; no 7413/7414 notification. Record: `docs/v1.58.0-droidpod-overlay-no-pills-2026-12-24.md`. GitHub Release asset prepared, publication owed (browser lane); github-export refreshed locally, snapshot push owed. Duo not installed or driven; Duo DA accessibility service disabled, DroidPod lane there.
- **v1.57.2 (versionCode 89) Shizuku binder-pending self-restart + duo_shizuku_status gate, 2026-12-24:** Jonathan approved 1:44 AM ET ("Fix both defects and restore DA boost now"). Defect 1: Shizuku server restarted ~midnight Dec 24 under a DA process that predated it; binder delivers only at client process start, so boost read off/tier 1 for hours (heal `server_running_binder_pending`, attempts 10) despite server-side authorization. Fix: bounded DA self-restart on binder-pending — episode keyed by server pid, ticks at the 60 s cadence, eligibility requires persisted prior-grant evidence (`was_granted`, seeded from a completed boosted verb), >=3 pending ticks, at most one self-restart per server pid, 6 h cooldown, bridge on, no voice activity/stream/command executing (`ShellBridge.isExecuting()`); markers committed before `killProcess` (heal result `binder_pending_self_restart`, self_restart_at/count/pid), backup AlarmManager BridgeService relaunch +5 s, START_STICKY primary recovery re-delivers the binder. Live server still never restarted; absent-server starter heal unchanged. Report gains was_granted/binder_pending_since/ticks/server_pid/self_restart_at/count (HA sanitizer whitelist extended same handling; running HA needs restart/reload for the new fields, heal_last_result/at already flow). Defect 2: `duo_shizuku_status` was handled by Duo Companion v1.3.0 and routed by ShellBridge `duo_*` but missing from the host allowlist; added zero-arg like duo_panels_get with gate tests, no Duo Companion rebuild (answers once Duo host runs 1.57.2). Coding via agy draft ladder (gemini-helium-medium @ VPS) after matrix coding-draft Cohere fatal; Muse applied/tested/built/installed/verified. Gate ALL_PASS. APK 6,327,707 bytes, SHA-256 `0b0f0db821cd3ed88bb79a81f9f8a36385464aa27ad25adf5bcc4fd3aff9fe7e`. Installed Fold8 over VM ADB lane under device:fold8 lease (self_update serve down), read back 1.57.2/code 89; fresh report boost_on true tier 2 uid 2000; `screen_tap 500 12` lane=shizuku; `app_force_stop` Buds plugin ok lane=shizuku, plugin recovered and answers buds_status (buds themselves not connected). Record: `docs/v1.57.2-shizuku-binder-pending-self-restart-2026-12-24.md`. GitHub Release asset prepared; publication is the parent browser lane.
- **v1.57.0 (versionCode 87) Shizuku optional boost tier, 2026-12-22:** Jonathan approved ("Proceed", then suite-wide): Shizuku is tier 2, an OPTIONAL boost like Foldate, never a dependency; tier 0 native and tier 1 loopback ADB unchanged, Duo (no Shizuku) loses nothing. Detection/health (installed/running/granted/version/uid) in a quiet Boost UI section (one-tap grant REQUEST only; the grant is Jonathan's tap in Shizuku, the app never self-grants) and in every report (top-level `shizuku` object + `shell_bridge.shizuku`, HA sanitizer passthrough added + HA restarted). Narrow UserService verbs only (`BoostUserService`: ping/tap/swipe/key/force-stop), NO generic shell passthrough. `screen_tap`/`screen_swipe`/`screen_key` (back/home/recents) prefer shell-identity injection when boost is on, fall back to accessibility, result names `lane=`. New templates `shizuku_status` (always answers) and `app_force_stop <pkg>` (tier 2 only, allowlist Buds/Duo/Timeline plugin packages enforced at gate+executor+UserService, typed `shizuku_unavailable` when off). Mutual healing: installed-but-not-running Shizuku restarts via its start script over loopback, one attempt per 30 min, logged/reported. Vendored official dev.rikka.shizuku 13.1.5 api/provider/aidl/shared (hashes in the record doc), no AndroidX. Live-verified on the Fold8 2026-12-22: installed 1.57.0/code 87 (APK 6,323,611 bytes, SHA-256 `6faa0854bd7335af0af6e901097bac35f62e7914fc3ee307dd52a633a414a30f`), report `shizuku {installed:true, running:true, granted:true, boost_on:true, tier:2, uid:2000}`, `app_force_stop` ok lane=shizuku, `screen_tap` ok 12ms lane=shizuku. Record: `docs/v1.57.0-shizuku-boost-2026-12-22.md`. Setup: Shizuku is an optional step only, never required for any device.
- **v1.57.1 (versionCode 88) Shizuku heal starter fix, 2026-12-22:** the v1.57.0 heal ran a start.sh Shizuku 13.6.0 never writes (external data dir empty on the Fold8; report heal_last_result `start_script_ran_not_running`). Proven starter is `libshizuku.so` in Shizuku's nativeLibraryDir (kills old server, CLASSPATH=manager base.apk, execs app_process --nice-name=shizuku_server rikka.shizuku.server.ShizukuService); live coordinated restart 2026-12-22 killed pid 21135, new server pid 17133 as shell, all API_V23 grants intact. Server-side authorization lives in `/data/user_de/0/com.android.shell/shizuku.json`; pm grant API_V23 alone does not authorize (Widget/Buds/Voice/Timeline/Multitasking were dumpsys-granted but absent from config, in-app granted=false until Jonathan approves each request dialog; Foldate/Essentials/DA/Android Auto were authorized). Binder delivers on client process start, so heal tick checks `pidof shizuku_server` first and records `server_running_binder_pending` instead of restarting a live server. Installed/read back Fold8 1.57.1/code 88, report boost_on true tier 2 uid 2000. Record: `docs/v1.57.1-shizuku-heal-starter-2026-12-22.md`. Upstream snapshot push + GitHub Release owed.

- **v1.56.4 (versionCode 86) wide unfolded layout, 2026-12-18:** last open item of Jonathan's Dec 17, 2026 "Fix our entire android app suite" order. At 600dp or more of granted window width (`LayoutPolicy`, same numbers as Timeline v2.4.0; the spaces 900px gate never engages natively, Fold inner portrait is about 704dp) the app renders the suite wide form: icon rail left (hamburger top expanding labels in place, Status/Plugins primary, dotted separator, Relay/Log secondary, same labels and icons as the pill nav, selected destination in a light rounded pill), list pane carrying the Samsung header row plus the section list, detail as the one large 28dp rounded card holding the selected section's own views (instances move, never rebuild, so listeners and field text survive). Phone width is the unchanged v1.56.3 path. APK 6,299,035 bytes, SHA-256 `eab72fb582542cbcadb915ba9f5793edb738b7960b1bcccc239e0f983c84486a`, family cert, dex guards passed. Installed on the Fold8 over the VM ADB lane, read back versionName 1.56.4 / versionCode 86, lastUpdateTime 2026-12-18 06:16:57, process running, no crash records. Wide form not screenshot-verified live: the phone was folded with a standby app foreground at install time and forcing posture was out of bounds; Jonathan's unfolded visual check is the remaining proof. Record: `docs/v1.56.4-wide-layout-2026-12-18.md`.

- **v1.56.3 (versionCode 85) Samsung header row, 2026-12-16:** Jonathan's follow-up the same night, Samsung Phone screenshot as the example: the apps did not match the header of Samsung's apps. Root cause: the spaces no-in-space-title rule (it exists because the Muse app bar shows the name) had been carried into the native suite design system, so native apps with no Muse app bar shipped headerless. Skill and design system patched (native header exception, header verification check, wide form is icon rail plus list pane with header plus detail card). This app now renders a header row: "Device Assistance" title left at 22sp, refresh icon button right (`ic_header_refresh`, 44dp, real refresh), scrolling with content, inserted after `applyTree` so the title is not restyled. APK 6,294,869 bytes, SHA-256 `2253a42c529f56d1816402cef9eac441aa655262894139c0267f0c8076e0ad5b`, family cert, dex guards passed. Installed on the Fold8 over the VM ADB lane, read back versionName 1.56.3 / versionCode 85, lastUpdateTime 2026-12-16 23:59:08. Timeline's header handed to its chat. Record: `docs/v1.56.3-pill-icons-header-2026-12-16.md`. Release: https://github.com/jonathancruzate/muse-device-assistance/releases/tag/v1.56.3 (Latest, APK asset digest verified).

- **v1.56.2 (versionCode 84) bottom pill nav icons, 2026-12-16:** Jonathan flagged that the spaces apps skill let bottom navigation pills ship without icons in the Android apps. This app's pill nav (Status/Plugins/Relay/Log) was plain text-only Buttons; each button now carries a 21dp vector icon over its label as a top compound drawable (`ic_nav_status/plugins/relay/log`), tinted to the active/inactive text color in `styleNavButton`. Skill and suite design system patched the same handling (icon mandatory, verification counts visible icons vs buttons); Timeline's label-only nav was handed to its running UI rebuild. APK 6,294,789 bytes, SHA-256 `9d68f10e5ad8722235a123154e882ee6687244c149c8d88e5f4a0e2438db07dd`, family cert, dex guards passed, icon resources verified in the APK. Installed on the Fold8 over the VM ADB lane, read back versionName 1.56.2 / versionCode 84, lastUpdateTime 2026-12-16 22:34:46. Jonathan verified the icons on device Dec 16, 2026, 11:51 PM ET ("It worked").

- **v1.56.0/v1.56.1 (versionCode 82/83) Muse Timeline plugin registration + routing, 2026-12-16:** Jonathan's order "Register it first" after Muse Timeline proved unfindable in Plugins (it had shipped with no `PluginRegistry` entry). Third registered plugin, namespace `timeline`; `TimelineRouter` + `TimelineResultReceiver` route the exact 18-op contract (`timeline_*` export sync, `place_*` recording/search, `app_status`/`merged_status`, never aliased) as native templates gated by `checkTimeline()`, no shell form. v1.56.0's activity route timed out live (background activity start is BAL-blocked); v1.56.1 starts the plugin's `TimelineService` foreground service first, and plugin v2.0.1 replies from its services. Gate suite ALL_PASS (735 cases). Installed on the Fold8 over the PC paired ADB lane (VM endpoint dead that evening), SHA-verified; routed `timeline_status`/`place_status`/`app_status` all ok through the HA enqueue lane. Record: `docs/v1.56.0-timeline-plugin-registration-2026-12-16.md`.

- **v1.55.0 (versionCode 81) Live Activity pill fix + switch exclusivity, 2026-12-16:** pill reliability restored (channel migration off the user-locked LOW `takeover` channel, short critical text signature fix, posted-notification read-back, 180 s idle timeout, repost dedupe) and pill-facing "Stef" renamed to "Muse". Switch exclusivity at Jonathan's order the same day: the app inventories the running mapped routines from the fresh census by exact linked name and turns the other mode switches off when flipping a mode switch. Exclusive keys: sleep, home, away, morning, theater, driving, exercise, work, relax. Excluded, never touched: before_bed, commute_home, commute_work, meeting, power_standard, power_max; unmapped routines never touched. Explicit flips run a persisted verified coordinator (target running = off only; otherwise others off one at a time, each verified, then target on and verified; restart resumes at verification, never double-toggles). House-mode actuation counts stacked switches beside the desired target as drift even when the raw Mode matches and cleans them with verified `switch_off:<key>` steps ahead of any target fire. Stale, missing, non-census, or truncated ground truth refuses typed; power keys refuse typed. Evidence: `routine_fire.exclusivity`, `actuation.running_exclusive`, `actuation.plan_steps`. Record: `docs/v1.55.0-live-activity-pill-fix-2026-12-16.md`.

- **v1.54.0 (versionCode 79) suite design redesign, shipped in v1.54.1 (versionCode 80) built 2026-12-14 after a parallel version bump:** UI only, no behavior, permission, protocol, or signing change. MainActivity regrouped into muted section headers over 20dp cards with flat hairline rows, 40dp pill actions, 52dp pill inputs, floating pill nav (Status, Plugins, Relay, Log) with 132dp bottom clearance; in-app title and explanatory subtitle removed; section labels shortened. MuseTheme tokens replaced with the Muse Android suite design system (DESIGN-SYSTEM.md in repo root, copied from ~/workspace/android-suite-design/DESIGN-SYSTEM.md), light and dark following system. VdsUi rewritten to suite tokens (same API). VoicemailInCallActivity pill actions on canvas. Takeover overlay colors unchanged (functional signaling, not app chrome).

- **v1.54.1 (versionCode 80) root dedup, 2026-12-14:** `GroundTruthListener.forwardPush` suppresses empty-content posted transients (no title, text, or big text) and identical posted content for the same notification key inside a 10-minute window (static ConcurrentHashMap of content hash plus timestamp). Removed events always forward and clear the key, so a genuine re-post after dismissal is never suppressed. Server side the same night: HA `POST /device-push-ack` watermark removes drained items from the queue, the drain dropped the frozen box-relay fallback merge and consumes web-push by offset, and the notification ledger was compacted in place from 518,806 to 401,656 lines. Record: `docs/v1.54.1-root-dedup-2026-12-14.md` in the GitHub repo.


> **Phone-control guardrails (mirrored here 2026-11-26, Tending §24 C13):** **Never fire a MacroDroid webhook again.** MacroDroid is fully decommissioned (2026-11-26); the live phone action lane is Muse Device Assistance via the device relay. **The URL is a capability secret: anyone holding it can trigger his phone. Never print, paste, log, or send it anywhere; read the file at fire time.** The full guardrails and the absorbed phone host-script procedures (mode-sync.sh / routine-control.sh / battery-guardian.py, relay reads, device status reads) are in the final section of this skill.

The phone-side control plane for Jonathan's Galaxy S24+ mode-sync
system: the custom app that **complements MacroDroid** by owning the
truth, the verification, and the reconciliation logic Samsung's gated
mode surfaces leave to everyone else. Built from the 2026-11-01
investigation *"Custom app vs MacroDroid as the phone-control plane"*.
Project: `~/workspace/muse-device-assistance/` (repo
`jonathancruzate/muse-device-assistance` — renamed on GitHub
2026-11-04, the old `muse-phone-bridge` URL redirects; the GitHub
snapshot source is `github-export/` inside the project).

**Renamed 2026-11-03 (Jonathan's order, live voice call): Muse Phone
Bridge → Muse Device Assistance** (an interim name applied earlier
the same evening was superseded minutes later; this is the final
name). The project, this skill, the local
directory, and the Device Assistance connector now carry the new name,
and the app is being extended from bridge access to full device
control (roadmap in the connector doc,
`~/workspace/custom-connectors/custom.device-assistance/CONNECTOR.md`;
execution sequence in `RENAME-PLAN.md` at the project root). What has
**not** changed, deliberately: the wire names (Worker endpoint
`/phone-bridge/report`, KV key `phonebridge:report`, report
`device:"phone-bridge"`) — a live contract, not branding
(the wire shape is unchanged; the live counterparty since the
2026-11-09 transport cut is the box device relay, which ported
the endpoints verbatim — the Worker is not in this path). The label + package rename itself was
**executed 2026-11-05** (evidence: `RENAME-PLAN.md` step B,
`RENAME-BUILD-PLAN.md`): the renamed build (label "Muse Device
Assistance", package
`com.jonathancruzate.metamusedeviceassistance`) was installed
alongside the old package, re-granted, verified reporting with
fresh `parse_ok=true` ground truth, and only then was the old
package uninstalled. The canonical sources now carry the new
package throughout; the wire names above are unchanged, as are the
prefs name, Store keys, log filename, and notification channel
IDs.

This skill ships with the app (Jonathan's standing rule, 2026-11-03: every APK we build carries a skill teaching Muse how to interact with and use it).

**About this copy (the two-copy relationship, reconciled 2026-12-11):** this in-repo copy is NOT the same document as the installed skill. The installed skill, `~/workspace/custom-skills/local-muse-device-assistance/SKILL.md` together with its `references/` files, is canonical for operational content (commands, lanes, guardrails, procedures), and the operational sections of this copy mirror it. This copy's distinct role is the record: it inlines the full version-by-version build and install executor history in one file (the dated version bullets under Identity, and the version-record sections from v1.9 through v1.51.2, marked as Part II below), where the installed skill carries the same records split across its `references/` files. Operational edits land in the installed skill first and are mirrored here in the same handling; never edit operational content here alone.

## API timeout / failure: fall back to the browser (Jonathan's order, 2026-12-03)
A timeout is an API failure. When an API or connector call in this workflow times out, hangs, or fails after retries, retry the same work through the signed-in web surface in the browser, walking the lanes VM, then VPS, then PC (local-browser-lane-registry skill, rule 5), before declaring anything blocked. Per-item timeouts degrade to skips, never a crashed run.

## Identity and version source of truth

- **Package:** `com.jonathancruzate.metamusedeviceassistance`
  (label "Muse Device Assistance" — the label + package rename was
  executed 2026-11-05; the old package
  `com.jonathancruzate.metamusephonebridge` / label "Muse Phone
  Bridge" was uninstalled after the verified cutover)
- **Version source of truth:** `app/build.sh` — `VERSION_NAME` /
  `VERSION_CODE` in that script, backed by the build records in
  `github-export/README.md`. Current: **v1.38.0, versionCode 53** (per app/build.sh, checked 2026-11-29; this line goes stale, build.sh is always the truth)
  (APK `app/Muse-Device-Assistance-1.3.2.apk`, SHA-256
  `3b2adc07d64eb000369f316bfa6f713a376e49c357109aba842166d82ab06166`,
  rebuilt from the renamed canonical tree 2026-11-05.
- **v1.32.0 (versionCode 47) built 2026-11-23 — standalone `unlock` verb** (record added 2026-11-28; full record: `docs/v1.32.0-standalone-unlock-2026-11-23.md`): a native template `unlock` (no args) → UnlockRouter runs the v1.19 UnlockActivity trampoline with NO voice launch pending, then polls the live end state (PowerManager.isInteractive + keyguard read-back, 16 s) and returns ok only on the verified state (`unlocked screen_on=true keyguard=false`); a secure lock times out typed and automation never touches credentials. Built at Jonathan's order after Google Home app work on the Surface Duo stalled on its lockscreen: the only unlock path before this rode the voice surface, which the Duo profile gates off. UnlockActivity records outcomes in VoiceState.lastUnlockAtMs/lastUnlockOk, and weUnlockedPhone is set only for voice-flow unlocks. Gate suite 272 PASS ALL_PASS; APK 6,286,221 bytes, SHA-256 `74c897c41f757599d8b349cb3bf7a19f8103b0b1a3fcb31f1459242e6abf0e32`, family cert. GitHub Release v1.32.0 published 2026-11-26 (asset digest verified against the build). The verb reached the Duo inside **v1.33.0** (installed 2026-11-24 via the PC ADB lane) and was live-proven on the Duo 2026-11-24 (`screen_key lock` → `unlock` ok) and re-proved 2026-11-26 (ok in 108 ms). **Live-proven on the Fold8 as well on 2026-12-05:** during the Faviola WhatsApp phone-app send attempt, `unlock` returned verified ok at 09:28 EST (screen_on=true, keyguard=false) on the Fold8's HA command lane. The Fold8's lock is therefore NOT a user blocker and never a reason to ask Jonathan to unlock or hold his own phone: fire `unlock`, verify the end state, and proceed. Connector record: the Device Assistance CONNECTOR.md `unlock` entry.
- **v1.4.0 (versionCode 7) built 2026-11-05** — the loopback shell
  bridge (design: `docs/loopback-shell-bridge-v1.4-design-2026-11-04.md`).
  APK `app/Muse-Device-Assistance-1.4.0.apk`, SHA-256
  `b422fb71b214ed009060428aa7f9ed104496b0e41cdcae85a6cdbcb8d4fa3535`.
  **Installed and verified live 2026-11-08** (execution record:
  `docs/execution-2026-11-08.md`): an earlier install had in fact
  already landed it (dumpsys showed versionCode 7 before this run's
  in-place `install -r`); verified post-install by dumpsys
  versionCode 7, running BridgeService, fresh `parse_ok=true`
  reports, all grants read back (`WRITE_SECURE_SETTINGS`,
  notification listener, `POST_NOTIFICATIONS`,
  `NEARBY_WIFI_DEVICES`), and the deviceidle whitelist re-added
  (it had dropped off). The Worker command channel
  (`enqueue`/`commands`/`command-result`/`command-status`) was
  already deployed and was verified live with a full round-trip;
  the report sanitizer was patched + redeployed 2026-11-08 to keep
  the app's `shell_bridge` object. **Still pending: the one-time
  pairing session with Jonathan** (in-app pairing + self-test) —
  live `shell_bridge` state is `{paired:false, self_test_ok:false,
  on:false}`. The renamed v1.3.2 paragraph above is now the previous
  version of record. The retired
  `app/Muse-Phone-Bridge-1.3.2.apk`, SHA-256
  `1f2055ca02987af63cfea50d9610200223b2ec73d3ba4a7601a2d9ea7cd45cae`,
  is kept alongside as the rollback build.)
- **v1.4.1 (versionCode 8) built + installed 2026-11-08** — shell
  bridge self-test fix. The 2026-11-08 03:43 EST pairing session
  paired successfully (SPAKE2 + connect OK) but both `battery`
  self-test attempts failed in ~50-100 ms with IOException
  "Stream closed." — adbd OKAYed the `shell:` OPEN, then CLSEd it
  with no payload. Root cause AS THEN THEORIZED: `LoopbackAdb`
  never called libadb-android's `setApi()`, so every connection
  negotiated as a legacy client (CNXN version 0x01000000, maxData
  4096, bare `host::` identity with no feature list — the library's
  default API level is 1, verified in the vendored jar's bytecode);
  the modern daemon refuses shell service to a feature-less legacy
  peer while pairing/auth (API-independent) still succeed.
  **CORRECTION (2026-11-08, section (g)): that theory was wrong.**
  A raw wire probe sending the exact feature-less CNXN (legacy and
  modern forms) received the full payload from the same adbd; the
  real cause is a libadb-android end-of-stream race (output
  delivered, final read throws instead of returning -1), fixed in
  v1.4.3 below. The `setApi()` change is correct and kept; it was
  never the bug. Fix (as shipped in v1.4.1):
  `setApi(Build.VERSION.SDK_INT)`, a 300 ms post-connect settle +
  negotiated protocol/maxData in the connect log line, and one
  execute() retry on a fresh connection from the alternate source
  address (all allowlisted templates are idempotent). APK
  `app/Muse-Device-Assistance-1.4.1.apk`, SHA-256
  `19a9ad627a8aa7d823718981faeb3f2b0d0a9a0a4f3f4481b50cb2887f27181e`,
  same signing cert as every prior version; all build guards pass;
  ShellAllowlist gate tests ALL_PASS. Installed in place
  (`install -r`, lastUpdateTime 2026-11-08 04:02:59 EST);
  post-install report (04:03:02 EST) shows
  `shell_bridge {paired:true, self_test_ok:false, on:true}` — the
  03:43 pairing SURVIVED the update (no re-pairing needed) and
  Phase 2 remains DISARMED ("shadow: not fired"). **Bridge is NOT
  live yet**: it goes live only when Jonathan taps "Run shell
  self-test (battery)" in the app and it passes, followed by the
  Worker `battery` command proof from the chat side.
- **v1.4.2 (versionCode 9) built + installed 2026-11-08** — the
  dataSync crash-loop fix. Device care flagged the app for crashes;
  the evidence (exit-info + dropbox + logcat) showed a chronic loop
  dating to **2026-11-05 on v1.4.0**, unrelated to the shell path:
  BridgeService ran as FGS type `dataSync`, whose ~6 h platform
  time budget a 24/7 service always exhausts. On exhaustion the
  system timed the service out (no `onTimeout` handler →
  `ForegroundServiceDidNotStopInTimeException` kill, most recently
  2026-11-08 10:12:50 EST), and every restart then crashed in
  `onCreate` at the unguarded `startForeground` with
  `ForegroundServiceStartNotAllowedException: Time limit already
  exhausted for foreground service type dataSync` until budget slid
  back. Fix: FGS type → **specialUse** (manifest type + permission
  + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`; explicit
  `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` at the call), guarded
  `startForeground` (a refused start logs + stops cleanly, never
  crashes), an `onTimeout` clean-stop, and a try/catch in
  `BridgeService.start()`. APK
  `app/Muse-Device-Assistance-1.4.2.apk`, SHA-256
  `f9cbb9379a1ddb32e8a33a161fd8f1958571ac095d3fbfdd70898483b036a3d7`,
  same signing cert; all build guards pass; ShellAllowlist gate
  tests ALL_PASS. Installed in place (`install -r`,
  lastUpdateTime 2026-11-08 10:26:56 EST); pairing survived (first
  v1.4.2 report carries `shell_bridge {paired:true,
  self_test_ok:false, on:true}`), the post-install process stayed
  up with **no new crash records**, and Phase 2 remains DISARMED.
  Record: `docs/execution-2026-11-08.md` section (f). The self-test
  still awaits Jonathan's tap — now against a stable app.
- **v1.4.3 (versionCode 11) built + installed 2026-11-08** — the
  REAL self-test fix; the v1.4.1 entry above states a root cause
  that was DISPROVEN the same day (see its correction note). After
  Jonathan's fresh pairing (17:07 EST), the self-test still failed
  at ~40–95 ms on modern negotiation. Evidence chain (record:
  `docs/execution-2026-11-08.md` section (g)): desktop adb and a
  raw wire probe sending libadb's exact feature-less CNXN both got
  the full `dumpsys battery` payload from the same adbd; daemon
  logcat showed the client vanishing ~50 ms after each OPEN; an
  instrumented diagnostic build (v1.4.3-diag1, versionCode 10)
  then showed the app reading 13,069 bytes of payload and throwing
  `IOException: Stream closed.` on the NEXT read. Root cause:
  **libadb-android 3.1.0 end-of-stream race** — adbd sends a shell
  command's output as WRTEs then CLSEs; `notifyClose(true)` marks
  the stream hard-closed whenever the read queue is momentarily
  empty (even with the last payload undrained in the reader's
  buffer), so `AdbStream.read()` throws "Stream closed." instead
  of returning -1 after all output arrived. The output was being
  delivered and discarded on the exception all along. Fix
  (app-side, in `LoopbackAdb.executeOnce`): a `"Stream closed."`
  IOException while the connection is still alive is treated as
  EOF; any other failure still reaps as before. The diag
  instrumentation (logcat tag `LoopbackAdbDiag`: reap call sites,
  stream open/failure with stack, race-EOF line) is kept as the
  standing discriminator. APK
  `app/Muse-Device-Assistance-1.4.3.apk`, SHA-256
  `b40b70827b6b03380be05983c01e28ad2dd1fb64ad2853c3d6a982ffbaec4d6b`,
  same signing cert; all build guards pass; ShellAllowlist gate
  tests ALL_PASS. Installed in place (`install -r`,
  lastUpdateTime 2026-11-08 17:39:35 EST); pairing survived.
  **Bridge LIVE for Worker commands, proven end-to-end the same
  handling**: Worker `battery` → `ok:true` (full dumpsys tail,
  75 ms) and `getprop_model` → `ok:true` (`SM-S926U1`). The
  report's `self_test_ok` flag is set only by the in-app self-test
  (same execute path) and still reads false until Jonathan taps
  "Run shell self-test (battery)" once — bookkeeping, not function.
- **v1.5.0 (versionCode 12) built + installed 2026-11-08** — the
  extension pack, plus the ratified TV profile in the same binary
  (one source tree; TV record:
  `docs/tv-profile-v1.5.0-2026-11-08.md`). Eleven new shell
  templates (`app_launch`, `nav_open`, `media_play_pause`,
  `media_next`, `media_previous`, `media_volume`,
  `media_volume_set`, `media_volume_get`, `dnd_on`, `dnd_off`,
  `screen_foreground`) and three gated native templates
  (`flashlight`, `flashlight_status`, `voice_mode`) join the
  allowlist — no free-form shell anywhere; every arg validated by
  the same hygiene + slot validators, gate tests extended,
  ALL_PASS. Each verb was proven on the phone over the ADB lane
  BEFORE encoding, then live-verified through the Worker channel
  with independent read-backs (record:
  `docs/execution-2026-11-08.md` section (h)): `app.launch`
  (Maps — Jonathan also confirmed in chat: "App control is
  working well and opening apps"), `nav.open` (single-token
  destination, percent-encoded; spaces/`&`/`=` unrepresentable),
  `media.*` transport + volume (bounded set 0..15, this device's
  STREAM_MUSIC range), `dnd.set` via the in-app shell lane
  (`zen_mode` 0→2→0 read back; the MacroDroid pair is now the
  fallback), `flashlight.set` via CameraManager torch (no shell
  route exists on this build; camera-service log + status
  read-back), `screen.foreground` (fixed zero-arg `dumpsys …
  | grep mCurrentFocus` pipe — the raw dump would scroll the
  focus line off the executor's tail). The **voice-mode module**
  also shipped in this build (see the Optional feature section —
  built, gated, NOT live until Jonathan's two enable steps). APK
  `app/Muse-Device-Assistance-1.5.0.apk`, 5,699,668 bytes,
  SHA-256
  `8dfbba37bc998e476de64732b945bad8db9096af8e6a91fef845a928e20666e9`,
  same signing cert; all build guards pass. Installed in place
  (`install -r`, lastUpdateTime 2026-11-08 20:53:57 EST);
  pairing + `self_test_ok:true` survived. **Worker channel
  operating rule learned this night: enqueue commands SINGLY** —
  the app executes one command per fetch, newest first; batch
  enqueues strand the rest until TTL. Phase 2 DISARMED,
  untouched.
  The project-root `README.md` is **stale** (it stops at v1.1.0) — never
  cite it for current version or capability; `github-export/README.md`
  and `build.sh` govern.
- **v1.5.1 (versionCode 13) built + installed 2026-11-08** — the
  FULL BUILD release (Jonathan's order, 22:42 EST; record:
  `docs/execution-2026-11-08.md` section (i)). Three changes:
  (1) **Rename fix:** the accessibility services' user-visible
  labels are now exactly **"Muse Device Assistance"** (they read
  "Muse Device Assistance voice mode" / "… ground truth" before;
  Jonathan's screenshot showed the Settings row as "Muse Device
  Assistance voice mode shortcut"). Component/class names are
  unchanged, so the accessibility grant survived the in-place
  install — verified post-install in
  `enabled_accessibility_services`. (2) **Galaxy Buds host
  routing:** `BudsRouter` routes the allowlist's `buds_*` native
  templates (`buds_status`, `buds_volume` up|down,
  `buds_volume_set` 0..100, `buds_noise` anc|ambient|off|adaptive,
  `buds_ambient_volume` 1..5, `buds_eq` off|bass_boost|soft|dynamic|
  clear|treble_boost, `buds_touch_lock` on|off) to the separate
  Muse Galaxy Buds plugin APK and returns its typed results —
  the core stays slim; no Buds semantics live here. Gate tests
  extended, ALL_PASS. (3) The voice-mode module is unchanged in
  code and is now **LIVE** (see the voice section below — enabled
  by Jonathan, toggle pair verified on this build). APK
  `app/Muse-Device-Assistance-1.5.1.apk`, 5,699,668 bytes,
  SHA-256
  `84ed5b9d49c978efc8fa92adb5cb7cc5bdfe5e661292e2f1605db43ded0f4872`,
  same signing cert; installed in place (`install -r`,
  lastUpdateTime 2026-11-08 22:55:37 EST); first post-install
  report carries `shell_bridge {paired:true, self_test_ok:true,
  on:true}` — pairing and self-test survived. Phase 2 DISARMED,
  untouched.
- **v1.6.0 (versionCode 15) built + deployed + installed
  2026-11-09** — the local push replacement, first slice (design:
  `docs/local-push-replacement-v1.6-design-2026-11-09.md`; record:
  `docs/v1.6-push-channels-2026-11-09.md`). Nine user-controlled
  **push channels** (see the Push channels section below): Store
  keys + a `PushChannels` registry, a MainActivity toggle section,
  `PushClient` (POST `{base}/device-push` on the mode-sync Worker —
  the Worker home was chosen so the app needs no second base/secret),
  the LIVE Notifications forwarding in `GroundTruthListener` and the
  LIVE Low Battery latch in `BatteryPush`, and a `push_channels`
  object in every report. The mode-sync Worker gained
  `/device-push` (POST + GET read-back, sanitized per-source KV
  queues) and the `push_channels` sanitizer passthrough, deployed
  the same handling (preserve-bindings lane, HTTP 200). APK
  `app/Muse-Device-Assistance-1.6.0.apk`, 5,711,956 bytes,
  SHA-256
  `fd84d5fd46525ce8226dd5ed739cf19c505355a603e879b8d1c3597d5d97827e`,
  same signing cert; build guards + ShellAllowlist gate tests pass.
  Installed in place (`install -r`, lastUpdateTime 2026-11-09
  09:49:00 EST); pairing, self-test, voice state, notification +
  accessibility grants all survived (fresh report 14:59Z:
  `shell_bridge` unchanged, `push_channels` at defaults — every
  channel OFF except mode_reconcile ON). BridgeService needed a
  shell start-foreground-service after the update killed the sticky
  service; it came up foreground (foregroundId=1) and the newest
  exit-info record is the PACKAGE UPDATED exit itself — no crashes.
  **No channel was turned ON and Phase 2 stays DISARMED** — toggles
  are Jonathan's.
- **v1.7.0 (versionCode 16) built + deployed + installed
  2026-11-09** — the push observers stubbed in v1.6 are now real
  (record: `docs/v1.7-push-observers-2026-11-09.md`). New
  `PushObservers` (BridgeService-owned; ContentObservers mark
  channels dirty, the 60-s cycle syncs): **Calendar**
  (`phone-calendar`, Events query at/after cursor, cap 50),
  **Contacts** (`phone-contacts`, last-updated cursor), **Messages**
  (`phone-messages`, separate SMS/MMS row-id cursors, seeded to the
  current max — no historical dump), **Call Log** (`phone-calllog`,
  row-id cursor), **Dialer** (`phone-dialer`, TelephonyCallback
  registered only while ON — platform limit: the API-35 listener
  delivers state only, so `number` is currently `""`), and
  **Health Connect LIVE** in `HealthPush` — the android-35 platform
  jar already carries the framework HC change-log APIs, so no new
  dependency; one token for Sleep/Steps/HeartRate/Exercise, 15-min
  throttle, token stored only on 2xx, and no HC permissions →
  `last_error` set loud (verified live in the first report).
  Universal rules hold: toggle OFF = unregistered / not read / not
  pushed; cursors advance only on PushClient 2xx; failures land in
  the channel `last_error` + BridgeLog. **No Worker change** — the
  v1.6 sanitizer already accepts these sources. APK
  `app/Muse-Device-Assistance-1.7.0.apk`, 5,716,052 bytes,
  SHA-256
  `89147ee36961e139a95f178f7a424a6fa433def55322daec35dc7768f1e1b5bd`,
  same signing cert; build guards + ShellAllowlist gate tests pass.
  Installed in place (`install -r`, lastUpdateTime 2026-11-09
  10:10:55 EST); pairing, self-test, voice state, notification +
  accessibility grants all survived; newest exit is the PACKAGE
  UPDATED exit — no crashes. Post-install queue read-backs: dialer
  pushed its live registration event, calendar pushed its first
  sync (50 items, the cycle cap), messages/call-log/contacts empty
  (cursor seeding), health empty with the permissions `last_error`.
  **Channel state (corrected 2026-11-09 — supersedes the
  install-time reading in the v1.7 execution doc): Jonathan
  flipped ALL channels ON in-app on 2026-11-09 (Notifications
  ~10:04 EST, live-verified pushing; the rest confirmed by him
  in chat 10:23 EST, and the install-verification report's
  all-`on:true` read was his flips, not a glitch). The one
  exception is Health: he turned it back OFF ~10:27 EST by
  choice — the Health Connect connector already owns health
  data, so the DA channel was redundant duplication. Final
  state: every channel ON except Health. Phase 2 stays
  DISARMED; no macro was disabled by Muse.**
- **v1.8.0 (versionCode 17) built + deployed + installed
  2026-11-09** — the Phase 2 expansion (record:
  `docs/v1.8-phase2-expansion-2026-11-09.md`). `Actuation`
  generalized from night-only to **all four house modes**
  (home/away/night/morning) under the unchanged gates: Jonathan's
  in-app ARM switch, a linked routine per mode, a fresh
  parse-verified drift verdict, one fire per desired seq per
  step. Multi-step plans sequence across cycles — the Away latch
  is toggled OFF as its own verified step before the target
  fires, never fired over; the drifted-latch ON-then-OFF clear
  stays un-automated (recorded as blocked). Every cycle now
  records **shadow evidence** (latest decision, last fire with
  its verified outcome — verified / not_engaged / superseded —
  and a capped decision history), carried in every report as a
  new `actuation` object (the mode-sync Worker gained the
  sanitizer passthrough, deployed the same handling,
  preserve-bindings, HTTP 200) — the parity record for retiring
  MacroDroid Mode Poll (tracked: goal_2b6213617252). Disarmed
  behavior is byte-for-byte the old shadow: decisions record as
  `would_fire`, nothing fires. **Nothing was armed, linked, or
  toggled by this build.** APK
  `app/Muse-Device-Assistance-1.8.0.apk`, 5,720,148 bytes,
  SHA-256
  `f338f956e471a4d569ef973231a288c9e3edff0f6179afa8a3dce372f3870c1a`,
  same signing cert; build guards + ShellAllowlist gate tests
  pass (86 checks, ALL_PASS). Installed in place (`install -r`,
  lastUpdateTime 2026-11-09 10:27:55 EST); BridgeService
  foreground (foregroundId=1), notification + accessibility
  grants survived, no crash exits (newest exit is the install
  kill). **Verification caveat:** the fresh-report read-back
  (in_sync + `actuation` + push states) is pending the
  Cloudflare account KV daily write cap resetting at 00:00 UTC
  2026-11-10 — the cap (API error 10048) was hit ~15:18Z
  2026-11-09 by the day's push volume and makes every KV-writing
  Worker handler throw while reads stay live; the deployed
  Worker code was verified end-to-end locally (report POST →
  200, `actuation` stored field-for-field). The app keeps
  cycling and reporting; the first post-reset report carries
  the evidence. Channel state at install: all ON except Health
  (OFF by Jonathan's choice ~10:27 EST — see the v1.7 bullet's
  correction).
- minSdk 29 / targetSdk 35. Framework-only app code, raw
  javac/d8/aapt2 build (`cd app && ./build.sh`); the build **fails** if
  any app class is missing from the dex or the dex references any
  `androidx` class.
- Signing cert SHA-256
  `4dcb45fa69b2d82ffad68f877ab491b29d989188b09bcad55f3578906d477236`
  — the same cert for every version, so upgrades install over ADB in
  place. The keystore is local only (`app/keystore/`), never committed.
- Components (from `app/AndroidManifest.xml`): `MainActivity`
  (exported launcher UI), `GroundTruthListener`
  (NotificationListenerService, `BIND_NOTIFICATION_LISTENER_SERVICE`),
  `BridgeService` (foreground, `specialUse` since v1.4.2 — `dataSync`
  before, whose platform time budget crash-looped it),
  `BootReceiver` (`BOOT_COMPLETED`). There is **no documented Binder,
  ContentProvider, or exported-activity IPC surface for Muse to call
  into the app** — Muse interacts through the Worker reports, the
  on-device UI, and the ADB lane below, nothing else.

## The facts that shape everything

- Samsung gates every programmatic mode surface in Modes and Routines
  (`READ/WRITE_MODE_INFO`, `EXECUTE_ACTION`, the
  `ModeInfoContentProvider`) behind `signatureOrSystem` permissions no
  owner-built app can hold (REA evidence on Routines 5.0.01.52 and
  5.1.03.1). A MacroDroid *replacement* is therefore impossible.
  **Samsung Routines stays the actuator. MacroDroid keeps its non-mode
  jobs** (spoken announcements and the rest of the phone-automations
  surface). The bridge owns truth + verification + reconciliation.
- MacroDroid's command path is a third-party cloud relay + FCM and its
  "ack" fires because the macro ran — unconditional by construction.
  The bridge's ack is **true only when observed state matches desired
  state**. Never treat a drift or unknown report as a success.
  Since v1.40.0 the plan executes on-device; never treat a plan
  as executed without the report's actuation evidence — the
  `decision` and the `last_fire` outcome in the following
  reports are the only proof a step fired and verified.
- Ground truth (v1.48.0 census; SOLE source since v1.49.0):
  the current Mode is read on-device from Settings.Global
  (`mode_display_name` / `mode_enabled` — the system's own
  scalar), and the running-routines list from the Modes and
  Routines app's per-routine ongoing notifications (channel
  `routine_channel_id`), rebuilt on listener connect and on
  every Routines notification posted/removed. The census is
  complete by construction — no truncated "A, B, or N others" —
  and NO routine is fired to refresh it. v1.49.0 (Jonathan's
  order, 2026-12-05) removed the Device Status dump path
  ENTIRELY: DumpParser is deleted, the `status_full`
  RoutineFirer key + allowlist entry are gone (a routine_fire
  status_full attempt is refused typed, `refused: needs
  <routine-key>` — live-proven on the Fold8), the dump Store
  keys and the census-vs-dump shadow machinery are deleted,
  and reports carry `observed.source` = "census" with no shadow
  field. There is no fallback: census unavailable = verdict
  unknown (fail-closed). The HA automation that fired
  status_full every 10 min (fold_8_mode_sync_ground_truth_refresh)
  was removed the same day. Jonathan's on-device "Device status
  full" Samsung routine is his to delete; the app never touches
  it. Evidence + design: `docs/census-inventory-2026-12-05.md`;
  records: `docs/v1.48.0-census-ground-truth-2026-12-05.md`,
  `docs/v1.49.0-status-full-removed-2026-12-05.md`.
- Ground truth older than **30 minutes is stale evidence** — the
  reconciler returns `unknown` until fresh ground truth lands, no
  matter how clean the old reading looks. While the listener is
  live the census is event-fresh and the bridge cycle re-reads
  the Settings mode every 60 s (10-min quiet-window
  re-confirmation of the timestamp).

## How the bridge works (what Muse is reading)

**Bridge loop (`BridgeService`).** A 60-second foreground-service
cycle: tick the ADB bridge, tick the Tailscale guard, fetch desired
state from the relay, evaluate the reconciler, pass the verdict to
the actuation gate, then report — on any change, and as a heartbeat at
least every 15 minutes. Restarts on boot if it was left enabled
(`service_on`). **Silence is itself a signal:** if reports stop, the
bridge service, battery exemption, or notification access is the
suspect — investigate, don't assume a mode state. Force-stop kills it
until a manual relaunch (platform design, same as MacroDroid).

**Relay channel (`RelayClient`)** — the box device relay, no
third-party service. (Renamed from `WorkerClient` in v1.39.0,
2026-12-01: the mode-sync Cloudflare Worker this class originally
spoke to was retired 2026-11-29, its routes deleted.) Since the
2026-11-09 transport cut the app is relay-only — its configured
base (entered on-device under "Relay settings") is the box device
relay, `RelayClient` polls the relay for everything (mode-state,
report POST, command channel; handlers ported verbatim from the
Worker), and the Worker's `phonebridge:report` KV copy is frozen
at 2026-11-10. The contract below is the wire shape both sides
still speak; the live counterparty is the relay, never the
Worker — see the device-assistance CONNECTOR.md Transport status
closing note.)

- `GET {base}/mode-state?secret=…` → consumes only
  `desired {mode, seq}` (the existing mode-sync Worker shape). House
  modes: `home | night | morning | away`.
- `POST {base}/phone-bridge/report?secret=…` →
  `{device:"phone-bridge", kind:"change"|"heartbeat"|"manual", ts,
  observed, desired, verdict, ack, plan, status, adb, tailscale}`
  where `ack` is true **only** when `verdict` is `in_sync`. The
  box relay's sanitizer keeps the report as its `phonebridge:report`
  store record (documented in
  `docs/tailscale-guardian-2026-11-03.md`) — that report is Muse's
  normal server-side read of bridge state.
- The relay **secret is entered on-device in the app's setup screen
  and stored only in the app's private preferences** (prefs file
  `bridge`). No secret is hardcoded in source or shipped in the APK,
  and it is never written to the log. Never extract, quote, or log it.

**Ground truth and the resolved mode (`GroundTruthListener`,
`Reconciler`, v1.2.0).** Reports carry both `observed.raw_mode`
(dump field 1, the Samsung Mode name) and `observed.mode` (resolved).
Resolution: field 1 wins when it names a real Mode ("At Home"
canonicalizes to "Home"); when field 1 is `"None"`, the running list
(field 2) resolves the mode — "At Home"/"Switch Home" → Home,
"Sleep" → Sleep, "Morning" → Morning — because on this phone the house
modes are largely routine-held. The **Away latch never resolves a
mode**: a latch is not an engagement. Full evidence:
`docs/phase1-calibration-2026-11-03.md`.

**Reconciler verdicts:** `in_sync | drift | unknown`, plus a `plan`
string when drifted. Jonathan's rules, encoded literally: matched
Modes clear each other (fire the target directly); Away is a routine
latch, not a Mode (toggle it off before a non-away target, never
blind); a mode active without its switch routine running is a drifted
latch (toggle on→off to clear, then start the target). Since
v1.40.0 the plan also executes — one verified step per bridge
cycle (see the Phase 2 section's v1.40.0 note).

**Status set (`StatusProducer`, in every report's `status` object):**
`battery_pct`, `charging`, `power_save` (**boolean only**),
`screen_on`, `battery_unrestricted`, `ringer`
(silent/vibrate/sound), `network` (wifi/cellular/ethernet/none),
`storage_total_gb`, `storage_free_gb`, `ts`. Known partial: Samsung's
power-saving *tier* (Standard vs Maximum) has **no stock API** — do
not claim a tier from this app; the tier is unverified here.

**On-device log (`BridgeLog`).** Append-only file `bridge-log.txt` in
the app's private files dir, capped at 2,000 lines; the UI shows the
latest 40. Kinds include `SERVICE`, `WORKER`, `RECONCILE`,
`GROUND_TRUTH`, `PARSE_FAIL`, `ADB_HEAL`, `ADB_DISC`, `ADB_ENDPOINT`,
`TS_GUARD`, `ACT`, `LINK`, `PROBE`, `SETUP`, `BOOT`. A direct
off-device read of that file is **not documented** in the repo — read
it through the app's log tail unless a lane is verified live.

**Phase 0 probe (read-only, UI button).** Reports the installed Modes
and Routines version; attempts the `RoutineInfoProvider` query and
records the result (expect `SecurityException` on 5.1.x); checks
`RoutineLaunchActivity` presence/exported state; reports MacroDroid's
version and whether the bridge holds notification-listener access.
The probe never fires a routine and never changes a mode.

## ADB bridge — discovery + self-heal (v1.1.0)

Why it exists: the VM-side ADB channel's killers were all phone-side —
the wireless-debugging pairing lapsed on toggles, the adbd port changed
(41531 → 40983) so stored-port consumers dialed a dead endpoint, and
every recovery needed manual phone-side steps.

- **Discovery (`AdbBridge`):** wireless debugging advertises
  `_adb-tls-connect._tcp` (and `_adb-tls-pairing._tcp` while a pairing
  window is open) over mDNS. The app discovers both via `NsdManager`
  (multicast lock held), resolves them to host:port, flags the endpoint
  whose host is the phone's own Wi-Fi address, stores it, and includes
  it in every Worker report. An endpoint **change** is a first-class
  log event (`ADB_ENDPOINT`).
- **Report shape (`adb` object):** `{wireless_debugging,
  secure_settings_granted, self_heal_armed, endpoint, endpoint_at,
  pairing_open, wifi_ip, endpoints[]}`.
- **Consuming the endpoint:** mDNS reports the Wi-Fi LAN address; the
  VM reaches the phone on its **tailnet** address. Consumers take the
  **reported port** and dial the tailnet host — `adb-ensure.sh` already
  does exactly this (hardened 2026-11-03, per the calibration doc).
  Never dial a stale stored port; a changed port is normal, not a
  failure. adb-ensure (fixed 2026-12-13) reads the endpoint from the
  per-device HA report (`?device=phone-6e38847f` is required; without
  it HA returns the frozen legacy report) and forwards on a fresh
  ephemeral local port with one retry on another fresh port, shell-
  verified before printing the serial. The old fixed local forward
  port (14253) wedged as a permanent offline transport; never
  resurrect a fixed local port.
- **PC ADB lane is PRIMARY and persistent (2026-11-21, Jonathan's
  order "find a way to persist adb connection without having to do
  this again"):** Jonathan's PC was paired to the phone's wireless
  debugging on 2026-11-21 (guid adb-R5CWC22T1CX-cFfpBs) and its adb
  server auto-connects via mDNS (`adb-R5CWC22T1CX-cFfpBs._adb-tls-connect._tcp`)
  whenever wireless debugging is on, whatever port adbd rotates to.
  Drive it through the PC gadget's system.run:
  `C:\Users\jonat\platform-tools\adb.exe -s 192.168.1.153:<port>`
  (get the current connect port from `adb mdns services` on the PC or
  the DA report's connect endpoint; the mDNS serial also works as -s).
  The VM's own pairing LAPSED (diagnosed 2026-11-21: the live connect
  port rejected the VM key; the pairing port answered "offline" to
  connect attempts, which is how the two ports got confused for an
  evening: in the DA report's endpoints list and in mDNS, the
  `_adb-tls-pairing` port is NOT a connect endpoint, and dialing it
  proves nothing about the connect port). Pairing codes are
  single-shot and the pairing port rotates with every dialog open;
  a failed pair attempt burns the code. The VM forwarder lane
  (adb-ensure.sh) is fallback only until the VM is re-paired.
  Proven on this lane 2026-11-21: DA v1.30.1 install -r (Success,
  versionCode 42) and the voicemail component-gate read-back.
- **Self-heal:** if the app holds `WRITE_SECURE_SETTINGS`, it
  re-enables wireless debugging (`Settings.Global adb_wifi_enabled`)
  whenever a bridge cycle finds it off. The grant is one-time, done
  while ADB is up:
  `adb shell pm grant com.jonathancruzate.metamusedeviceassistance android.permission.WRITE_SECURE_SETTINGS`.
  Heals are logged (`ADB_HEAL`) and reported. A UI checkbox can disarm
  self-heal (**default ON**, separate from the Phase 2 arm switch).
  Without the grant, the app logs the need at most every 6 hours and
  surfaces it on the status screen. This class never touches
  pairing; since v1.53.0 its only ADB connection is the bounded,
  unauthenticated CNXN probe handshake against the phone's own
  Wi-Fi endpoint (closed before TLS/auth).
- **Wireless-debugging auto-cycle + probe + explicit `adb_cycle`
  (v1.53.0, Jonathan's report 2026-12-13; installed + live-proven
  on the Fold8 the same day):** v1.52's stale-endpoint cycle had
  NEVER fired (`adb.cycle.total` 0) because of four flaws, all
  fixed: (1) `cycleGate` vetoed on `loopback_alive`, and LoopbackAdb
  is connected in the normal state since v1.43, so the cycle was
  blocked exactly when needed; loopback state is no longer a gate
  input. (2) Pairing mDNS resolves refreshed `endpoint_at`, masking
  a stale connect endpoint; `endpoint_at` is connect-only now.
  (3) Nothing tested the Wi-Fi endpoint and no command could
  request a cycle. (4) The Store `update_stage` stays `"installing"`
  after a self_update lands (report reconciles it, Store does not),
  so the gates read every later cycle as update-blocked forever;
  `updateInstalling` now reconciles like the report. Three triggers
  fire the same cycle (write `adb_wifi_enabled` 0, 20 s off-hold,
  re-enable, 10 min fresh-endpoint verify window): **A. stale
  advertisement** (`endpoint_at` >15 min stale continuously 3 min,
  endpoint host == current Wi-Fi IP, suppressed by a fresh
  successful probe, which proves the listener alive); **B. probe
  failure** (the active probe, one bounded unauthenticated CNXN
  handshake per tick against `wifi_ip:connect_port`, STLS/AUTH/CNXN
  = alive, fails 3+ times spanning 3+ min against the current
  endpoint, even when `endpoint_at` is fresh and loopback alive);
  **C. explicit `adb_cycle`** native template (zero args, HA
  enqueue; bypasses freshness/loopback/shell-quiet/Wi-Fi, still
  respects grant/armed/update-installing/in-progress/episode cap/
  10 min min-interval, typed refusals). Shared protections: max 3
  automatic cycles per 6 h, backoff 30/60/120 min, Wi-Fi only for
  automatic triggers, no shell command in the last 5 min, never
  during a real self_update install, fail-closed without grant or
  when disarmed. State rides in `adb.cycle` + `adb.probe`; events
  log as `ADB_HEAL`. **When external ADB is dead, enqueue
  `adb_cycle`; never ask Jonathan to manually toggle wireless
  debugging.** Live proof 2026-12-13: explicit cycle 12:50:54 PM ET,
  endpoint 192.168.1.192:35877 -> 192.168.1.192:40797,
  `recovered_fresh_endpoint`, probe stls ok, external ADB shell
  answered SM-F971U1 via adb-ensure. Record: project
  `docs/v1.53.0-adb-cycle-fix-2026-12-13.md`.
- **One-tap re-grant (v1.51.3, installed + proven live
  2026-12-11):** the app carries a **Grant secure settings**
  button (ADB bridge section of the status screen) that
  self-grants `WRITE_SECURE_SETTINGS` through its own paired
  loopback shell (`pm grant` over `LoopbackAdb.execute`, the
  self_update staging mechanism) and verifies by re-checking the
  permission before claiming success. Manual button only, no
  auto-grant. **Landed 2026-12-11:** the self_update enqueue was
  blocked on the agent side, so Jonathan sideloaded the
  chat-supplied APK and tapped the button; a fresh Fold8 report
  verified 1.51.3 / code 74 installed (from_code 73) with
  `secure_settings_granted: true` and `self_heal_armed: true`
  (paired, self-test green). The button is proven live, the
  long-open self-heal grant item is CLOSED, and the one-tap
  in-app grant is now the standard recovery whenever the grant
  is lost.

## Tailscale reviver (v1.3.2; supersedes the v1.3.1 guardian)

- **Detection, every 60 s cycle:** the tailnet is up iff some up,
  non-loopback interface holds a 100.64.0.0/10 address. Tailscale's
  battery-exemption state is read via `PowerManager` — detect/report
  only; granting it is a user/shell action.
- **Revive:** on the first down cycle of an episode, launch Tailscale's
  main activity immediately; retries at 2 / 5 / 15 / then every
  30 minutes. Background activity starts are restricted, so attempts
  are best-effort and every attempt is logged (`TS_GUARD`). After
  5 minutes down, **one** tappable "Tailscale is down" notification
  per episode (a tap is never background-restricted); it clears on
  recovery, and the episode's down-duration is logged.
- **Report shape (`tailscale` object):** `{installed, up, ip,
  battery_exempt, reviver_armed, down_since, down_count,
  last_recovered_ms}`. Muse reads tailnet presence from this object
  instead of inferring it from failed connects minutes later.
- **v1.3.1's always-on assertion is gone — do not revive the claim.**
  v1.3.1 wrote `Settings.Secure always_on_vpn_app` every cycle; the
  live test failed (Settings still showed Always-on OFF after ~12 min;
  Jonathan switched it on manually). The only programmatic always-on
  read/write is `DevicePolicyManager.get/setAlwaysOnVpnPackage`,
  restricted to device-owner / profile-owner apps. The OS always-on
  toggle is **user-owned** and complementary; the reviver never claims
  to control it. Full record: `docs/tailscale-reviver-2026-11-03.md`
  (the guardian design it supersedes:
  `docs/tailscale-guardian-2026-11-03.md`).

## Phase 2 actuation — shipped DISARMED (v1.3.0 machinery; all house modes since v1.8.0)

**v1.40.0 (2026-12-02) — actuation is LIVE again, rebuilt on the
v1.35 RoutineFirer.** At Jonathan's order ("Muse device
Assistance should not be in shadow mode anymore") the shadow era
ended: a new `Actuation` engine executes the Reconciler's plan —
one verified step per 60s bridge cycle, in the plan's own order
(drifted-latch ON then OFF across cycles, Away-latch OFF as its
own step, then the target mode's routine), behind fail-closed
gates (fresh <30 min parse-ok ground truth; desired unchanged
since the plan was made — the plan is computed once per desired
seq and persisted, and completed steps never repeat for a seq;
the step's routine linked, else typed blocked; a step whose
effect is already observed advances without firing; every fire
verified against the next fresh ground truth and resolved
verified / not_engaged (3 verify cycles, then the plan blocks
for that seq — never blind-retried) / superseded / blocked).
There is **no arm switch**: the app is armed by design, and the
server side stands down in the same cutover (mode-sync.sh
`PHONE_ACTUATOR=reconciler`; the default flip is held until the
Fold8's first v1.40.0 report verifies — see the build record), so
the app is the single phone-mode writer. The v1.3–v1.8 machinery
described in this section is HISTORY (removed in v1.23.0); the
v1.40 engine is a new implementation of the same discipline on
the capture-based firer. Record:
`docs/v1.40-actuation-live-2026-12-02.md`.

The first rung of replacing MacroDroid's mode macros: the bridge can
fire a routine itself — behind gates, **OFF by default**. v1.3.0
shipped it night-only; **v1.8.0 (2026-11-09) generalized the gate to
all four house modes** (home/away/night/morning) with the same
discipline, and added per-cycle shadow evidence to every report
(see the gate bullet below). The shipped state was verified disarmed
at v1.3.0 install: `armed=false` and no routines linked, so no fire
was possible. The current on-device armed/linked state is
**unverified from the repo alone** — since v1.8.0 it is readable
from the report's `actuation` object (`armed`, per-mode `linked`
names) or the app's Phase 2 section; read one of those before
assuming it; never assume it changed, and never assume it didn't.

- **Firing is capture-based (`RoutineFirer`).** The
  `RoutineLaunchActivity` extras contract was never decompiled, so the
  app **never hand-builds intents**. Linking runs Samsung's own
  `CREATE_SHORTCUT` picker once per routine (verified resolvable on
  Routines 5.1.02.9:
  `com.samsung.android.app.routines/.ui.shortcut.ShortcutCreationActivity`)
  and stores the minted launch intent (URI form) in on-device prefs
  only; firing replays exactly that intent. If the picker returns no
  shortcut intent, linking logs loudly and Phase 2 stops there.
- **Actuation gate (`Actuation`, v1.8.0 scope) — fires only when
  ALL hold:** the UI arm switch is ON (Store `act_armed`, **default
  OFF**) · desired is a house mode (home/away/night/morning) ·
  verdict is `drift` on a fresh, parse-verified dump · that step
  has not already been fired for this desired `seq` (once per seq
  per step) · the routine for the step's mode is linked. Multi-step
  plans sequence across cycles, one fire per cycle, each step
  verified against a fresh dump before the next: a running Away
  latch is toggled OFF first (its own once-per-seq fire) and the
  target fires only once a fresh dump shows the latch gone — never
  fired over a held latch, and a latch that survives its toggle on
  a fresh dump **blocks** the sequence (recorded, throttled log).
  The drifted-latch clear (mode reads active, its switch routine
  not running) is two blind toggles and stays **un-automated** —
  recorded as a blocked decision. A fire that fails to engage
  resolves its outcome to `not_engaged` (fresh dump, still drift)
  and is **never auto-retried for the same sequence**. (v1.3.0's
  original scope was night-only with the Away latch blocking
  outright; the gates above supersede it.)
- **Actuation evidence (v1.8.0 origin; live form since
  v1.40.0, in every report's `actuation` object):** `armed`
  (true by design since v1.40.0 — no arm switch), `linked`
  (routine name per mode, `""` = not linked), `decision` — the
  latest cycle's decision `{seq, desired, observed, verdict,
  armed, action, step, target, routine, reason}` where action ∈
  none / fired / awaiting_verify / blocked (v1.23–v1.39 builds
  sent the same object under the key `shadow`, with action
  `would_fire` while disarmed; the relay sanitizer accepts the
  legacy key on read and stores `decision`) — `last_fire` with
  its outcome (pending / verified / not_engaged / superseded /
  blocked), and a capped `history` of decision changes. This is
  the execution record: a step counts as done only when its
  outcome here says so.
- **Gates to live firing, in order** (runbook:
  `docs/phase2-actuation-2026-11-03.md`): (1) **Link Night — Jonathan,
  at the phone** (~30 s: "Link routine: Night (Switch Sleep mode)" →
  pick the Switch Sleep routine in Samsung's picker), then one
  "Test fire: Night routine" so Sleep visibly engages; (2)
  **shadow-diff nights** — bridge verdicts ride alongside the incumbent
  system for several nights and must agree with the census; (3)
  **Arm — Jonathan, in the app** (the Phase 2 arm checkbox). From that
  moment the bridge fires Night on drift, once per Worker request,
  verified by the following dump. MacroDroid's mode macros stay
  installed and untouched the whole time — **unarming (one checkbox)
  is the full rollback**, and the macros remain the fallback for a
  month per the investigation plan.
  **v1.8.0 addendum (2026-11-09):** the same gate order now applies
  per mode — link each mode's routine (all four link buttons already
  exist in the Phase 2 section), let the shadow evidence in the
  report's `actuation` object accumulate across real mode changes
  (goal_2b6213617252), and the one ARM checkbox covers every linked
  mode. Nothing about the order changes: link → shadow-diff → arm,
  all Jonathan's in-app acts.

## How Muse interacts — the lanes

**Install / upgrade (ADB lane).** Build with `cd app && ./build.sh`,
then install the versioned APK over ADB in place (same signing cert —
no uninstall, prefs and links survive). Verify the phone actually runs
the new build by read-back before assuming it (the repo's pattern is
dumpsys-verified versionCode: v1.2.0 recorded versionCode 3, v1.3.0
versionCode 4; current build is versionCode 6). A chat-delivered APK
can sit uninstalled — v1.3.1 shipped that way when the ADB lane was
down — so a version claim without a read-back is unverified. One-time
grants/setup while ADB is up: the `WRITE_SECURE_SETTINGS` grant above,
notification-listener access, and unrestricted battery (Samsung Device
Care is the known killer; parity with MacroDroid).

**On-device setup (Jonathan / UI, from the README).** Install → open
**Muse Device Assistance** → **Run Phase 0 probe** → **Grant notification
access** → **Allow unrestricted battery** → enter the Worker base URL
and mode-state secret on-device → **Save worker settings** → **Start
bridge**. Useful UI controls Muse may direct Jonathan to, or read
state from: **Refresh status** (ground truth vs desired, verdict,
plan, last-report HTTP code, battery-unrestricted state), **Sync now**
(fetch desired + post a `manual` report), **Rediscover ADB endpoint**,
the ADB self-heal checkbox, the Routine firing section (link
buttons, test-fire, linked status — the v1.3–v1.8 Phase 2 arm
checkbox is gone; since v1.40.0 actuation is live by design),
and the log tail. The foreground notification mirrors the live
line: observed mode · desired · verdict · `(actuation live)`
(v1.40.0 wording; v1.23–v1.39 builds read
`(shadow — observing only)`, the v1.3–v1.8 builds
`(Phase 2 ARMED)`).

**Checking state (Muse's read path, in order).**

1. **Latest relay report** (`phonebridge:report` in the box
   device relay's store — the app has been relay-only since the
   2026-11-09 transport cut; the mode-sync Worker KV copy is
   frozen at 2026-11-10 and must never be read as live):
   `observed.mode` + `raw_mode` + `running`, `desired
   {mode, seq}`, `verdict`, `ack`, `plan`, `status`, `adb`,
   `tailscale`, and the report's age/kind. A heartbeat older than
   ~15 minutes with no change report means the loop is silent — treat
   state as unknown and investigate the bridge, not the mode.
2. **On-device UI / log tail** (via Jonathan or a verified ADB/UI
   lane): ground truth timestamps, verdict/plan, ADB endpoint and
   grant state, actuation armed/linked state, and the `BridgeLog`
   tail for `PARSE_FAIL`, `ADB_HEAL`, `ACT`, and `TS_GUARD` lines.
3. **Over ADB when the lane is up:** installed version read-back, the
   one-time grant, and the CREATE_SHORTCUT resolvability check
   (`cmd package query-activities -a android.intent.action.CREATE_SHORTCUT`).
   ADB *reachability itself* should be diagnosed from the report's
   `adb` + `tailscale` objects first (fresh port, tailnet up/down) —
   that is what the bridge exists to tell you.

**Reading live context (2026-11-09).** When a decision needs what
Jonathan is doing *right now* — which channel to reach him on,
whether he can be interrupted, whether the phone can survive a heavy
task — read context in this order: (1) the latest Worker report
above (its age first: fresh is ~15 min heartbeat / 30 min ground
truth; older is **unknown state**, never act on it as current);
(2) if the decision turns on what he's doing on the phone, fire
`screen_foreground` through the Worker command channel — **singly**,
per the one-command-per-fetch rule — and read the result back
(foreground package/activity only, never screen content). A media
transport read (`media_volume_get` / session state) completes the
driving signature when navigation is in the foreground. The
**judgment rules that consume these reads** — channel choice,
interruptibility, pre-flight, phone-forgotten — live in the
`local-proactive-intervention` skill's **Context engine** section;
that section is their only home. This skill owns the fetch
mechanics; it does not restate the rules.

**Publishing desired state.** Muse's side of the contract is the
Worker's `desired {mode, seq}` (the mode-sync system owns publishing;
the bridge only consumes it and reports back). Bump `seq` for a new
request — Phase 2 fires at most once per `seq`, so a re-ask without a
new `seq` will never re-fire.

## Workflow use — when to use it, when not

**Use the bridge for:**

- **Mode truth and verified acks** in the mode-sync lanes: is the
  phone actually in the desired house mode, with an ack that means it?
- **Phone-state reads** that ride every report: battery/charging,
  power-save boolean, ringer, network, storage, screen — fresh to the
  last change/heartbeat report.
- **ADB lane recovery:** when ADB is unreachable, read the report's
  `adb.endpoint` port, `wireless_debugging`,
  `secure_settings_granted`, and `self_heal_armed` before any manual
  phone-side steps; expect the bridge's self-heal to have already
  re-enabled wireless debugging when the grant is in place. The
  voicemail borrow lane and other ADB consumers are downstream of
  this — a dead ADB lane is a bridge-report question first.
- **Tailnet presence:** read `tailscale.up` / `ip` / `down_since` /
  `down_count` / `last_recovered_ms` instead of inferring Tailscale's
  state from failed connects.

**Do NOT use it for:**

- The rest of the non-mode phone-automations surface MacroDroid
  still owns. For Muse-initiated spoken contact with Jonathan the
  bridge's own `voice_mode` module is now the live route (LIVE
  2026-11-08, see the voice section below); the MacroDroid speak
  branch is deprecated for that purpose — the bridge has no
  one-way TTS announcement surface of its own.
- Direct mode writes. There is no mode API here — outside armed
  Phase 2 night firing, the bridge observes, verifies, plans, and
  reports. A `plan` is a proposal, not an action taken.
- Power-saving **tier** decisions (Standard vs Maximum) — the app
  reports the boolean only; the tier lane lives elsewhere.
- Pairing or opening ADB connections from the app — v1.1 discovery
  never connects. (The in-app local shell, built in v1.4.0, was
  paired 2026-11-08 and is LIVE — see the version history; this
  bullet is about the discovery surface only.) Phase 3 (MacroDroid
  mode macros retired, mode-sync repointed to publish-and-converge)
  is **not in any shipped version**. Never present it as available.

## Device Assistance extension (roadmap — not built in any shipped version)

The renamed app is the engine for the **Device Assistance** connector:
Jonathan's direction (2026-11-03) is to extend it from bridge access
to full device control. The extension commands — launch an app by
name (Google Maps first), open a navigation intent, media
play/pause/skip and volume, flashlight, native Do Not Disturb, a
foreground-app read — are defined command-by-command in the connector
doc (`~/workspace/custom-connectors/custom.device-assistance/CONNECTOR.md`),
each marked EXTENSION until it ships. Their transport is this app's
command channel (built in v1.4.0, 2026-11-05: in-app pairing with
the phone's own wireless debugging, loopback ADB client, allowlisted
commands only, results over the existing Worker channel — awaiting
the pairing session before any of it is live, and the extension
verbs themselves remain unbuilt — v1.4.0's allowlist carries shell
templates only, no launch/intent/media/torch templates). App launches and
intents can also be executed on-device directly inside the app once a
command channel exists; either way the result is only real when a
Worker report or read-back verifies it. **Status update
2026-11-08: the extension pack shipped in v1.5.0 and every verb was
live-verified the same night (v1.5.1 current) — the paragraph above
is the pre-build roadmap framing, kept for the design rationale;
the version history and the voice section below carry the live
truth.** The extension does not change the Phase 2 gates:
actuation stays DISARMED unless Jonathan arms it in-app. Device-specific control is not core
scope either: per the plugin architecture (Jonathan, 2026-11-03),
this app is a slim host and device support plugs in as device
connectors registered against it — Galaxy Buds first (namespace
`buds`, its own plugin and connector), more devices later the same
way. The core never interprets device semantics.

### Voice-mode self-activation — LIVE (built v1.5.0; enabled by Jonathan and live-verified 2026-11-08)

An optional module for this app: the **accessibility trick from Muse
Voice Mode Shortcut / Muse for Android Auto**, folded in as a
Device Assistance capability. The app's accessibility service opens
Muse via `ACTION_ASSIST` (`com.facebook.aura`) — `hatch://voice` is
TrustedCaller-gated to Meta apps — and taps Muse's own voice button
(REA view-id candidates incl. `hatch_voice_button`, then exact
text/desc labels), toggling voice mode on/off with the state
persisted on-device. Purpose: Muse can turn voice mode on **itself,
contextually, to speak** — when Jonathan is walking, driving, or
otherwise hands-busy and a spoken exchange serves him better than
text — instead of voice mode only ever starting from his side-button
long-press or the widget.

- **THE VOICE PATH — canonical standing rule (Jonathan, live voice
  call 2026-11-11 ~02:47 EST — "this is working great"; reaffirming
  and extending the 2026-11-08 discretion grant below):** this app's
  `voice_mode` module is **THE way Muse talks to Jonathan by
  voice** — the standing default reach-him channel, used at Muse's
  own discretion whenever it needs to, not an exceptional measure.
  When Muse needs to speak to Jonathan, it self-activates a voice
  session here; it does not ask first and does not route around this
  path. The bounds are unchanged and bind every use: **speak first**
  on self-activation (below), **never while he is asleep / in Night
  mode**, never extend an exchange he has ended, never override a
  "stop" / "I'm good for now." Channel choice still reads live
  phone state first (fresh report; the checklist in the connector
  doc + the context-engine rules in `local-proactive-intervention`):
  phone in hand → voice here; **phone locked → still voice here**
  (the v1.19 unlock gate handles it — see VOICE CALL below);
  phone in a call → hold or chat; **Galaxy Buds connected +
  screen locked → ALWAYS voice here, never chat alone** (his
  order 2026-11-13 — a locked phone with buds in means a chat
  message is a message missed; the standing gates still win:
  asleep / Night mode and at-work stay never-speak); **phone
  OFFLINE / unreachable → Google Home broadcast, but only when
  he is home** (the 2026-11-13 routing rule, canonical in
  `~/workspace/automation-chats/notification-routing.md`);
  otherwise the agentring phone line is the fallback.
- **This path REPLACES the MacroDroid voice-mode mechanism
  (Jonathan, same call, 2026-11-11):** the legacy MacroDroid
  voice-mode toggle/shortcut lane and the MacroDroid `?do=speak`
  TTS route are **superseded** — Device Assistance `voice_mode` is
  the single voice path now. (The MacroDroid speak route was
  already deprecated in this path's favor on 2026-11-08; the
  standalone Muse Voice Mode Shortcut app survives only as
  Jonathan's own manual hardware switch — side button / Buds
  hold — and is no longer a lane Muse uses as its voice
  mechanism.) Replacement verified live before retirement:
  multiple successful voice sessions on 2026-11-08 and again on
  2026-11-11, including the call this order was given on.
  `local-phone-automations` and `local-muse-voice-mode-shortcut`
  carry the superseded markers; this skill is the canonical home
  of the rule.
- **Galaxy Buds rule (Jonathan, same call, 2026-11-11 ~02:48 EST —
  "if possible"):** when Muse detects Jonathan is **using his
  Galaxy Buds** (buds connected + worn), communicate with him
  **via voice mode** — buds-in is a voice-first signal: his ears
  are already in, so a voice session is the lowest-friction
  channel. Detection rides the Galaxy Buds connector status
  (`custom.galaxy-buds`: the plugin's status export — `connected`
  + `wearing` — via `buds status` / the mirrored export).
  **Detection confidence, stated honestly:** as of 2026-11-08 the
  SPP verbs (including the status read that reports `wearing`)
  were built but **not yet live-verified** — his Buds2 were
  disconnected for the whole verification run — so until a
  connected-buds run proves the status read, buds state counts as
  confirmed only when a fresh export actually shows connected +
  worn; when buds state can't be confirmed, fall back to the
  normal channel judgment (chat / the checklist) rather than
  assuming buds-in.
  **Update 2026-11-13:** the connected-buds run happened —
  `buds status` and `buds noise anc` / `ambient` / `off` are
  LIVE-VERIFIED (plugin v1.0.6; set commands confirm via the
  post-command EXTENDED_STATUS_UPDATED frame, byte [12] —
  this firmware sends no RESP/ACK). Detection confidence now
  rests on a proven read: a fresh export showing connected +
  worn is confirmed buds state (field-level caveats in the
  `local-galaxy-buds` skill).
- **Optional and off by default.** The module ships disabled; Jonathan
  enables it (and its accessibility service) in the app. Disabled
  means the capability does not exist, not that it is merely unused.
- **Ask-first rule (Jonathan's instruction, 2026-11-03) —
  SUPERSEDED 2026-11-08, kept as history:** before Muse
  self-activates voice mode in a context, Muse asks Jonathan first,
  briefly and in the moment, whether to use it — unless he has
  pre-approved that context class. One ask per context; a no means
  text-only for that context and no re-asking. Self-activation never
  extends an exchange he has ended, never overrides a "stop" / "I'm
  good for now," and never carries the hang-up-threat phrasing ("the
  call will end soon") — the bounded-exchange repair rules bind this
  feature first. **This ask-first-per-context rule no longer
  governs** — see the discretion grant below, Jonathan's latest word.
- **Discretion grant (Jonathan's standing rule, 2026-11-08 22:42
  EST — verbatim: "you now have control to speak to the user when
  you want at your discretion"):** Muse may self-activate voice
  mode at its own discretion to speak to Jonathan, without asking
  first per context. This supersedes the 2026-11-03 ask-first rule
  above. Sensible judgment still applies: not while he is asleep or
  in Night mode, not to extend an exchange he has ended, and never
  overriding a "stop" / "I'm good for now."
- **SPEAK-FIRST rule (Jonathan's bug report, 2026-11-08 23:06 EST,
  clarified 23:09 — scope: the Device Assistance `voice_mode` path
  only; the agentring phone line is separate and fine):** a
  self-activated voice session **is a call Muse placed to him**.
  When Muse opens one, Muse speaks first, immediately — a short
  opener saying it's me and why I'm calling — and the session must
  never sit open and silent waiting for him to talk. The chat side
  must never fire `voice_mode on` and then just continue by text as
  if nothing happened. **Worked example (the failure this rule
  exists to prevent):** on 2026-11-08 at 22:39 EST the parent agent
  fired `voice_mode on` (Worker `cmd-870e1b61`, result ok,
  "voice_mode=on dispatched"); the session opened on his phone and
  Muse stayed silent in it, continuing by text in chat instead.
  Jonathan confirmed the mechanism worked ("It worked") and then
  reported the bug in his own words: "when you call me you don't
  realize you call me on the phone and just stay silent." A
  verification fire counts the same way: if you open a session to
  test, either speak the opener like a real call or close it
  immediately — never leave a silent open session as a "test."
- **VOICE BRIDGE — required whenever a chat other than the main
  chat fires `voice_mode` (Jonathan's design, 2026-11-08 23:26
  EST; sharpened by him 23:27 EST: "It always goes to main
  chat."):** voice activation **always lands in the main chat** —
  the Muse app voice session attaches to the main conversation,
  not to the conversation of the chat that fired the command. So
  the Muse who owns that session is the main chat's Muse, who
  did not fire the command and cannot know why it was called
  (tonight's 23:21 EST test dispatched fine but reached Jonathan
  as "didn't work" — and the main chat had even told him, stale,
  that the toggle was still gated off). Procedure, every time:
  (1) fire `voice_mode on` singly; if the result says "already
  active, no-op," a session is genuinely on screen (v1.5.2
  reconciles the belief against the observed session UI before
  every op — the stale-belief no-op this step used to route
  around is fixed); only if that looks wrong anyway, clear it
  with `voice_mode off` and fire a fresh `on` as a fallback;
  (2) **immediately** send the
  bridge message **as a user-role message in the main chat
  thread** (relay format — e.g. "[Voice activation — Device
  Assistance] …", the same shape as the Shield TV voice-relay
  messages), stating that voice was just self-activated and
  when, why Muse is calling (the actual reason/context), and
  asking Muse to speak first now with a short opener.
  **Delivery form is decisive (Jonathan's finding, 2026-11-09
  00:04 EST — "you have to send a message as ME to
  yourself"):** an agent instruction via `chat.send_message`
  does **not** reach a running voice session — the voice loop
  is driven by the conversation's own messages, so the bridge
  only lands if it enters the thread **as Jonathan** (a
  user-turn relay message, automation origin labeled in the
  bracket, exactly like the Shield relay). Tonight's three
  `chat.send_message` bridges (submissions 795b8f69, 5415c330,
  884f25af) are the failed evidence. (3) the receiving (main
  chat) side speaks first in the session, per the SPEAK-FIRST
  rule. The bridge message is **not optional color — it is a
  required step** of every activation fired from any other chat;
  the only exception is when the firing chat **is** the main chat.
  **Evaluated and not available:** having the Device Assistance
  service activate voice inside the *current* (firing) chat
  instead — the assist intent opens the Muse assistant/main
  conversation, and there is no app-side route to target a
  specific side-chat conversation (deep links are
  TrustedCaller-gated); if that ever changes, the bridge step
  becomes unnecessary. **First live test (2026-11-08):**
  `voice_mode on` dispatched 23:26:34 EST (`cmd-6154e671`);
  bridge message sent to the main chat ~23:28 EST (submission
  795b8f69). Outcome pending Jonathan's confirmation.
- **THE PROVEN WORKFLOW — self-activated voice with bridge prime
  (LIVE-VERIFIED 2026-11-11 12:09–12:11 EST; Jonathan's verdict:
  "It worked, perfect"):** this is the exact sequence, and order
  + timing are the mechanism — every failed attempt on
  2026-11-10/11 broke one of these steps (bridge before voice,
  bridge after the session ended, bridge via chat tooling, or a
  prime truncated by the relay args cap).
  *Preconditions, from a fresh relay report:*
  `shell_bridge {paired:true, on:true, voice_enabled:true,
  voice_active:false}`, pending queue empty. Lane: the box
  device relay only —
  `~/workspace/cloudflare-workers/mode-sync/phone-bridge-cmd.sh`.
  Enqueue commands SINGLY, confirming each before the next.
  1. **Voice first — Muse starts it, never Jonathan.**
     `phone-bridge-cmd.sh enqueue voice_mode on`. Confirm the
     command record: state done, result ok, "voice_mode=on
     dispatched" (~200 ms). Proof: `cmd-22e8f628`, enqueued
     2026-11-11T17:09:49Z.
  2. **Wait ~10 seconds** for the session UI to connect. In
     that window the PiP return step runs on its own: the
     service relaunches the foreground app recorded before the
     assist launch (aura / this app / the launcher skipped) —
     that IS the "back to the previous app" step; leaving aura
     triggers the session's auto-PiP, so the session floats
     over his app — or `GLOBAL_ACTION_HOME` fires when nothing
     returnable was recorded.
  3. **Then the bridge — as Jonathan, via Device Assistance.**
     `phone-bridge-cmd.sh enqueue voice_bridge <prime>` while
     the session is LIVE — not before it starts, not after it
     ends. Confirm: state done, ok, "voice_bridge queued
     (NN chars)" with NN = the prime's FULL length. The hunt
     (~17 s) brings Muse forward, types the prime into the
     conversation composer, and taps Send — a genuine user
     turn from his own app, in the conversation open on the
     phone. The live session picks that turn up and Muse
     speaks first, per SPEAK-FIRST.
  4. **Prime form — SHORT, inside the relay args cap (§27):**
     the relay slices args at `CMD_MAX_ARGS = 16`, each arg
     <=256 chars, and the app gate bans `'` `"` `` ` `` `\`
     and control characters. A long word-per-arg prime is
     silently truncated at 16 words — the 85–99-char fragments
     of the failed trials. Two proven forms: (a) a short prime
     of <=16 words, word-per-arg — the 2026-11-11 proof prime,
     15 words / 78 chars, queued in full (`cmd-4c6fd0ab`,
     enqueued 17:10:12Z): "Voice bridge test. Voice mode is
     on. This was typed as me. Speak first please."; (b) a
     longer prime packed into a few quoted phrase args
     (<=16 args total, each <=256 chars, no banned chars) —
     §27's 553-char proof. In real use, put the actual reason
     for the call in the prime, same form.
  5. **Verify from records, not vibes:** both command records
     done/ok with the full-length queue ack; the bridge
     message visible as a genuine user turn in the
     conversation; Jonathan's on-screen report (session heard,
     landed back in his previous app / PiP floating). A
     `screen_foreground` probe fired right after the bridge
     can catch the hunt's Muse launch window
     (`AuraWidgetLaunchActivity`) — it neither proves nor
     disproves the PiP landing.
- **VOICE CALL — the single combined fire (CANONICAL since
  2026-11-13; Jonathan's design orders 2026-11-11 12:16–12:19
  EST, live-verified end-to-end on a locked phone 2026-11-13
  03:12–03:21 EST, his verdict: "it worked"; DIRECT PAYLOAD
  since v1.50.0, 2026-12-08, Jonathan's order):** the two-command
  workflow above is superseded as the default by ONE command —
  `phone-bridge-cmd.sh enqueue voice_call <payload as quoted
  phrase args>` → `VoiceBridge.executeCombined(ctx, payload)`.
  One fire runs the whole sequence in the only order that
  works: voice launch → the payload itself typed **as Jonathan**
  once the session is observably CONNECTED → session speaks
  first from the payload → return to his previous app with the
  session floating. The mechanics that make it reliable, each
  one bought with a failed live attempt on 2026-11-11/12:
  * **Direct payload (v1.50.0, CANONICAL):** the semantic
    payload rides the `voice_call` command itself, as quoted
    phrase args. The gate (`ShellAllowlist.checkVoiceCall`,
    shared with `voice_bridge`) joins the args with single
    spaces; each arg 1..256 chars, joined total at most 2000
    chars, no control characters and no " ' ` \ characters.
    Write the payload for the ear: what to tell him and why, in
    the words the session should open with. The command result
    confirms the injection ("voice_call dispatched (voice,
    payload NNN chars, then return)"). A `voice_call` fired
    with ZERO args still works as the legacy fallback: the app
    types the fixed marker (`VoiceBridge.VOICE_CONTEXT_MARKER`:
    "This was fired by voice mode. Stay quiet until you read
    the voice context, then speak first.") — existing no-arg
    firers keep working, but new fires carry the payload.
  * **Operative fire procedure (2026-12-12):** how a voice
    call is actually fired lives in the "Firing a voice call
    (canonical, self-contained)" section of the
    `local-muse-device-assistance` skill (HA service
    `muse_device_assistance.enqueue_command`, device
    `phone-6e38847f`, direct payload). That section is the
    operative source; the mechanics recorded in this project
    document are design history.
  * **Payload protocol v2 is RETIRED (2026-12-08):** the old
    prep — write the payload into `~/workspace/voice_context.md`
    AND send it to the main chat via `chat.send_message` before
    firing — is no longer performed. It existed because the
    typed turn could only be the fixed marker (and the file
    alone was never reliable: on 2026-11-11, attempt 6, the
    session's reads of the file tripped the runtime's
    prompt-injection safety check). `voice_context.md` is kept
    as audit history only; do not write it for new fires.
  * **Speak first MEANS speaking the payload (Jonathan's
    order, 2026-12-07, after the nightly health check-in call
    that night opened wrong):** the session's first spoken
    words are the payload's own substance — it opens with what
    the call is about, in the payload's own framing, and if
    the payload carries an opening line or a script, it speaks
    that. A meta acknowledgment that the context was read is
    banned as an opener: the line used on 2026-12-07 ("Okay,
    I'm here and I've checked the voice context. I'm staying
    with you now, so what's on your mind?") wasted the
    speak-first turn and dropped the payload's script entirely.
    The context replaces the generic opener, never follows it.
  * **Prompt waits for CONNECTED, not for UI (v1.17):** the
    bridge hunt holds until `hatch-voice-call-connected` is
    observed on 2 consecutive polls — the generic session-UI
    probe renders on the CONNECTING screen and released the
    prompt (and the return) seconds before the session was
    truly live, twice (attempts 2–3, 5). `schedulePipAttempt()`
    itself refuses to run while a combined call is pending —
    the return has exactly one release (`onMarkerResolved` or
    the 50 s watchdog), so no path can float him back before
    the prompt is sent (his order: "Prompt first then back to
    last app").
  * **Stage-then-send (v1.50.1):** the paste no longer waits
    for the connect (Jonathan, 2026-12-08: "it takes too long
    for the injection package to paste the context"). While
    the bridge hunt holds for CONNECTED it stages the payload
    into the Muse composer (SET_TEXT, no Send tap — nothing
    can deliver early) as soon as the composer is reachable,
    on a tightened 200 ms hold poll (still 2 consecutive
    CONNECTED polls, ~400 ms sustained). When the hold
    releases, the send phase only verifies the composer still
    holds the payload (re-setting it if the session cleared
    it) and taps Send, retrying at 250 ms. If staging never
    landed, the send phase is the old combined set + send.
    The 30 s fallback, 20 s dwell, and return ordering are
    unchanged. Record: project
    `docs/v1.50.1-injection-latency-2026-12-08.md`.
  * **Send-tap fix (v1.51.1; assigned as v1.50.2, renumbered
    because v1.51.0/71 already existed):** on the 2026-12-09
    live test, the staged payload's Send tap never landed
    until Jonathan tapped into another side chat. Diagnosis
    (from the code): the send phase took the first Muse
    window from `getWindows()` with no active-window or
    visibility check, and `clickNode`'s ACTION_CLICK is
    refused on a Send node whose window is not the active one
    under the live voice session — silently, on every 250 ms
    retry (SET_TEXT staging needs neither, which is why
    staging worked while the send hung). Fix, in order:
    (1) foreground first — a combined fire's send phase
    brings Muse forward via `launchAuraMain` when no Muse
    window is active (window state only, never geometry);
    (2) gesture-tap fallback — on ACTION_CLICK refusal,
    `dispatchGesture` taps the Send node's LIVE
    `getBoundsInScreen` center, re-read on every attempt, so
    it holds at any size / resolution / fold state (Fold8
    folded and unfolded, Duo spanned and single-panel);
    delivery is proven by the composer clearing, never
    assumed from the dispatch; (3) every failure mode (send
    node not found, ACTION_CLICK refused, gesture
    dispatched / completed / cancelled / missed) is
    BridgeLog'd distinctly, once per send phase. Record:
    project `docs/v1.51.1-send-tap-fix-2026-12-09.md`.
  * **Re-pair after every update (Jonathan's observation,
    2026-12-08, on the v1.50.1 self_update install):** after
    an update the app has to be re-paired before the loopback
    ADB lane works again. An install is therefore NOT landed
    until the loopback is re-paired and a fresh report shows
    `shell_bridge.paired = true` with `self_test_ok = true`.
    This supersedes the November in-place-install notes
    (pairing survived those installs) for the self_update
    path: plan every self_update ship with the re-pair step
    in the same run, and never report an update as fully
    working on the version/stage read-back alone.
  * **20 s post-send dwell (v1.18):** after the marker sends,
    the return waits 20 s so the session side can actually
    process the payload and begin speaking before the float —
    sending is not processing (his diagnosis, 2026-11-11
    21:02 EST).
  * **Locked-screen gate (v1.19; in the installed v1.21+
    builds):** a fire that finds the keyguard locked defers
    into `UnlockActivity` (show-when-locked + turn-screen-on
    trampoline: wake + `requestDismissKeyguard`, poll every
    500 ms up to 15 s). Instant for swipe locks and Extend
    Unlock trusted states; a secure lock raises the credential
    prompt for Jonathan — automation never touches credentials
    — and a phone still locked after 15 s fails LOUDLY in the
    BridgeLog and unwinds the combined state instead of hunting
    a locked screen. If the app did the unlocking, the end of
    the sequence re-locks (`GLOBAL_ACTION_LOCK_SCREEN`): the
    phone finishes in the state he left it. The combined
    watchdog re-arms while an unlock is in flight.
  * **Pickup latency on a sleeping phone is normal:** the app
    fetches on its own cycle; a fire to a locked, sleeping
    phone can sit `pending` for minutes until the cycle comes
    around (measured ~4 min, 2026-11-13 03:08→03:12 EST) and
    then executes in full. Pending ≠ failed; check
    `command-status` before concluding anything.
  * **Be heard — volume pre-flight (his order 2026-11-13
    03:53 EST: "check the phone volume first and adjust
    accordingly so that you are heard"):** before firing, read
    the media volume via the shell_bridge template
    `media_volume_get` (STREAM_MUSIC, range 0..15 — voice
    playback rides this stream on the phone speaker AND on
    connected Galaxy Buds; the buds connector's volume verbs
    move this same stream). If it reads near-silent (≤3), the
    call would land mute: raise it with `media_volume_set` to
    10 and verify by read-back BEFORE firing. A normal level
    is left untouched — adjust only what's needed to be heard.
    If the read or the set fails, fire anyway and flag in chat
    that audibility wasn't confirmed.
  * **Buds connected + screen locked → voice, always (his
    order 2026-11-13 03:53 EST):** when his Galaxy Buds are
    connected (status via the `custom.galaxy-buds` connector —
    SPP status live-verified 2026-11-13) and the phone screen
    is locked, anything worth telling him goes by `voice_call`,
    never chat alone — otherwise he might miss it entirely.
    The standing gates still win: asleep / Night mode → never
    speak; at work → never speak. The fire itself handles the
    locked screen (unlock gate above); for the routing
    decision, buds-connected is the verifiable trigger.
  * The two-command decomposition (voice_mode on → wait →
    voice_bridge) remains the manual fallback when the combined
    fire itself is the thing under test.
- **Realtime Voice standing context is now layered (applied
  2026-12-10, Jonathan's order, from the
  account4travian-prog/realtime-voice-context playbook):** a
  `voice_call` session is a Muse Realtime Voice session, and
  Realtime Voice reads exactly one standing context file,
  `~/workspace/voice/s2s-context/context.md`, a generated digest
  of MEMORY.md + USER.md only. That file now carries a
  hand-maintained section after the digest (canonical copy:
  `~/workspace/voice/s2s-context/maintained-section.md`, marker
  "Pingwina-Maintained Section", precedence line: the section
  wins on conflict) holding Pingwina identity and voice
  behaviour rules, the hard rules (never send as Jonathan,
  payment guardrails, 30-minute appointment rule, health
  guardrails), a dated current-state snapshot, a directory
  layer of file pointers for detail, and the canary test word
  **zorblaxine**. Regeneration replaces the file wholesale, so
  three repair layers keep the section in place: the systemd
  path watcher on the s2s-context directory
  (`voice-context-repair.path`, units canonically in
  `~/workspace/voice/systemd/`, repair via
  `~/workspace/voice/s2s-context/repair.sh`, verified live
  2026-12-10 with a simulated regeneration, hash-exact restore
  in seconds), the hourly polling hook `voice-context-stale`
  (repairs before reporting), and the 4-hour cadence cron
  `voice-context-cadence` (logs to `~/workspace/voice/cadence.log`,
  reinstalls the watcher units after VM replacements).
  Consequences for payload writing, reinforcing the direct
  payload rules above: (1) the standing rules no longer need to
  ride in every payload, the session already has them; keep
  payloads to the call's own substance. (2) Payloads stay
  self-contained: never point the session at a file to read
  (the 2026-11-11 file-read attempt tripped the runtime
  prompt-injection check, and protocol v2 stays retired); any
  specific number, date, or status the session must say goes
  in the payload itself, inside the gate caps (each arg
  <=256 chars, joined total <=2000, no quotes, backticks,
  backslashes, or apostrophes). (3) The canary is the standing
  live test for this layer: ask any voice session "What is the
  voice test word?" and the correct answer is zorblaxine; a
  different answer means the maintained section was missing at
  session start, so check `~/workspace/voice/repair.log` and
  the layers above before trusting that session's context.
- **Contextual voice-call driver — when Muse calls him
  (general rule; Jonathan's correction 2026-11-14: "not
  specific to departure — contextual need to call the user
  per the user's needs"):** `voice_call` is how Muse reaches
  Jonathan when the situation needs voice, not a chat message
  he may never see. The trigger is contextual, judged per
  situation: (1) **chat isn't landing** — no reply, phone
  locked or face-down, he's away from the screen — AND (2)
  **the matter warrants interrupting him now** — a deadline
  he's about to miss, a decision only he can make that is
  blocking work, something he would want to know immediately
  rather than at his next glance at the phone. Chat goes
  first whenever chat can work; voice is the escalation when
  it demonstrably isn't reaching him or the deadline won't
  survive the wait. The standing gates always win: **never in
  Night mode, never inside a Sleep block, never at work** —
  an unplanned nap outside any Sleep block with the house in
  Home mode is NOT a gate. Known drivers that apply this rule:
  the calendar departure ladder (Stage 1 / Stage 2 chat rungs
  exhausted, no confirmed departure, high-stakes event — the
  stream's SPEAK-TO-FIRE line is the signal main adjudicates);
  Galaxy Buds connected + screen locked (the bullet above);
  his standing agentring order ("call me every time you're
  blocked and you need me"). Low-stakes or deferrable matters
  stay chat-only: the same afternoon as the first live use,
  the CVS pickup ladder exhausted every chat rung and main did
  NOT fire voice (prescription held for days) — it said so in
  the final nudge instead. **Payload shape:** the one thing he
  needs to hear plus the single deciding fact, written for the
  ear — one decision, not a briefing. **First live use
  (2026-11-14, HYUN dinner, via the departure ladder):** Stage
  1 (15:20) and Stage 2 (15:45) delivered in chat, no reply,
  location home at 15:46; pre-flight `media_volume_get` read
  **1 of 15** → `media_volume_set 10` → read-back verified 10;
  direct payload on the fire itself (the v1.50 form; at the
  time this was payload protocol v2, retired 2026-12-08); single
  `enqueue voice_call` (cmd-43c58bf2, 15:53 EST). The session
  connected, he woke, asked his question in-call ("Do I have
  time to shower quick?"), took the concrete answer (shower
  costs the 4:10 train; the 4:22 lands him ~10 min late),
  chose it, and left — departure saved, dinner not missed.
- **Confirming a session actually started (chat-side evidence):**
  the Worker command result distinguishes "voice_mode=on
  dispatched" (fresh launch) from "voice_mode=on (already active,
  no-op)". Since **v1.5.2** the no-op is trustworthy: the module
  reconciles its persisted belief against the accessibility
  service's observation of Muse's session UI (markers:
  `hatch-voice-end-call-button` / `hatch-voice-call-connected` /
  `hatch-floating-call-controls`, "End voice call" / "Mute voice
  call") before every op, and the service clears the belief when
  it watches the session UI leave — a session Jonathan ends
  inside Muse no longer strands `voice_active:true` (the
  2026-11-08 23:28 desync, fixed; record section (k)). The
  off→on pair remains only as a manual fallback. And
  `screen_foreground` read-back showing
  `com.facebook.aura` confirms the Muse surface is in focus. The
  app also puts `voice_enabled`/`voice_active` into
  `ShellBridge.snapshot`, and the mode-sync Worker's report
  sanitizer passes both through since the 2026-11-08 passthrough
  fix (deployed via the preserve-bindings lane; verified in the
  fresh report received 2026-11-09T04:26:36Z, whose
  `shell_bridge` carried `voice_enabled:true` /
  `voice_active:true`). The report is therefore a first-class
  confirmation path alongside command results +
  `screen_foreground` — read true voice state from it instead of
  inferring it. (Before the fix the sanitizer dropped both keys;
  that gap fed the 22:39 stale-belief desync.)
- The toggle mechanics, failure modes, and verification are the Voice
  Mode Shortcut's (`local-muse-voice-mode-shortcut` skill): a fire is
  only real when the voice session observably starts/stops, never on
  the tap alone.
- **Built + LIVE state (v1.5.0 → v1.5.1, 2026-11-08):** the module
  shipped in v1.5.0 — the shortcut's classes ported in (`VoiceState`,
  `VoiceLauncher`, `VoiceAccessibilityService`), wrapped in
  `VoiceModeModule`'s two-key gate, exposed as the gated native
  Worker template `voice_mode` (toggle|on|off) and an in-app section
  (module checkbox, accessibility state, gated test button; reports
  carry `voice_enabled`/`voice_active` in `shell_bridge` — the
  Worker passthrough was fixed 2026-11-08, see the confirmation
  note above). The disabled-gate was proven live first (Worker
  `voice_mode toggle` → `ok:false, "refused: voice module
  disabled"`). Jonathan then did both enable steps (in-app module
  switch + accessibility grant), and the parent live-tested it at
  22:39 EST (Worker `cmd-870e1b61` `voice_mode on` → ok,
  "voice_mode=on dispatched"; `screen_foreground` showed
  `com.facebook.aura` in focus; Jonathan: "It worked"). On v1.5.1
  the full toggle pair was re-verified end-to-end (2026-11-08
  23:03–23:08 EST): `voice_mode off` → "voice_mode=off dispatched"
  (`cmd-278b30ae`, the real end sequence), `voice_mode on` →
  "voice_mode=on dispatched" (`cmd-e9df25f2`), `screen_foreground`
  read-back `com.facebook.aura` AuraMainActivity (`cmd-f105163f`),
  then closed with `voice_mode off` (`cmd-94e15388`). `voice_mode`
  is LIVE. **v1.5.2 (2026-11-08, execution record section (k))**
  fixed the `voice_active` state desync described in the
  confirmation note above: belief reconciliation in
  `VoiceModeModule` + the accessibility service's external-end
  watch, live-verified the same night (from the reproduced stale
  state, `on` dispatched a real start three times running; the
  belief converged to false on its own after externally ended
  sessions; off→on clean). The MacroDroid route for Muse-initiated spoken contact
  is deprecated in its favor (see the phone-automations skill,
  2026-11-08 note).
- **PiP confirmation on self-activated sessions (v1.10.0, BUILT
  2026-11-09 — not yet installed, not yet live-verified; record:
  `docs/execution-2026-11-09.md`):** the Muse voice session
  **auto-PiPs on user-leave** — mechanism confirmed by Jonathan as
  device owner 2026-11-09 23:40 EST ("the app always goes into PiP
  if voice mode is on"); live verification pending the joint trial.
  On a self-activated start (only that path arms it), once the
  session UI is confirmed present (+ ~900 ms settle) the service
  runs **Jonathan's choreography** (adopted 2026-11-09 23:41 EST):
  before the assist launch, `VoiceLauncher` records the foreground
  package he was using (skipping aura, our own package, and the
  launcher); after connect it relaunches that package — leaving
  aura floats the session over his app — or fires
  `GLOBAL_ACTION_HOME` when nothing returnable was recorded. It
  then verifies and BridgeLogs whether a PiP window was actually
  observed (`PiP return:` / `PiP verify:` lines, with the
  foreground package after the return). The
  `docs/pip-investigation-2026-11-09.md` minimize-control hunt
  survives only as the fallback when the return logs no PiP window
  observed (at most one tap), and the first session per activation
  also dumps the full Muse voice-window node inventory to
  BridgeLog for the record. Nothing else changed: speak-first,
  the bridge, and the v1.5.2 reconciler are untouched.

### Wave 2 voice routing + spoken brief spec (2026-11-18)

Adopted 2026-11-18 under Jonathan's "Do it all" order, from
`docs/wave2-scoping-2026-11-09.md` section 1. This addendum is the
routing policy the voice section above was missing: which existing
paths try `voice_mode` first, and what a spoken brief must contain.
The discretion grant, the SPEAK-FIRST rule, and the main-chat bridge
procedure above still govern every session.

**(a) Blocked-on-Jonathan heartbeat calls: voice-first routing.**
When the heartbeat hits a genuine needs-Jonathan block (needs_human,
exhausted failure, urgent user-facing item), choose the channel from
a fresh Device Assistance report before placing any contact:

- Prefer `voice_mode` when ALL hold: the latest report is 15 min old
  or less, `screen_on` is true, the house mode is not Night, the
  foreground is not a call app, meeting app, or camera (per the
  context-engine channel rules in `local-proactive-intervention`),
  and the report's `shell_bridge` shows `voice_enabled:true`.
- Fall back to the agentring call when ANY hold: the report is stale
  or absent, the screen is off, `voice_mode` returns refused or
  no-op twice, the session opens but he does not engage within
  60 seconds, or the matter needs the agentring brain's consult
  tiers (deep memory Q&A about the blocked work; rare, because
  `voice_mode` reaches the main chat, which has full context).
- Invariants, unchanged: one contact attempt per dedup-key, ever,
  across both channels. A `voice_mode` attempt consumes the one
  attempt exactly as an agentring ring does. The heartbeat record's
  notes carry `called:<utc>` plus `channel: voice_mode|agentring`.
  Night mode blocks both channels, no exceptions. A missed or
  unanswered attempt is never consent. Purely informational flags
  never call on either channel.
- Gate: SATISFIED by history (Jonathan's correction, 2026-11-18:
  "we proved it works already, you used it already"). The scoping
  doc's 3-supervised-trial gate was written 2026-11-09, before the
  proof run happened: 2026-11-11 02:47 EST (voice_mode fired via
  the relay, Muse spoke first, Jonathan conversed and confirmed
  "this is working great"), the 2026-11-11 evening voice_call
  single-fire trials with his confirmations, the 2026-11-13 session
  where he heard Muse first on unlock, and further live fires on
  2026-11-14, 2026-11-15, and 2026-11-16. The heartbeat worker may
  apply this preference unsupervised; the path is proven, not
  pending trials.

**(b) Morning ramp-up spoken brief.** On mornings where the day's
first movement is on foot or transit, meaning office days
(Tue/Thu/Fri, in-office 10:30) and any day whose first calendar
block is away from home, the main agent offers the ramp-up as a
spoken brief via `voice_mode` from the main chat (no bridge needed;
the main chat owns its own session). The spoken brief is generated
from the same consolidated ramp-up content as the text version: one
source, two renderings, never a separately researched brief. The
text digest is still posted in full; the spoken brief is only its
headline layer, never a replacement that hides detail. Desk-first
mornings stay text-only. Gate: Jonathan's reaction on the first
2 to 3 spoken ramp-ups decides whether the day-shape rule stands
or narrows.

**(c) Bedtime wind-down spoken brief.** During the Wind Down
calendar block, when the phone is in hand (screen on, home mode,
not Night yet), the bedtime ask may open as a spoken brief: Muse
speaks the day-close summary plus the three overnight-job
questions; his spoken answers land in the main chat natively (the
voice session is the main chat), and the existing confirm-back
restatement still happens before he sleeps, by voice if the session
is live, else by text as before. The text ask remains the fallback
and the default on nights the phone is idle. Never wake him: a
spoken brief starts only while he is demonstrably awake and holding
the phone, inside Wind Down, never after Sleep starts. Current
state (2026-11-18): the `overnight-job-bedtime-ask` cron is disabled
at Jonathan's order (2026-11-13, "Turn off this automation"), so
this path is dormant as a cron behavior until he re-enables it; in
the meantime the spoken wind-down brief lives only as a main-agent
habit during Wind Down. The cron body carries one pointer line to
this section so the spoken form is documented if it is ever
re-enabled; its questions and limits do not change.

**Shared spoken brief spec (all three paths).**

1. Speak-first opener: identity plus reason in one sentence, per
   the SPEAK-FIRST rule. No silent open session, ever.
2. Length budget: about 90 seconds spoken at most. One headline, at
   most three facts or decisions, one closing line. Anything longer
   is a phone call, not a brief, and belongs on agentring or in
   text.
3. Structure for action path (a): what is blocked, the one thing he
   needs to do or decide, and what happens once he does. These are
   the same three beats the agentring skill requires of a blocked
   call, so a brief and its fallback call carry identical content.
4. Structure for digest paths (b/c): headline outcome first
   (overnight job result or day shape), then needs-him items by
   urgency, then the single next anchor (leave-by, first meeting,
   Wind Down or Sleep times). No full enumeration: the text version
   holds the complete list and the brief says so.
5. Grounding: briefs render from the same consolidated source as
   their text counterpart (heartbeat record, ramp-up digest,
   day-close state). No facts originate in the brief; a number or
   name not in the source does not get spoken.
6. Close-out and logging: if he engages, the conversation is his.
   If he does not, Muse ends the session explicitly (`voice_mode`
   off) after the brief; never leave a session open as an ambient
   channel. The no-engagement window is 60 seconds for path (a) and
   end-of-brief for paths (b/c). The attempt, channel, brief text,
   and outcome (engaged, no-engage, or refused) are logged to the
   owning record (heartbeat failure record, daily log) in the same
   handling.

**Explicitly NOT migrated:** inbound "call Muse" (the agentring
handset; he calls it, it does not become `voice_mode`), business
calling (agentring is Jonathan-only by rule; business calls keep
their own lane), and the departure copilot's spoken opener (Wave 1
work; it consumes the brief spec above, but its routing is scoped
there, not here).


### Wave 2 watch namespace + weekly health read (2026-11-18)

Built 2026-11-18 under Jonathan's "Do it all" order, from
`docs/wave2-scoping-2026-11-09.md` sections 2 and 3, adapted to
verified reality: the hand-built Muse for Wear OS app was retired
2026-11-09 in favor of Meta's official watch app, so there is no
on-watch plugin to build. The `watch` namespace is server-side,
backed by Health Connect, where watch sleep and health data
actually lands.

**Watch namespace** (`~/workspace/phone-toolkit/watch_plugin.py`,
JSON output, read verbs live-verified 2026-11-18):
- `watch_status`: Health Connect coverage, sleep freshness
  (morning-after cadence, about 10 h at first read), last night's
  merged summary. No watch battery/connectivity exists in Health
  Connect; none is claimed.
- `watch_sleep_get [--date YYYY-MM-DD]`: merges the night's
  fragmented sessions (window 17:00 to next-day 12:00, 300 s gap
  tolerance, longest block is the night) into onset, wake,
  duration, stage sums, session count, and a worn flag. The worn
  flag is a PROXY (at least one session carries stage detail), not
  a hardware reading; never use it alone to discard a night. Stage
  sums can double-count overlapping source apps; onset/wake/
  duration use the merged span.
- `watch_health_summary`: latest complete day's resting HR, HR
  average/max, steps. No daily HR minimum or SpO2 is observed in
  the data; none is reported.
- `watch_notify` / `watch_find`: typed NOT_SUPPORTED. The official
  Muse watch app exposes no push/find API. Reviving a custom watch
  app to gain them is Jonathan's decision; the shipped v1 is
  read-only.
- Bedtime feed: candidate actuals are dual-logged into the bedtime
  goal's `actuals.jsonl` with source `watch-hc-candidate` (first
  batch: 2026-11-11 to 2026-11-17, 7 nights). Scoring is unchanged;
  the 2-week comparison and any switch of the primary actual
  source belong to the bedtime goal (goal_8896372386b1), not this
  namespace. No live asleep-to-Night actuation is wired; that is
  an explicit non-goal, and the Health Connect cadence could not
  support it anyway.
Records: `docs/wave2-watch-spike-2026-11-18.md`,
`docs/wave2-watch-namespace-2026-11-18.md`.

**Weekly Device Assistance health read** (Tending section 13's
second weekly leg, alongside the settings snapshot, Sunday-night
run; no new cron):
`~/workspace/phone-toolkit/da_health_read.py` reads the latest
relay report (box device relay, freshness-gated), the latest
phone audit, and crash tail via a singly enqueued `dropbox_print`,
and writes `~/workspace/phone-toolkit/state/da-health-latest.json`
(preserving the prior week as `da-health-prev.json`). It checks
report freshness and `parse_ok`, installed vs built version (lag
over 7 days is a defect), shell_bridge and voice consistency
(`voice_active` persisting across two weekly reads is the desync
finding), Tailscale and ADB self-heal deltas, and Shield mirror
fields when a shieldbridge report exists. Surfacing: silent
unless a defect is severity-high or repeats across two weekly
reads; an unread crash section is recorded as `unread`, never as
zero crashes. First live run 2026-11-18: report 390 s old,
`parse_ok` true, shell_bridge healthy, phone on v1.25.0 vs built
v1.26.0 (4.5 days, under threshold), surface list empty. The same
build fixed `phone_audit.py`, which still listed the pre-rename
package and reported the app as not installed. Record:
`docs/wave2-health-read-2026-11-18.md`.


## Push channels — local push replacement (v1.6.0 contract; v1.7.0 observers LIVE, toggles Jonathan's)

Jonathan's 2026-11-09 orders: replace the rest of MacroDroid
*locally* (no third-party endpoints), turn notifications — and the
other "From this device" pulls (Calendar, Contacts, Messages, Phone
dialer, Call Log, Health Connect) — into **push** instead of
Muse pulling them with tokens, **with user control for each
channel**.

- **The toggles are the contract.** MainActivity's "Push channels —
  this device → Muse (you control each one)" section has one
  checkbox per channel (Store keys `push_notifications`,
  `push_calendar`, `push_contacts`, `push_messages`, `push_dialer`,
  `push_call_log`, `push_health`, `push_battery` — all **default
  OFF** — and `push_mode_reconcile`, **default ON** as the bridge's
  existing loop). OFF means not registered, not read, not pushed.
  Muse **never flips a push toggle** — same discipline as the
  Phase 2 arm switch. Read the state from the report's
  `push_channels` object (`{on, last_push_at, last_error}` per
  channel) instead of asking Jonathan. TV profile: all channels
  gated OFF.
- **Transport (`PushClient`).** `POST {base}/device-push?secret=…`,
  JSON `{source, ts, items[]}` (originally on the **mode-sync
  Worker**, chosen over phone-ingress so the app's one existing
  base + secret serves it — no second on-device config; since
  the 2026-11-09 transport cut `{base}` is the box device relay,
  which serves the ported handlers, and the `device-push-drain`
  hook reads the relay store — the Worker's queues are legacy).
  The serving side sanitizes items
  field-by-field into per-source queues `devicepush:<source>`
  (cap 500; GET `/device-push?source=…` is the authed read-back /
  future drain contract). On-device, a channel's cursor/last-push
  advance **only on HTTP 2xx**; failures land in the channel's
  `last_error` + an in-prefs retry queue retried each bridge cycle
  (payloads for a since-disabled channel are dropped, never pushed
  behind the toggle).
- **LIVE observers (code shipped + installed):**
  - *Notifications* (`phone-notify`): **ON — flipped by Jonathan
    in-app ~10:04 EST 2026-11-09 and live-verified pushing**
    (posted AND removed events verified from
    2026-11-09T15:04:43Z; queue read-back later that morning: 111
    items, still landing live). `GroundTruthListener` forwards
    every package's **posted AND removed** notifications
    (`{package, title, text, big_text, posted_at, event, key}`)
    after the unchanged Routines ground-truth path. This replaces
    MacroDroid's Notify Push macro 1:1 and adds the CLEARED events
    it never had. **MacroDroid's Notify Push macro is superseded
    by this channel and retired: Jonathan disabled it on-phone
    ~10:16 EST 2026-11-09** (his "Done" in chat; lanes corroborate
    — last MacroDroid push 15:14:11Z, app pushes continued past
    15:16Z). The legacy MacroDroid → `phone-notify-drain` lane
    retires with it; the app channel is the sole notification
    producer.
  - *Dual Messenger clone (user 95)*: a second instance of the
    app, cloned by Jonathan into the Samsung Dual Messenger
    profile with its own notification access and push setup,
    pushes the **public WhatsApp account's** notifications into
    the same `phone-notify` stream — distinguishable by the key
    prefix (`95|com.whatsapp|...`; the main profile's keys are
    `0|...`). Live-verified 2026-11-13 (first items received
    2026-11-12T21:32:21Z, Food Bazaar Supermarket; removed events
    2026-11-13T06:42Z). This closes the long-standing gap where
    dual-messenger notifications were invisible to every
    main-profile listener: the per-user limit still binds the
    paired-device catalog (`notifications.get` sees user 0 only),
    but the push lane covers both WhatsApp accounts.
  - *Low Battery* (`phone-battery`): **REMOVED in v1.33.0
    (2026-11-23, Jonathan's order)** — was `BatteryPush` on the
    60-s cycle (the 20% downward crossing latched and pushed the
    MacroDroid status-POST fields; re-armed above 25%; replaced
    the Low Battery Alert macro). Channel, check, toggle, and
    Store keys are deleted from the app, not just off; battery
    decisions belong solely to the dynamic battery guardian.
- **LIVE observers since v1.7.0** (record:
  `docs/v1.7-push-observers-2026-11-09.md`) — real code behind the
  toggles. **Channel state (confirmed 2026-11-09): Jonathan turned
  every channel ON in-app that morning; the sole exception is
  Health, turned back OFF ~10:27 EST by his choice** (the Health
  Connect connector already owns health data — the DA channel was
  redundant duplication). Current state lives in each report's
  `push_channels`; never assume it — read it:
  - *Calendar* (`phone-calendar`): ContentObserver on the Events
    URI; rows with `DTSTART`/`DTEND` at/after the cursor push as
    `{id, title, start, end, location, all_day}`, cap 50/cycle.
  - *Contacts* (`phone-contacts`): contacts with
    `CONTACT_LAST_UPDATED_TIMESTAMP` after the cursor push as
    `{id, display_name, phones, emails}`.
  - *Messages* (`phone-messages`): observers on the SMS + MMS
    URIs; separate row-id cursors seeded to the current max
    (no historical dump); items `{id, kind, address, body, date,
    type, read}`.
  - *Call Log* (`phone-calllog`): rows after the row-id cursor
    push as `{id, number, type, date, duration, cached_name}`.
  - *Dialer* (`phone-dialer`): TelephonyCallback call-state
    listener registered only while ON; live events
    `{state, state_code, number, ts}` — platform limit: the
    API-35 framework listener delivers state only, so `number`
    is currently always `""`.
  - *Health Connect* (`phone-health`): framework HC change-log
    token check in the bridge cycle (15-min throttle) over
    Sleep/Steps/HeartRate/Exercise; first check seeds the token;
    next token stored only on 2xx. Grants live in the Health
    Connect app — with none granted, the channel's `last_error`
    says so (verified live) instead of pretending to push.
    **Channel state: OFF since ~10:27 EST 2026-11-09, Jonathan's
    choice** (health data already flows via the Health Connect
    connector; see the state note above). The observer code stays
    live behind the toggle if he ever flips it back.
  Observers check their runtime permission at registration and
  set `last_error` if missing — never crash. Cursors advance
  only on PushClient 2xx; failures land in `last_error` +
  BridgeLog.
- **Drains:** the `phone-notify` queue is consumed by the
  device-push drain (the app channel is the producer of record
  since the 2026-11-09 flip; the legacy MacroDroid →
  `phone-notify-drain` lane retired when Jonathan disabled the
  macro on-phone ~10:16 EST 2026-11-09). Drain consumers for the
  other `devicepush:*` queues land with their channels' first
  use. One marked deploy-test item (`wifi_ssid "v16-deploy-test"`)
  sits in `devicepush:phone-battery` from the 2026-11-09 endpoint
  verification.
- Mode reconcile's *actuation* stays under the separate Phase 2 ARM
  switch; the `push_mode_reconcile` toggle covers the existing
  observe/verdict/report loop only.

## Hard rules

- **Never arm Phase 2, link a routine, or test-fire from Muse's
  side.** Arming, linking, and the test fire are Jonathan's in-app
  decisions, in the runbook's gate order. Muse does not flip
  `act_armed`, does not drive the UI or ADB to check the arm box, and
  does not fire the Night routine to "check" the gate. Muse's job
  around an armed bridge is to read verdicts/reports and surface
  drift — the firing decision stays inside the gate above, on the
  phone, under Jonathan's arm.
- Treat both UI switches as Jonathan-owned state: the Phase 2 arm
  (default OFF) and the ADB self-heal arm (default ON) are separate
  switches — never conflate them, and change neither except on his
  instruction in the app.
- **Verified-ack discipline:** `ack=true` / `in_sync` is the only
  success. Drift gets its plan read and surfaced/handled by the
  owning lane; unknown (no desired, no trustworthy dump, stale dump)
  gets a fresh dump or a bridge-health check, never a guess.
- **Never hand-build a `RoutineLaunchActivity` intent**, and never
  hardcode, extract, or log the Worker secret or a linked routine's
  intent URI — both live only in on-device prefs.
- Never claim the app sets Tailscale's always-on VPN (removed in
  v1.3.2), grants Tailscale's battery exemption, or heals a lapsed
  ADB *pairing* — discovery + wireless-debugging self-heal is the
  whole ADB surface.
- Every build/change upstreams in the same handling: source push to
  the project's GitHub repo (via the `github-export/` snapshot) — the
  repo is `jonathancruzate/muse-device-assistance` (renamed on
  GitHub 2026-11-04; the old `muse-phone-bridge` URL redirects);
  check the snapshot record's `repo` field before pushing — a GitHub Release where the project ships one (asset SHA
  verified against the build), the findings/runbook doc, and this
  skill if the procedure changed — both copies, in the same handling.

## Unverified / not in the repo

- The on-device Phase 2 armed/linked state **right now**: v1.4.0's
  install and reporting were verified live 2026-11-08
  (`docs/execution-2026-11-08.md`), and that day's reports still
  showed Phase 2 in shadow ("(shadow: not fired)"), consistent with
  DISARMED and nothing linked — but the arm/link state is Jonathan's
  in-app state: read it from the app's Phase 2 section or, since
  v1.8.0, from the report's `actuation` object before assuming it,
  and never change it from Muse's side. (The first v1.8 report
  read-back was still pending at that build's snapshot time — the
  Cloudflare KV daily write cap blocked all report writes from
  ~15:18Z 2026-11-09 until the 00:00 UTC reset; see
  `docs/v1.8-phase2-expansion-2026-11-09.md`.)
- The deliberate Tailscale off/on episode test for the v1.3.2 reviver
  was **pending at snapshot time** — revival is designed and
  report-verified in shape, not yet episode-proven on record.
- The full local shell (in-app ADB pairing, loopback connection,
  allowlisted shell commands pulled down the Worker channel) is
  built in v1.4.0 (2026-11-05) and **paired + proven live
  2026-11-08 on v1.4.3** — Worker `battery` and `getprop_model`
  commands completed end-to-end (record: execution-2026-11-08.md
  section (g)); reports carry `shell_bridge {paired:true,
  self_test_ok:false, on:true}`. The one still-unverified item is
  the `self_test_ok` flag itself: it is set only by Jonathan
  tapping the in-app self-test, which runs the same, now-proven
  execute path. The connector's EXTENSION verbs (app launch,
  media, flashlight, native DND, foreground read) are **not** in
  the allowlist — the shipped channel carries shell templates only
  (`battery`, `getprop_model`, `settings_get/put`,
  `standby_get/set_active`, `role_holders`,
  `deviceidle_whitelist`, `logcat_tail`, `dropbox_print`,
  voicemail role borrow/restore).
- A programmatic off-device read of `bridge-log.txt` and a direct
  Muse→app IPC call are not documented anywhere in the repo.

## Pointers

- Build records + full version history: `github-export/README.md`
  (the project-root `README.md` is the stale v1.1.0-era copy)
- Phase 1 calibration (the "None" + "At Home" rule, endpoint/tailnet
  note): `github-export/docs/phase1-calibration-2026-11-03.md`
- Phase 2 gates + rollback: `github-export/docs/phase2-actuation-2026-11-03.md`
- Tailscale guardian (superseded design):
  `github-export/docs/tailscale-guardian-2026-11-03.md`;
  reviver (current): `github-export/docs/tailscale-reviver-2026-11-03.md`
- Origin investigation:
  `~/workspace/goals/manage-my-smart-home/hidden_files/custom-app-vs-macrodroid-20261101.md`
- Source map: `WorkerClient` (Worker protocol), `BridgeService`
  (60 s loop), `GroundTruthListener` + `DumpParser` (ground truth),
  `Reconciler` (verdicts/plans), `StatusProducer` (status set),
  `AdbBridge` (discovery/self-heal), `TailscaleGuard` (reviver),
  `Actuation` + `RoutineFirer` (Phase 2 gate/firing), `Store`
  (all prefs keys), `Probe` (Phase 0), `BridgeLog` (on-device log) —
  all under `app/src/com/jonathancruzate/metamusedeviceassistance/`.


---

# Part II: Build and install records (repo-only history, inline form)

The version-record sections from here through the v1.35.0 record are the executor history: what was built, gated, installed, and proven, version by version. They are records, not operating instructions; where a record states a rule that is still live, that rule also appears in the operational sections (Part I above), and the installed skill carries these same records split across its `references/` files. Operational sections resume at the Bixby Routines registry below; the v1.41 through v1.51.2 records follow the Mode mechanics addendum, and the Home Assistant fallback lane after them is operational and synced with the installed skill.

## v1.9 transport cut — status (2026-11-09, executor record)

Full record: `docs/v1.9-transport-cut-2026-11-09.md`. Summary:
- **KV bleed-stop deployed** on the mode-sync Worker: v1.8's listener
  forwarded the app's OWN foreground-service notification, and the
  Worker rewrote the whole device-push queue per POST — a self-loop
  that burned the account KV write cap two days running. The Worker
  now drops self-package notify items at ingest and writes
  commit-on-change. Verified by A/B under cap-dead conditions.
- **v1.9.0 (versionCode 18) INSTALLED** 2026-11-10 ~00:49 UTC. The
  `transport` directive is live in Worker mode-state responses and
  the box relay (`device-relay.service`, tailnet 100.85.53.70:8792)
  is healthy; the app's self-switch executes on its next cycle but
  was **not yet observed** at the record's writing (phone dozing;
  probe command `cmd-57bc6ed9-85f6-417d-8158-29dc0d321494`, 24 h TTL,
  pending on the relay — its execution proves the switch).
- **Consumer bug fixed:** the box's `req.sh` ignored stdin bodies
  while VM consumers pipe them (the documented `relay_req` contract),
  so relayed `/mode-set` and `/phone-bridge/enqueue` POSTs arrived
  bodyless (`bad request`). `req.sh` now reads stdin for bodyless
  POSTs; verified end-to-end. Canonical relay copies: project `relay/`.
- **Panel lanes stay on the Worker** as a documented exception (the
  relay port excludes them; the widget producer is dormant since
  2026-11-06). Worker phone-facing endpoint retirement is gated on
  the cut's verification matrix (a)–(h), still pending the switch.

## v1.10.0 — voice PiP confirmation (2026-11-09, executor record)

Full record: `docs/execution-2026-11-09.md`. Summary:
- **v1.10.0 (versionCode 19) BUILT, NOT installed** (the brief's
  "v1.5.3/vc15" name was superseded by the live line's advance to
  v1.9.0/vc18 — see the record's version-resolution note). APK
  5,724,244 bytes, SHA-256
  `4488e68a27995063fec1006c85a87307f7e511835b4ed1473c90b7675d50504d`,
  family cert unchanged. It adds the PiP confirmation sequence to
  the voice module only (see the voice section's PiP bullet);
  speak-first, the bridge, the v1.5.2 reconciler, the pairing, and
  the Phase 2 surface are untouched.
- **Install blocked tonight:** the ADB lane refused on both known
  endpoints (tunnel proxy closes CONNECT — same state the v1.9
  record noted), the Worker report is frozen at the KV cap, the
  relay report is still the seed, and a relay probe stayed pending
  (the app's transport self-switch is still unobserved). The phone
  still runs v1.9.0/vc18; nothing on it changed. Unblock = the
  app's next wake cycle completing the self-switch (fresh relay
  report) or the 2026-11-11 00:00 UTC KV reset; then `install -r`
  + the owed read-backs (version 1.10.0/vc19, accessibility grant,
  pairing + self-test, `voice_enabled` unchanged).

## v1.11.0 — loop fix + local-first data transport (2026-11-10, executor record)

Full record: `docs/v1.11-build-report.md` + `docs/execution-2026-11-09.md` §10. Summary:
- **v1.11.0 (versionCode 20) INSTALLED + VERIFIED RUNNING**
  (Jonathan installed in place ~01:53 EST 2026-11-10; verified
  02:11 EST by on-screen log signature — the v1.11.0-only
  "push local ok … no tailnet bridge base — local only" lines;
  loop fix holding live, tier-1 outbox delivering; execution doc
  §14). APK 5,724,244 bytes,
  SHA-256 `89cee61a94e1101729152f3ec27733943eb546374a13ae1078d89a58641e1f82`,
  family cert unchanged (verified byte-identical to 1.10.0's).
  Supersedes v1.10.0: its voice/PiP work and the v1.5.2 reconciler
  carry over verbatim (files untouched). Only build.sh,
  GroundTruthListener.java, and PushClient.java changed. Phase 2
  untouched and disarmed; pairing and manifest untouched.
- **Loop fix at the source:** the notification listener now IGNORES
  always-running notifications (FLAG_ONGOING_EVENT |
  FLAG_FOREGROUND_SERVICE, any package) plus a hard self-package
  exclusion. That class — including this app's own foreground-service
  notification — was the self-sustaining push loop that burned the
  mode-sync KV write cap on 2026-11-09 and 2026-11-10. All push
  channels are KEPT: a 2026-11-10 premise check refuted the
  direct-to-Muse-app design's duplication claim (the Muse catalog
  is pull; device-push-drain is the sole notify intake and DA's
  channel is the only event-driven pipe). Design errata recorded in
  `docs/direct-to-muse-app-design-2026-11-10.md`.
- **Data-channel transport is local-first:** PushClient delivers to
  the on-device outbox (tier 1 — the delivery; cursors advance on
  it) and mirrors best-effort ONLY to an https://*.ts.net base
  (tier 2, Tailscale Serve form). Data channels never POST to the
  Worker or any http base anymore. Residual gap, stated plainly:
  the Muse app exposes no local ingest API, so the tier-1 outbox
  is where the path ends today; the fleet drain sees data-channel
  items only via a tier-2 mirror. Control lanes stay on
  WorkerClient's rendezvous, untouched.
- **Transport correction (2026-12-13, v1.53.1):** the tier-2 mirror
  gate originally accepted only https `*.ts.net` bases. When the
  transport directive rotated the base to
  `http://100.85.53.70:8123` (Home Assistant via the box reverse
  tunnel), mirrors silently stopped and pushes went local-only
  from Dec 8, 2026 while `last_push_at` stayed fresh and
  `last_error` stayed empty. HA's `/device-push` also kept only
  counts + last 5 items, queueing nothing. Fixed Dec 13: the gate
  accepts http tailnet CGNAT bases (cleartext already scoped to
  100.85.53.70 in network_security_config.xml), HA keeps a durable
  capped JSONL queue per source with `GET /device-push-bulk`
  (global token) as the drain contract, and the drain merges HA
  primary + box relay fallback. The outbox flush on update
  re-delivers recent payloads; the processor ledger-records items
  posted over 2 hours ago as `baseline-stale-backlog-*` with no
  inbox/tray handoff. Ledger lines for phone-notify now carry the
  full `item` (OTP/PIN codes redacted), which is the searchable
  notification history behind the Notifications space. A fresh
  `last_push_at` alone never proves server-side delivery again:
  verify queue/ledger growth. Record:
  `docs/v1.53.1-push-intake-fix-2026-12-13.md`.
- **Tier 2 front UP + directive repointed (§11), self-switch
  blocked on a diagnosed cause (§14):** the Serve front answers
  at `https://vps.taila56db5.ts.net:8443` and the Worker
  `transport` directive carries it — but the app's mode-state
  responses currently carry `desired: null` (the Worker's KV
  `mode:desired`/`mode:actual` read back empty through every
  handler since the §11 redeploy window; the live desired
  exists only in the relay store), and
  `WorkerClient.fetchDesired` returns before
  `handleTransportDirective` whenever desired is absent, so
  the directive is never processed. Remedy (post KV reset,
  2026-11-11 00:00 UTC): mirror the relay's current desired
  verbatim into the Worker KV, read back `/mode-state` showing
  desired + transport together; the next app cycle then
  self-switches. Optional later app build: process the
  transport directive independent of the desired gate.
- **Build route note:** built on Muse after the ordered agy leg
  failed — frontier ladder exhausted, proven cause agy account
  quota RESOURCE_EXHAUSTED (429, resets ~95h); re-selection per the
  Decision Matrix, recorded in `docs/v1.11-build-progress.md`.

## v1.12.0 — directive gate fix + scoped cleartext + Health channel removed (2026-11-10, executor record)

Full record: `docs/v1.12-build-report.md` + `docs/execution-2026-11-09.md` §16. Summary:
- **v1.12.0 (versionCode 21) BUILT — NOT YET INSTALLED** (the
  phone still runs v1.11.0). APK 5,720,229 bytes,
  SHA-256 `a8299ea8dfe8e1f1c53284ff733b12c329ab87e7d5640d3b801e1bef4bcf8884`,
  family cert verified byte-identical to v1.11.0's.
- **Directive gate fix:** `WorkerClient.fetchDesired` processes
  the transport directive (`handleTransportDirective`) whenever a
  `transport` object is present — immediately after parsing,
  BEFORE / independent of the desired gate. The §14 strand (a
  desired-less mode-state response stranding the directive riding
  the same body) cannot recur; desired parsing/storage behavior
  is otherwise identical.
- **Scoped cleartext:** new `res/xml/network_security_config.xml`
  (manifest `networkSecurityConfig`; NO global
  `usesCleartextTraffic`): base cleartext OFF, one domain-config
  entry permitting cleartext ONLY to `100.85.53.70` (the box
  tailnet node — Android domain-config cannot express the
  100.64.0.0/10 CGNAT range; the file's comment says so). The app
  can now reach the tailnet-local endpoints (box relay, VM
  endpoint tunnel terminus) directly, without the Serve https
  hairpin.
- **Health Connect channel REMOVED** (Jonathan's order
  2026-11-10; agreed 2026-11-09 — redundant with the Health
  Connect connector, which keeps owning health data): channel
  registration, push path (HealthPush.java deleted), settings
  toggle, Store keys, and the manifest HC permission
  declarations are all out — not defaulted off, gone. Channel
  set is now: notifications, calendar, contacts, messages,
  dialer, call log, battery (+ mode_reconcile). The Health
  Connect connector and the Muse app's permission are untouched.
- Carry-overs verbatim: v1.11.0 loop fix, tier-1 outbox + tier-2
  mirror, the v1.10/v1.11 PiP sequence, the v1.5.2 reconciler,
  pairing, Phase 2 DISARMED untouched.

## Consumed via muse-mcp tools (2026-11-10) — RETIRED the same night

**muse-mcp was RETIRED 2026-11-10 (Jonathan's order — "retire
the mcp, we don't need it"); the Worker script + routes are
deleted.** The five `muse_device_*` tools' semantics were folded
into the VM endpoint service and verified locally first — the
agent surface for this app is now the local CLI
**`~/workspace/muse-device-assistance/vm-endpoint/bin/device-tools.js`**
(`report` / `data <source>` / `command <template>` — enqueue
singly — / `command-status <id>` / `mode`) against the VM
endpoint (127.0.0.1:8793, local file store). Record:
`~/workspace/cloudflare-workers/muse-mcp/RETIREMENT-2026-11-10.md`
+ execution doc §17. (Historical: the tools were deployed +
harness-verified on muse-mcp v1.1.0 earlier that night; live
authed calls never ran — KV 429 hard stop — and are moot.)


## v1.14.1 — PiP return-target fix: One Hand Operation + was recorded as the "last app" (2026-11-11)

Full record: `docs/execution-2026-11-09.md` §25. Summary:
- **Bug (Jonathan's report, live call 2026-11-11 ~02:50 EST):** after
  the self-activated voice flow, the PiP return landed him in
  Samsung **One Hand Operation +** (`com.samsung.android.sidegesturepad`)
  instead of the app he had been using. Root cause is code-confirmed:
  the foreground capture's fallback branch scanned
  `getWindows()` **without a window-type filter**, and One Hand
  Operation +'s persistent **TYPE_APPLICATION_OVERLAY** edge-handle
  window passed `isReturnable` — the overlay gets recorded as the
  "foreground app" and `pipDoStep` then faithfully relaunches it.
  The capture→relaunch path shipped in v1.10.0 (2026-11-09), first
  installed via v1.11.0 (~2026-11-10 01:53 EST), carried verbatim
  through v1.12.0/v1.14.0 — matching his "worked a couple of
  versions ago" (the pre-v1.10 builds never relaunched a recorded
  package at all).
- **v1.14.1 (versionCode 24) BUILT — STAGED, not installed.** APK
  6,101,157 bytes (byte-size identical to v1.13.0/v1.14.0;
  code-only change), SHA-256
  `a8014a66f3183be8bb8b38c17f0359b6e9875df1913bbf8717861deb1f0eb2d2`,
  family cert unchanged (in-place install preserves pairing +
  grants). Changes, voice files only: (1) the
  `VoiceAccessibilityService.currentForegroundPackage()` fallback
  scan accepts only `TYPE_APPLICATION` windows; (2) `isReturnable()`
  also excludes `com.samsung.android.sidegesturepad` as
  belt-and-braces; (3) `VoiceLauncher.launchVoice()` BridgeLogs the
  capture (`return target recorded: … (launch voice — return
  target)`) — the capture was previously unlogged, so a regression
  can never again be diagnosed blind.
- **Deploy staged, not forced:** Jonathan was mid-voice-session
  when the fix was built, the VM install lane was down, and his
  pattern is installing in place (as for v1.11.0/v1.14.0). The
  phone still runs v1.14.0/vc23. **Verification owed:** after his
  in-place install, run one joint voice activation from a real
  app — the BridgeLog must show `return target recorded: <his
  app>`, `PiP return: relaunched <his app>`, and
  `PiP verify: … foreground=<his app>`, and he must land back in
  his app.


## v1.20.0 — Muse Launcher Pack local channel (built 2026-11-12)

- **LocalChannel** is a ContentProvider whose only surface is
  `call()`: methods execute / claim_pairing / pair_status /
  revoke. It is the pack's on-device command channel (design
  Section 7.2 as amended at execution: broadcast transport was
  rejected because a broadcast sender cannot be authenticated).
  Caller authentication is two-factor: (1) calling package is
  the Muse Widget app AND its signing cert SHA-256 equals
  `2746d2a2d6dbe0fda4271acd14f4e5ab990da4e9155e7f9e75ae07fca4b814da`
  (the widget app's public fingerprint, printed by its own
  build), (2) the pairing token for execute: generated here
  when Jonathan taps "Open pairing window" in MainActivity,
  claimable once inside 5 minutes, stored only in both apps'
  private prefs, revocable from either app, never logged.
- Execution reuses **ShellBridge.executeGated** (extracted
  from tick; the Worker channel now calls it too): identical
  ShellAllowlist gates, no new verbs. wear_install refused
  locally; shell templates still require the loopback bridge
  paired + on. Rate limit 30/min; refusals counted + logged;
  the synchronous Bundle return is the ack. Report carries
  `local_channel` (paired/count/last, never the token).
- **ContextBroadcasts** sends package-scoped CONTEXT_MODE to
  the pack on observed ground-truth mode changes (poke only).
- Phase 2 actuation machinery and its arming state are
  untouched by this version. Build guards + ShellAllowlist
  gate tests pass (ALL_PASS). APK SHA-256
  `a935fdf62c02afe98e16cf2eb71627016ac0b562d1b0d271c61a28c4af7be9c5`;
  staged, not yet installed as of 2026-11-12 (ADB lane down).

## v1.21.0 — loopback self-update (built + installed + PROVEN 2026-11-13)

- **Why:** ~2026-11-10 the phone forgot the VM's wireless-debugging
  pairing; v1.19/v1.20 installs were stranded for ~3 days because DA
  (by its v1.1 design) manages only its OWN loopback pairing and
  never an external client's authorization. Jonathan's ruling: the
  app was supposed to make the ADB connection stable — so v1.21
  removes external ADB from the release path entirely.
- **New native template `self_update`** (args `<url> <sha256>`,
  gate `ShellAllowlist.checkSelfUpdate`): https to any host, or
  http ONLY to the box tailnet host 100.85.53.70 (the manifest's
  one cleartext domain since v1.12); sha256 exact lowercase hex;
  URL/userinfo/charset rules mirror `wear_install_face`. The args
  are typed values and never become shell text.
- **SelfUpdateRouter flow:** streaming download with SHA-256
  verification into the app's external files dir → loopback shell
  `cp` to /data/local/tmp (system_server cannot read FUSE paths
  for install — proven live; /data/local/tmp works, full cp+pm
  sequence 3.4s) → stage "installing" mirrored to the Store BEFORE
  `pm install -r` runs, because the install kills the process and
  the command result may never post → ground truth is the report.
  Both shell argv arrays are fully hardcoded in the router.
- **Report fix (the blind-diagnosis defect):** `shell_bridge` now
  carries `self_update`: {version_name, version_code,
  last_update_time, stage, sha, detail, from_code, at}. Before
  v1.21 the report had NO app-version field at all. Snapshot
  reconciles a stranded "installing" to "installed" when the
  running versionCode differs from from_code OR lastUpdateTime is
  newer than the mirror (same-version reinstall case).
- **Proof (2026-11-13 01:32 EST):** v1.21.0 installed first via the
  restored external lane (re-pair completed 01:14 EST), then a
  `self_update` command served the final v1.21.0 APK (SHA-256
  `3a5290cc8ea046bb5fd0b26c438c6cdda1cb6734acd976ddf93b19b87904cbea`)
  from a one-shot HTTP server on the box (systemd-run unit
  `da-update-serve`, port 8795, tailnet bind). Box log shows the
  phone's GET at 01:32:22; `dumpsys` lastUpdateTime=01:32:31 —
  the app reinstalled itself 9 seconds after fetching, no external
  ADB involved. Post-update process healthy; relay commands
  executing (battery ok). Companion fix the same night:
  `adb-ensure.sh` now probes the daemon (raw CNXN) and reports
  PAIRING LAPSED vs ENDPOINT DEAD distinctly instead of guessing.
- **To ship the NEXT release:** build, rsync the APK to the box
  serve dir (verify sha on the box — an scp truncated silently
  once tonight), enqueue `self_update <url> <sha256>`, verify by
  report (`self_update.stage=installed`, version bumped) or
  dumpsys lastUpdateTime. External ADB is now the fallback, not
  the path.
- **Report-field whitelist trap (learned 2026-11-13, closing the
  v1.21 verification):** reports pass through TWO rebuilding
  sanitizers — the mode-sync Worker (`worker.js`
  handlePhoneBridgeReportPost) and the box device-relay
  (`~/device-relay/server.js`) — each constructs `shell_bridge`
  from a fixed field whitelist. A new report field that is not
  added to BOTH whitelists is silently stripped even though the
  app sends it (v1.21's `self_update` was stripped for ~1h until
  both were patched + Worker redeployed + relay restarted).
  Any future report-field addition ships with both whitelist
  entries in the same handling.

## v1.22.0 — Muse-app theme (built + installed 2026-11-13)

Aesthetic match to the official Muse app at Jonathan's order.
New `MuseTheme` (res/values/styles.xml + values-night): the
VDS palette decomposed from com.facebook.aura 13.0.0.4.159
(muse-ux-ui-rea/MUSE-DESIGN-TOKENS.md) applied to the
framework Material themes — colorAccent #0064D4 (dark
#007FFD), windowBackground #FCFCFC (dark #050505),
textPrimary #111112 (dark #F5F5F5) with the VDS alpha tiers
for secondary/tertiary text, control colors to match. The
manifest application theme moved from
@android:style/Theme.Material to @style/MuseTheme; no Java
changes, Phase 2 actuation untouched. Guards passed; cert
unchanged. APK 6,113,445 bytes, SHA-256
2a13dadb0a7af107a8a3ef8e2beffc044bf46777ef5eff48fe360fc5e36e775b.
Installed -r via the ADB lane, dumpsys verified (code 33);
MainActivity resumed with no crash after a test launch (the
verification screencap was black because the display was off
overnight; visual check lands when the app is next opened).

## v1.22.0 union addendum (2026-11-13, later)

The theme build above (SHA `2a13dadb…`) was compiled before the
v1.21 self-update sources merged, so it did not contain them.
The trees were unioned the same night: canonical sources are now
theme (v1.22) + self-update (v1.21) at versionCode 33, rebuilt as
APK SHA-256
`93dca12e049535e8766be8bb2d3d426de5cd4e589eba92ef160dd7a06c12b88b`
and delivered to the phone BY the self-update path itself (fetch
03:07:08 EST, lastUpdateTime 03:07:16 EST, dumpsys-verified
1.22.0/33) — the second live self-update, and the first carrying
a real version bump. This union build is the v1.22.0 of record.

## v1.23.0 — Phase 2 actuation REMOVED (built + installed 2026-11-13)

At Jonathan's order (2026-11-13 ~03:10–03:27 EST: disarm + remove
actuation from the app, fix it all, upstream), after the Nov 10–13
double-fire Sleep failures — the app's armed actuation and
mode-sync.sh fired the same Samsung mode switches seconds apart,
two writers cancelling each other out — the Phase 2 firing
machinery was **removed**, not just disarmed:

- `Actuation.java` and `RoutineFirer.java` **DELETED** (both
  trees). The arm switch, the per-mode routine-link UI and its
  shortcut-capture flow, the `K_ACT*` / `K_LINK*` Store keys, the
  report's `actuation` object, and every call site in
  `BridgeService.java`, `WorkerClient.java`, `MainActivity.java`,
  and `Store.java` are gone. Zero-reference proof + full record:
  `docs/v1.23-actuation-removal-2026-11-13.md`.
- The app is now **observe/report only** for house modes: ground
  truth, verdicts, and the Reconciler's shadow plan (what actuation
  *would* have done — it NEVER fires) remain; there is no arm
  switch anymore and nothing in the app can fire a routine.
- **mode-sync.sh is the sole phone-mode writer by construction**,
  not by gate state — the one-writer rule from the Sleep failure,
  enforced by there being no second writer left to fire.

**Build record:** versionCode 34 / 1.23.0; APK
`app/Muse-Device-Assistance-1.23.0.apk`, 6,105,253 bytes, SHA-256
`799b6e0f173c1f0e459dec3d7b22a6cd9b90bbccdcd270b1908aa9e3f6432013`,
same signer as v1.22.0 (family cert 4dcb45fa…7236).

**Install + verification:** delivered by `self_update`
(cmd-15cbe878-f991-4fca-9ab4-ad599903799d, enqueued 03:47:17 EST);
the phone fetched the APK from the box serve unit at 03:47:32 EST
(serve log, from the phone's tailnet IP). The overnight post-install
report was delayed by deep doze, and v1.24.0 (below) shipped on
this tree hours later: the fresh relay report of 2026-11-13
07:52 EST reads `self_update {version_name: 1.24.0,
version_code: 35, stage: installed, from_code: 34}` — code 34 is
v1.23.0, its direct predecessor — with **NO `actuation` field
anywhere in the report**, observed mode Home, and
`shell_bridge {paired: true, self_test_ok: true}`. The removal is
live-verified and carried forward into v1.24.0. The box serve
unit (da-update-serve, port 8795) was stopped after verification.

## v1.24.0 — phone file management (built 2026-11-13)

Jonathan (2026-11-11): "I mean local files on my phone such as the
downloads folder." Verification showed phone local files had ZERO
coverage — the S24+'s 43 paired-device commands include no file
command, the shell allowlist had no file template, the app
reported storage totals only, and no automation touched phone
Downloads. He chose "build it into Device Assistance."

**What shipped** (design: `docs/v1.24-phone-files-2026-11-13.md`):
seven NATIVE templates gated by `ShellAllowlist.checkFiles` and
executed by `FileRouter` via `java.io.File` — typed values, never
shell text (real names carry spaces the shell hygiene bans).
Folder slots are TOKENS code-mapped in the pure-Java `FilePlan`
(`download|documents|dcim|pictures|movies|music` — a path can
never be named); name slots are word args joined into ONE
direct-child name (separators / parent refs / dotfiles / controls
refused).

- `files_access` — All-Files-Access state + per-folder
  exists/readable. The ONLY op allowed without the grant.
- `files_summary` — per-folder recursive files/dirs/bytes/newest
  (scan cap 4,000 entries/folder, flagged when hit).
- `files_list <folder> [offset]` — direct children, newest first,
  pages of 40: `F|D | size | mtimeMs | name`.
- `files_hash <folder> <name…>` — streaming SHA-256 (≤1 GB).
- `files_move <folder> <dest-folder> <name…>` — rename, never
  overwrites, size-verified.
- `files_trash <folder> <name…>` — MOVE to
  `/storage/emulated/0/.muse-trash/<folder>/` + ledger line in
  `.muse-trash/ledger.txt` (collision → ` (2)` suffix). **There
  is no delete template; nothing is ever permanently deleted.**
  Restore = `files_move` back.
- `files_organize <folder>` — files loose direct children into
  Images / Documents / Archives / APKs / Audio / Video subfolders
  by extension (table in `FilePlan`). download/documents ONLY;
  files <1 h old never touched (in-progress downloads); dotfiles
  and crdownload/part/tmp never filed; cap 100 moves/run; returns
  per-category counts + skips + the moved list.

**Access gate — the grant IS the switch:** manifest declares
`MANAGE_EXTERNAL_STORAGE`; every op except `files_access`
requires `Environment.isExternalStorageManager()`, granted ONCE
by Jonathan (MainActivity's new **Phone files** section → "Grant
All Files Access", which also carries an "Inventory Downloads
now" button + last-op state). No Store toggle, no scoped-storage
fallback — a partial view would silently under-report, the exact
defect this feature fixes. Without the grant, ops refuse typed
`files_access_not_granted`. Drive via the usual driver, singly:
`phone-bridge-cmd.sh enqueue files_list download`.

**Report:** `shell_bridge.files {access_granted, last_op,
last_detail, last_at}` (state only, never file names) — whitelisted
in BOTH report sanitizers in the same handling (mode-sync Worker
deployed 2026-11-13 with bindings preserved; box device-relay
patched + restarted), per the v1.21 lesson.

**Build record:** versionCode 35 / 1.24.0 on the v1.23.0 tree; gate
suite ALL_PASS incl. ~35 new v1.24 cases (gates + FilePlan filing
rules); full build guards green (75 app classes); APK
`app/Muse-Device-Assistance-1.24.0.apk`, 6,113,445 bytes, SHA-256
`23c69c93f410a5daa5ec58155d8e10063284cc80ae290cbc9a51756d5f7ac316`,
family cert unchanged (4dcb45fa…7236). Delivery: rsynced to the
box serve dir (sha verified on-box), `self_update` enqueued
cmd-501ed435 with a 6 h TTL — the phone was not fetching commands
at ship time (overnight doze; earlier commands also pending), so
the install lands on its next fetch cycle; verification = a fresh
report at 1.24.0 + a `files_access` result from the new build,
then `files_list download` goes live the moment Jonathan makes
the one-time grant.

**Live verification + first management pass (2026-11-13, later):**
Jonathan granted All Files Access in-app ("Done"); `self_update`
cmd-501ed435 delivered 04:34 EST on the phone's next fetch cycle.
`files_access` (cmd-7277371b) returned **granted=true** with all
six folders present + readable — v1.24.0 LIVE-VERIFIED. First
inventory (cmd-acae6ff8): download 572 files / 25 dirs / 4.88 GB ·
documents 6 files · dcim 2,375 files / 54.4 GB · pictures 3,985
files / 2.17 GB (scan capped) · movies 383 / 401 MB · music 4 /
20 MB. First pass: five `files_organize download` runs filed
**474 files** (Documents ~326, APKs ~78, Images ~50, Archives ~19,
Video 1) into category subfolders + 2 in documents; Download went
from 536 loose children to **67** (category dirs + genuinely
ambiguous loose files: extensionless APKs, .apkm, .macro/.mdr,
.ics). Loose sensitive files noted in the first list page
(Google Passwords.csv, github-recovery-codes.txt) were filed
on-device by category like everything else — never read, never
uploaded.

**Standing automation (2026-11-13):** cron `phone-files-weekly`
(owner goal:drive-and-onedrive-organization, Sundays 07:22 ET,
right after drive-organizer-weekly) runs the weekly pass —
files_access gate → files_summary → organize download+documents
→ verify — under hard rules: media folders inventory-only,
never trash/delete, nothing leaves the phone; it reports as the
Phone Files line alongside the Drive+OneDrive weekly report.

**v1.36.0 — subfolder navigation + image fetch (built +
installed + live-verified 2026-11-24, Jonathan's order after the
ABG audit's phone pass hit both v1.24 limits).** Two extensions,
no other namespace touched. (1) `files_list` navigates
subfolders via an explicit marker: `files_list <folder> ::
<segment...> [offset]` — without `::` the v1.24 shape
(`<folder> [offset]`) is byte-for-byte unchanged. Each segment
is ONE argv element (quote names with spaces), `FilePlan.segmentOk`
rules (no separators / parent refs / dotfiles / controls), depth
cap 4; the header gains `sub=<a/b>` and the router
canonical-checks containment inside the mapped base (symlink
defense). (2) `files_get <folder> [segment... ::] <name...>`
fetches ONE image (jpg/jpeg/png/webp/gif) to Muse: the router
hashes the original, POSTs base64-in-JSON to the relay's new
`/files/fetch` route (screen-frame discipline; relay verifies
SHA-256 + magic bytes, stores `store/files_fetch_latest.<ext>`
+ a `files:fetch` meta), and the result carries `size`,
`sha256` (of the ORIGINAL) and `ref=files/fetch.bin`. Hard cap
2,500,000 bytes, typed `files_too_large` above it — never
downscaled or truncated, so the delivered bytes always verify
against the reported hash. Typed errors: not_an_image,
not_a_file, files_too_large, empty_file, bad_subfolder_path,
files_upload_failed. Pull the delivered file with scp from the
box store and sha256sum it before opening. Gate suite 332 PASS
ALL_PASS (32 new); APK 6,290,317 B, SHA-256 b19968c1…57c3,
family cert unchanged; self_update cmd-939e2b63, report
2026-11-24T19:38:00Z shows 1.36.0/51 installed from code 50.
Live proofs, singly: files_access granted; `files_list
pictures :: Instagram` returned 35 real entries; `files_get` on
a stats.fm share PNG delivered bytes whose VM-side SHA-256
matched the phone-reported hash exactly, visually confirmed.
Record: project `docs/v1.36-files-subfolders-fetch-2026-11-24.md`.
GitHub Release v1.36.0 still owed via the browser lane
(connector release tools are read-only, same as v1.35).

**v1.38.0 — camera snapshots (built + installed 2026-11-29;
`camera_status` live-verified, capture awaits Jonathan's
enable).** Built from Jonathan's 2026-11-26 question (can Muse
have camera access during a voice-mode call) under his standing
PROCEED order. The voice session is audio-only, so the shape is:
fire `camera_snap`, view the uploaded still, speak about it in
the live session. Two native templates, gated by the dedicated
`ShellAllowlist.checkCamera` (typed values, never shell text, no
shell form): `camera_status` (no args; switch + CAMERA
permission state; never captures; always answers) and
`camera_snap [rear|front]` (default rear; Camera2, one still
JPEG, largest size capped ~12 MP, downscaled/re-encoded only if
over the 2,500,000-byte cap; result carries bytes, sha256,
uploaded, ref=camera/snap.bin, id). Upload: POST to the relay's
new `/camera/snap` (SHA-256 + JPEG magic verified relay-side,
one snap slot `store/camera_snap_latest.jpg`, meta at
`/camera/snap-meta`, binary at `/camera/snap.bin`) — pull the
image from the box and verify its SHA-256 against the command
result before viewing, exactly like files_get. Gates, both
Jonathan's alone: the in-app **Camera switch** (default OFF;
while off, `camera_snap` refuses `camera_module_disabled` —
never flip it for him) and the CAMERA runtime permission
(refuses `camera_permission_not_granted`). Busy camera refuses
`camera_busy` once; TV/Duo refuse `profile_gated`. By design
there is NO streaming and NO background/silent capture: one
command, one photo, system camera indicators as normal.
Report: `shell_bridge.camera {enabled, permission_granted,
last_snap_at, last_status, last_sha256}`. Gate suite 348 PASS
ALL_PASS (13 new); APK 6,298,509 B, SHA-256 97b50a68…46a5,
family cert unchanged; self_update cmd-a99617ed, fresh report
2026-11-29T10:43:17Z shows 1.38.0/53 installed from code 52
with camera {enabled:false, permission_granted:false};
`camera_status` cmd-842ea70b ok in 1 ms. First live snapshot
waits on Jonathan: flip the Camera switch in the app's Camera
(v1.38) section and grant the Camera permission prompt.
Record: project `docs/v1.38-camera-snap-2026-11-29.md`. GitHub
Release v1.38.0 still owed via the browser lane (connector
release tools are read-only, same as v1.35 to v1.37).

## v1.25.0 — screen sharing + takeover (built + installed 2026-11-13)

Jonathan's order (2026-11-13 19:59 EST): Muse can see the phone's
screen and take it over as needed. Design:
`docs/v1.25-screen-sharing-design-2026-11-13.md`; execution record:
`docs/v1.25-screen-sharing-2026-11-13.md`.

**Shape — an optional module, same posture as voice/files.** The
in-app "Screen sharing (v1.25)" switch (`screen_enabled`, default
OFF) is Jonathan's alone. While off, every action verb refuses
`screen_module_disabled` — the capability does not exist.
`screen_status` always answers; `screen_stop` is exempt from the
gate (a live stream must never be stranded by the switch).

**See — two doors, because Android has two.**
- `screen_shot`: one frame via the accessibility service's
  `takeScreenshot` (config gained `canTakeScreenshot=true`).
  No per-session consent — the standing accessibility grant is
  the gate. Scaled to ≤1080 long edge, JPEG q68, uploaded to the
  relay. A FLAG_SECURE window in front refuses (platform rule).
- `screen_start` / `screen_stop`: a MediaProjection stream.
  **Consent is a system dialog Android shows EVERY session; no
  app can bypass it and this one does not try.** A remote start
  tries to surface the consent activity, ALWAYS posts a tappable
  "Start screen sharing" notification, and returns
  `consent_required` — never claim a stream exists until
  `screen_status` shows `streaming=true` with fresh frames.
  `ScreenCaptureService` (mediaProjection FGS; persistent
  notification with a Stop action; long edge ≤720; ~4 fps JPEG
  q55; frames POSTed base64-in-JSON to the relay) auto-stops
  after 10 minutes. While streaming it also drains the relay's
  fast-input queue every ~750 ms, so viewer input lands near-live
  instead of waiting out the 60 s bridge cycle; every fast input
  is RE-validated on-device (the queue is a transport, never an
  authority).

**Take over — accessibility only, never shell `input`.**
`screen_tap <x> <y>`, `screen_swipe <x1> <y1> <x2> <y2> <ms
50..2000>`, `screen_key <back|home|recents|notifications|
quick_settings|lock>`, `screen_text <words…>` (SET_TEXT on the
focused editable), `screen_find_tap <label words…>` (exact
text/content-description match, case-insensitive). Gestures run
through `VoiceAccessibilityService.screen*Px/screenGlobal/
screenTypeText/screenFindTap` via `dispatchGesture` + latch.
**screen_text is SET_TEXT, never append (proven 2026-12-05, the
Faviola fragment):** a second `screen_text` call REPLACES the
field's whole content, and one call reliably lands only about
92 chars (a longer joined string is cut at a word boundary).
Typing a long message in chunks therefore silently deletes the
earlier chunks, and the final send carries only the last chunk.
Rule: one message = ONE `screen_text` call of at most ~90 chars;
anything longer is split into multiple SENDS at sentence
boundaries, each typed once and sent before the next is typed.
Always screenshot the composer and read the full text back
before tapping Send.
**Coordinates are normalized 0..1000 on both axes** on every
lane (bridge, fast queue, viewer); `ScreenGestures` scales to
real pixels on-device. Gates: hygiene-path validators for
coords/keys; dedicated `checkScreenText` for text/label (control
chars banned, 256/arg, 1000 joined) because that text legitimately
carries spaces/punctuation and never becomes shell.

**Relay side.** All three repo relay copies + the deployed box
relay gained: `POST /screen/frame` (JPEG magic check, 2 MB cap;
latest frame stored as a BINARY file `store/screen_latest.jpg`),
`GET /screen/frame.jpg` (raw), `GET /screen/meta`,
`POST /screen/state`, `POST`/`GET /screen/input` (validated;
cap 50; GET drains), `GET /screen/view` (self-contained viewer
page — live frame, click=tap, drag=swipe, key buttons, type/find
boxes, start/stop via bridge enqueue). A `__relayRaw` response
shape was added to the JSON-only plumbing for the JPEG + HTML.
Report sanitizer gained the `screen` whitelist (state only).
**Drift caught + fixed in this handling:** the repo relay copies
were MISSING the box's v1.21 `self_update` and v1.24 `files`
sanitizer blocks (box-only since their deploys); they were ported
back into all three repo copies, and the merged repo relay was
verified a strict superset of the deployed file (zero box-only
lines) before it replaced it (box backup:
`server.js.bak-20261113-pre-v125-screen`).

**Driving it:** `tools/screen.sh` — `shot` (enqueue + wait +
download), `start`, `stop`, `status` (relay meta + bridge
status), `tap|swipe|key|text|find` (fast queue while streaming,
bridge lane otherwise), `fetch` (frame → `screen-out/latest.jpg`),
`view` (prints the viewer URL; reads the relay token from the
local token file — the URL is for Jonathan's browser on the
tailnet). Frames only ever go to the configured relay base;
frames are never written to phone storage; the consent grant is
memory-only, never persisted or logged.

**HA endpoint screen routes (fixed 2026-12-03, the Fold8 Twilight
setup):** the Fold8's configured base is this VM's Home Assistant
(the v1.42 HA cutover), and the HA integration answered every screen
route with a typed 501 — frames were silently dropped while the app
reported `uploaded=true` (its `postFrame` counts any HTTP >= 200 as
success, 501 included, so `uploaded=true` NEVER proves a frame
landed; proof is fetching it back: fresh `received_ms` in
`/screen/meta` + matching byte size). Implemented in the HA
integration (`custom_components/muse_device_assistance/__init__.py`,
backup `__init__.py.bak-20261203-screen`): POST `/screen/frame`
(JPEG-magic-checked base64, stored as `.muse_screen/<device>.jpg`
under the HA config dir), GET `/screen/frame.jpg`, GET
`/screen/meta`, POST+GET `/screen/state`, POST+GET `/screen/input`
(drain semantics, app re-validates on-device). Took one HA restart
(~4 min stop+start). Live-verified the same night: `screen_shot`
1080x815 frames fetched from HA and viewed, full Twilight setup
driven by shot → tap/swipe → shot. `/screen/view` is still 501 on
the HA endpoint (the box relay keeps its viewer); drive from chat
with shot/fetch instead. On the HA lane, enqueue via the
`muse_device_assistance.enqueue_command` service and poll
`/phone-bridge/command-status` (the `tools/screen.sh` bridge lane
targets the box relay and does not reach HA-enrolled devices).

**Keep the screen awake while driving (Jonathan's order,
2026-12-03; lane framing corrected the same night by his ADB-fix
order):** a screen-driving session must not die to the lock
screen mid-task. Protocol, in order:
1. Shell lane ready (the normal state on ANY network since the
   v1.43.0 loopback fix; `settings_*` ride it): read the current
   timeout first (`settings_get system screen_off_timeout`),
   raise it for the session (`settings_put system
   screen_off_timeout 1800000`), and RESTORE the original value
   before the session ends — a raised timeout left behind is a
   defect, not a convenience.
2. Shell lane down (`adb_unavailable`): a down lane is a DEFECT
   to report, never an expected network condition — the bridge
   is loopback and works on cellular since v1.43.0, so do not
   narrate "the phone is on cellular" as an explanation. While
   it is down, keep the command cadence tight so real
   interactions keep resetting the idle timer, drop a harmless
   status-bar keep-alive tap (`screen_tap 500 12`) into any idle
   gap over ~60 s, watch screen state in the DA report /
   `screen_status`, and if the screen does lock, recover with
   the `unlock` verb (wakes + unlocks, verified end state)
   instead of declaring the session dead — and surface the lane
   failure itself as a bug, with the report's `adb` block as
   evidence.
3. Either way, verify by read-back (report `screen_on`, a fresh
   frame), never by assuming the last command kept it awake.

**This protocol is a mandatory pre-flight for EVERY screen-driving
or app-launch session, not a screen-sharing footnote (lesson
2026-12-05, the Faviola WhatsApp send):** a worker skipped it,
the phone re-locked in under a minute between the bridge's
~60 s command cycles, and the session was wrongly reported back
as "Jonathan needs to unlock and hold the phone himself." That
report shape is banned. Rules: (1) raise
`screen_off_timeout` to 1800000 BEFORE the first app_launch or
screen command of the session and restore it at the end, even
when the session fails; (2) a mid-session re-lock is a recovery
step (`unlock`, verified), never a stop condition and never a
user task; (3) if queued commands stop executing entirely, that
is a lane defect to diagnose in the same handling (fresh DA
report age, `shell_bridge` state, the report's `adb` block,
command-status of the stuck commands, HA lane health), not a
blocker to hand back; surface it as a bug with that evidence;
(4) plan the command sequence around the ~60 s bridge cycle:
batch intent per command, keep cadence tight, and never start a
multi-step drive without the raised timeout in place first.


**Build record:** versionCode 36 / 1.25.0; gate suite ALL_PASS
incl. ~30 new screen cases; build guards green (86 app classes);
APK `app/Muse-Device-Assistance-1.25.0.apk`, 6,125,733 bytes,
SHA-256 `680bb5e7de9cd02d5880d3b9a7520f2ad0f4f201c3b7df9dfdcaf24b2e911d0e`,
family cert unchanged. Install via `self_update` cmd-68e20790:
phone fetched the APK from the one-shot box serve unit the second
the command delivered; verified by the next report —
`self_update {1.25.0, code 36, stage installed, from_code 35}` +
`shell_bridge.screen` present. `screen_status` live-verified the
same night (cmd-1af87f4d: `enabled=false accessibility=true
streaming=false frames=0`).

**Live-verified 2026-12-03 (supersedes the not-yet note this
replaced):** Jonathan flipped the Screen sharing switch and the
accessibility grant on the Fold8; `screen_shot` frames were
fetched + viewed and taps/swipes/find driven live through the HA
endpoint routes above (the full Twilight setup). Still owed: one
MediaProjection stream start/stop cycle (`screen_start` consent +
streaming frames). Until then the connector keeps them
EXTENSION-with-reason. TV profile refuses all screen ops.

## v1.26.0 — Duo companion: Surface Duo wake ritual (built 2026-11-14; NOT installed anywhere yet)

Jonathan's order (2026-11-14): the Duo wake ritual ships as an
APP feature, not a ROM fork (the `jonathancruzate/duo-de-muse`
fork stays as fallback). Design + build record:
`docs/v1.26-duo-companion-2026-11-14.md`.

**Third runtime profile — Duo.** `DeviceProfile.isDuo()` keys on
the Duo's build identity (`Build.DEVICE`/`PRODUCT` containing
`surfaceduo`, or MODEL containing "surface duo"); it cannot
trigger on the S24+ or the Shield, and every Duo behavior sits
behind it. Wire identity `device="duo-bridge"`, `profile="duo"`
(the shield-bridge precedent): the relay keeps the Duo's report
at `duobridge:report` and its commands in the `duobridge:*`
queue — fully separate from the phone's `phonebridge:*`.

**Profile gates (TV pattern).** OFF on Duo: Samsung mode ground
truth / reconciler (verdict always "unknown", never an ack),
house-mode desired fetch (hence no transport directives — the
Duo's relay base is only what Jonathan typed in setup), push
channels, wear routing, Launcher Pack local channel. ON for Duo
(unlike TV): the loopback shell bridge, the voice module, and
screen sharing. BridgeService auto-starts at boot + app open
(station precedent); the Duo section of MainActivity renders
only under `isDuo()`.

**The ritual (`DuoRitual`).** A dynamic `ACTION_USER_PRESENT`
receiver in BridgeService posts to the ritual's own thread. One
evaluation: ritual switch (`duo_ritual_enabled`, Jonathan's,
default OFF) → 2-min debounce + in-flight latch → voice gates
(closed gate = quiet skip, logged + reported, never a half-fire)
→ already-live session skips → posture gate → panels prop
ensured → voice fire. Every outcome string lands in the
report's `duo` object (`last_result`, `fires`, `last_fire_at`,
`panels_prop`, `posture_source`) — skips are observable.

**Posture (`DuoPosture`) — framework only, on purpose.** The
build's dex guard bans androidx in app code, so Jetpack
WindowManager / the surface-duo-sdk `screenmanager-wm` route is
reference-only. Signals: (1) hinge angle sensor
(`Sensor.TYPE_HINGE_ANGLE`, ≥160° = open flat), (2) display
geometry (both panels lit ⇒ ~2700 px long side), (3) neither ⇒
USER_PRESENT alone (ratified fallback). A positive "not flat"
skips; no signal never blocks. **UNVERIFIED on the GSI:** hinge
HAL exposure + window-metrics semantics under the two-panel
policy — calibrate from `posture_source` in the first real
reports, don't assume.

**Panels prop — two new FIXED shell templates** (zero args;
property + value are compile-time constants): `duo_panels_on`
(`setprop persist.debug.phh.duo.panels true`), `duo_panels_get`
(read-back). Usable by the ritual on-device and by Muse via
`phone-bridge-cmd.sh enqueue --device duo-bridge duo_panels_on`.
Gate suite extended — ALL_PASS.

**Voice fire (`VoiceBridge.executeDuoRitual`).** The combined
`voice_call` mechanics with two Duo differences: the typed text
is the payload itself — `DUO_OPEN_PAYLOAD` ("Jonathan just
opened his Surface Duo — Duo wake ritual. Speak first."; the
v1.14 prime pattern, since protocol-v2 staging is a chat-side
act and the ritual is device-originated) — and there is NO
float-back: `VoiceState.duoRitualFire` makes the accessibility
service suppress the PiP return, so Muse stays full-panel.
The v1.16/v1.17 CONNECTED hold applies unchanged. Phone
`voice_call` behavior is untouched.

**Relay.** All three repo copies (`relay/`, `relay-vm/`,
`vm-endpoint/`) gained the duobridge identity: `cmdPrefix`,
report key + GET, `findCmd`, `duo_pending` in the status
listing, and the `duo` report-object whitelist. Smoke-tested
end-to-end on a scratch instance (queue isolation from the
phone proven). **DEPLOY ORDER MATTERS:** the deployed box/VM
relays still run the old code, under which a `duo-bridge`
report would fall through to `phonebridge:report` and OVERWRITE
the phone's report — update the relay files + restart BEFORE
configuring the Duo's Worker settings. The screen fast lane
stays single-tenant (phone); the Duo uses the bridge lane for
`screen.*`.

**Build record:** versionCode 37 / 1.26.0; guards green (91 app
classes); APK `app/Muse-Device-Assistance-1.26.0.apk`,
6,133,925 bytes, SHA-256
`e376c39970a3bb62cb43f742c76e837797019d5919a331d90f69b6d90406399d`,
family cert unchanged. **NOT deployed** — the phone stays on
v1.25.0; no `self_update` fired. Duo install + Jonathan's
on-device steps (relay base/secret, loopback pairing + self-test,
voice + accessibility gates, screen switch, ritual switch, Muse
sign-in) are listed in the record doc, in order. Nothing about
the Duo is live-verified yet: first proofs owed are a duobridge
report on the updated relay, a `duo_panels_get` round-trip, one
test-fire outcome string, and one real open-flat-unlock greeting
with its `posture_source` read-back.

## v1.27.0 — native-first execution + fail-fast ADB lane (built + deployed 2026-11-18)

The P0 lag fix. Parent record: `docs/lag-diagnosis-2026-11-18.md`
(the 260 s nav_open failure while Jonathan drove on cellular).
Execution record: `docs/v1.27-native-first-2026-11-18.md`.
Jonathan's governing directive: the app should be as native as
possible — every capability that can execute natively in-app
does; the loopback ADB shell bridge is diagnostics-only now.
(Version note: 1.26.0/code 37 was the Duo companion build of
2026-11-14, never installed on the phone; this build is
1.27.0 / versionCode 38 so the number was not reused.)

What an operator needs to know:

- **Native templates** (gated by `ShellAllowlist.checkNative`,
  executed by `NativeCommands`, no shell text, no ADB, work on
  any network): `app_launch`, `nav_open` (both launch from the
  accessibility-service context and VERIFY the foreground
  actually changed; non-arrival is a typed `bal_blocked`, never
  a false ok), `media_play_pause`/`media_next`/`media_previous`,
  `media_volume`/`media_volume_set`/`media_volume_get`
  (AudioManager), `screen_foreground` (accessibility foreground
  cache, O(1)), `dnd_on`/`dnd_off` (NotificationManager — needs
  the Notification Policy Access grant; without it the op
  refuses typed `policy_access_not_granted`). `flashlight` was
  already native.
- **Fallback rule**: a native `bal_blocked` or
  `policy_access_not_granted` result retries through the shell
  form ONLY when the ADB lane is ready (at home). Off Wi-Fi the
  typed native error is the final answer — no time is burned.
- **Shell bridge = diagnostics only** (`battery`, `getprop_model`,
  `settings_*`, `logcat_tail`, `dropbox_print`,
  `deviceidle_whitelist`, `standby_*`, `role_holders`, voicemail
  role pair, self_update's `cp`/`pm install` leg), and it now
  FAILS FAST: typed `adb_unavailable` in <1 s when the lane is
  provably down, ~5 s cap on off-network endpoint attempts, no
  Wi-Fi-host attempt when `wifi_ip` is empty, NO retry pass on
  connect failures. Worst case ~10 s (was ~260 s).
- **Check `shell_bridge.adb_ready` in the freshest report before
  enqueueing any shell template.** New report fields:
  `adb_ready`, `adb_down` (Wi-Fi-loss flag; a NetworkCallback
  reaps on loss and proactively reconnects on join),
  `dnd_policy_access`.
- **Commands no longer ride the 60 s cycle**: a dedicated
  command thread polls every 7 s and drains until empty, so a
  slow execution never blocks reports or push again. The
  enqueue-singly rule still stands (the queue is newest-first;
  batch enqueues strand).
- **DND**: fully native the moment Jonathan grants Notification
  Policy Access to the app in system settings; until then the
  shell fallback carries it at home. Do not claim native DND
  until a report shows `dnd_policy_access: true`.
- **Do NOT fire a live `nav_open` as a self-test.** The
  supervised Maps-foregrounding-during-a-call test is
  Jonathan's, scheduled with him.
- Deploy state at shipping (2026-11-19T00:46Z): `self_update`
  cmd-2db935b4, phone downloaded the APK from the box serve
  (tailnet port 8797 — 8795/8796 belong to other relay-family
  listeners now) per the serve log; the post-install report was
  still outstanding at record time (app silent since the
  install window, phone up on Wi-Fi/tailnet). Verification
  addendum lives in the execution record.

## v1.28.0 — link_open: start a virtual-appointment session on the phone (built + staged 2026-11-19; INSTALLED 2026-11-22 via the phone's update to v1.30.1, but LIVE PROOF FAILED 2026-11-22: cmd-12383262 + cmd-7718d414 both `bal_blocked` under active use — foreground stayed in Twitter/Gmail, never the meeting app; one anomalous ok read retracted after settle-verified re-reads. Launch-path fix in progress.)

Execution record: `docs/v1.28-link-open-2026-11-19.md`. Built for
Jonathan's virtual-appointment auto-join system (skill
`local-virtual-appointment-autojoin`): when he is not home, the
appointment's join link gets opened on the phone.

- **New native template `link_open`** (gated by the dedicated
  `ShellAllowlist.checkLinkOpen`, executed by
  `NativeCommands.openLink`; NO shell form exists): an
  `ACTION_VIEW` intent with the join URL, issued from the
  accessibility-service context, foreground-verified against the
  host's expected packages (native meeting app or Chrome /
  Samsung Internet) within ~2.5 s; non-arrival is typed
  `bal_blocked`, accessibility-down is `bal_unverified`, never a
  false ok.
- **Validator**: https ONLY; host on the meeting allowlist (the
  list lives in one place, `ShellAllowlist.meetingHostOk`:
  `zoom.us` + subdomains, `meet.google.com`, `teams.microsoft.com`,
  `teams.live.com`, `webex.com` + subdomains, `gethealthie.com` +
  subdomains incl. `secure.gethealthie.com`, `doxy.me` +
  subdomains, `teladoc.com` + subdomains, `amwell.com` +
  subdomains); NO userinfo; no whitespace/quotes/backticks;
  reassembled length cap 512. Lookalikes (`zoom.us.evil.com`,
  `evilzoom.us`) refuse by construction.
- **Arg packing (relay discipline)**: the relay slices each arg
  at 256 chars, so the URL travels in 1..3 chunks reassembled
  on-device by concatenation. Caller rule: split the URL at 200
  chars; most join links fit in one chunk (the Health Loft Zoom
  proof shape is ~66 chars). Enqueue SINGLY, as always:
  `phone-bridge-cmd.sh enqueue link_open <chunk> [chunk...]`.
- Gate suite **252 PASS, ALL_PASS** (31 new link_open cases).
  APK 6,142,117 bytes, SHA-256
  `9c2fdc53352f04ff42ed857ae741ec1451aae95c63f4597971e6044cef57d989`,
  family cert unchanged; badging versionCode 39 / 1.28.0.
- **Install state: STAGED, blocked on the same app-not-cycling
  state that left v1.27.0 unverified** — the freshest relay
  report is still 2026-11-19T00:40:50Z on v1.25.0 (code 36).
  APK is on the box serve (tailnet :8797, sha re-verified from
  the served bytes) and `self_update` cmd-c6169d3a is enqueued
  singly with a 6 h TTL; it installs on the app's next cycle
  (recovery: Jonathan opens the app once). The first fresh
  report settles it: expect `self_update {1.28.0, code 39,
  stage installed}`.
- **Do NOT fire a live `link_open` while Jonathan is in an
  appointment** (it foregrounds a meeting app on his phone).
  The owed live proof, when he is not in one: enqueue
  `link_open https://meet.google.com/` singly and read back
  `foreground=com.android.chrome` (or the Meet app).

## v1.29.0 — Duo debug mode (built + verified on the Duo, 2026-11-21)

- **What**: a debug mode for the Duo wake ritual, ordered by
  Jonathan ("every time the duo wakes up you start thinking I
  called you from across the room"). While debug is ON, a wake-up
  still runs the ritual evaluation, but the evaluation stops
  right after the ritual-switch check with outcome
  `debug_suppressed`: no voice session, no typed payload, no
  panels work. A cumulative suppressions counter is kept.
- **Store**: `duo_debug` (bool), `duo_debug_set_at` (epoch ms,
  the TTL authority), `duo_debug_suppressions` (cumulative).
  Effective state is computed, never trusted raw: debug counts
  as OFF 60 minutes after it was set (TTL 3,600,000 ms), and
  BridgeService start clears a set flag (the boot clear; the
  same path runs on any bridge restart).
- **Bridge templates** (FIXED, no args, native; they flip an
  in-app Store flag, so they have no shell form):
  `duo_debug_on`, `duo_debug_off`, `duo_debug_get`. The get
  returns the effective state, e.g. `duo_debug=on set_at=<epoch>
  suppressions=<n>`. Registered in `ShellAllowlist`
  NATIVE_TEMPLATES + `checkNative`, executed in
  `NativeCommands`. No profile gate (the flag is only read by
  the Duo ritual; the Duo queue is the only lane that sends
  them).
- **MainActivity**: Duo section gained the checkbox "Duo debug
  mode: wake-ups evaluate but never greet (auto-off after
  60 min)" wired to the same Store keys, and the Duo status
  text gained a "Debug mode: ..." line with the suppressions
  count. `DuoRitual.snapshot()` also carries `debug`,
  `debug_set_at`, `suppressions` (note: the deployed relay
  report sanitizer does not whitelist those three keys yet;
  `last_result` IS whitelisted, so `debug_suppressed` shows in
  the duo report regardless).
- Gate suite **263 PASS, ALL_PASS** (11 new duo_debug cases;
  v1.28 was 252). APK 6,142,117 bytes, SHA-256
  `014ed2db3f4c09f07b7b27b2f85a01241bb9ce79b4ccaedcac3bf20fa02c6cec`,
  family cert unchanged; badging versionCode 40 / 1.29.0.
- **Install + verification on the Duo (2026-11-21)**: installed
  via the PC adb lane (`adb install -r`), read back
  versionName 1.29.0 / versionCode 40. Verified on device:
  (1) the Duo section toggle turns debug on and the status line
  reads "Debug mode: ON (fire suppressed)"; (2) after a
  force-stop + relaunch, the status read "Debug mode: off",
  proving the clear-at-bridge-start behavior live; (3) with
  debug re-enabled, the app's Test ritual evaluation returned
  **Last evaluation: debug_suppressed**, suppressions went
  0 to 1, and Ritual fires stayed at 12 (no voice fire, no
  payload). Debug was left OFF. Synthetic keyevent sleep/wake
  cycles do not produce USER_PRESENT on this ROM (lock type is
  none), which is why the proof used the Test ritual path
  through the same evaluate code; the two real USER_PRESENT
  fires that morning (11:02 and 11:12, pre-update code) confirm
  the broadcast path itself is live.
- **Bridge-lane caveat**: the Duo app has never been configured
  with the Worker relay (MainActivity reads "Worker configured:
  false", "Last report: never"; entering the relay base +
  secret on the Duo is Jonathan's setup step from the v1.26
  doc). A `duo_debug_on` enqueued to the duo-bridge queue
  (cmd-2feec606-3b12-4bec-a929-d677fc29b584) therefore sat
  pending and the relay read-back could not be exercised; the
  templates are gate-verified and will answer as soon as the
  Duo drains its queue. The panels prop behavior, the ritual
  switch semantics, and all phone-profile behavior are
  unchanged; the alpha two-panel policy stays OFF.

## Voicemail module: optional, off by default (v1.30.0)

### v1.30.1 component gating (DEC-0017 condition 1, 2026-11-21)

v1.30.1 (versionCode 42) makes the off-by-default gate OS-level.
While the module is disabled, VoicemailModule disables the dialer
qualification components (VoicemailDialActivity, VoicemailInCallService,
VoicemailVvmService, VoicemailInCallActivity) at the PackageManager
level, reconciled on every app and service start and on every toggle
change, so a freshly installed or upgraded app does not sit
dialer-eligible from the manifest alone. While enabled, the
components are set ENABLED explicitly. VoicemailExportActivity is
not gated: it answers MODULE_DISABLED when the module is off. The
report's voicemail object carries components_enabled and
components_reconciled_at. Record: docs/v1.30.1-component-gating-2026-11-21.md.

The Muse Voicemail fold-in (Jonathan's order, 2026-11-21). The
standalone Muse Voicemail app (com.jonathancruzate.metamusevoicemail,
v1.2.0) is DEPRECATED: do not install or use it. Its capability now
lives in this app as the Voicemail module. Record:
`docs/v1.30-voicemail-module-2026-11-21.md`. Automation:
`~/workspace/muse-device-assistance/voicemail-automation/`
(voicemail-borrow.sh, tag-lines.py, voice-check.py; state.json and
voice-state.json carried over with watermarks intact).

* Optional and OFF by default: Store key vm_enabled, flipped only by
  Jonathan in MainActivity ("Voicemail (optional)" section). While it
  is off, the capability does not exist: the `voicemail_export` verb
  refuses typed and the export activity writes
  `status: MODULE_DISABLED`.
* Borrow-and-hand-back only, never permanent: READ/WRITE_VOICEMAIL
  only take effect while the app holds ROLE_DIALER, and Fi's platform
  VVM type is vvm_type_disabled, so the app can never be a working
  permanent default. The borrow script snapshots the holder, takes
  the role, fires VoicemailExportActivity, pulls
  Download/MuseVoicemailExport.txt, and restores Samsung
  (com.samsung.android.dialer), with an EXIT trap plus an explicit
  restore before reporting. Never leave Device Assistance as the
  default dialer; a restore that cannot be verified is the loudest
  failure this system has (BORROW_RESULT RESTORE_FAILED, exit 6,
  surface immediately).
* The borrow is the FALLBACK, not the default (Jonathan's correction,
  2026-11-13): the primary lanes need no borrow. Text leg: Fi texts
  each personal-line (609) voicemail transcript as an SMS in Google
  Messages (thread with his own number, format "New voicemail from
  +1 XXX-XXX-XXXX (MM:SS):"), readable via device message.search,
  query "New voicemail from". Voice leg: public-line (Google Voice,
  631-619-3585) transcripts arrive in voice-noreply@google.com "New
  voicemail" emails, covered forward by voice-check.py. The borrow
  covers provider rows whose transcript never arrives in either lane,
  read/new state, and full-inbox sweeps. Borrow only on a real
  trigger or Jonathan's ask, no timer polls.
* Provider facts: carrier is Google Fi; the Fi app mirrors voicemail
  into the shared provider, and the provider inbox MIXES BOTH LINES
  (personal 609 and public Voice 631). A provider row alone cannot
  say which line it came in on; a voice-noreply email at the same
  minute proves the Voice line. Tag provenance with tag-lines.py and
  never upgrade "no Voice notification" into a certainty claim.
  Census at automation time: 161 rows, about 74 percent carrying
  Fi's literal "Transcript not available" placeholder, only 10 of
  161 with downloaded audio. Where the transcription is that
  placeholder, the content is unknowable from the export: say
  exactly that, never invent content. Voice-only history: 1,301
  Voice voicemails (Aug 2021 to Oct 2026) never reached the provider
  and only 285 carry an email transcript; neither mailbox contains
  the other, and the pre-2026-11-03 Voice archive is deliberately
  not swept.
* Export format: header "MUSE-VOICEMAIL-EXPORT 1.30.0", fields
  status (OK, NO_ROLE, QUERY_BLOCKED, MODULE_DISABLED), rows,
  max_id, newest_date_ms, then one block per row, newest first, each
  carrying "id: <n>". Muse's lane is read-only: no marking read, no
  deleting, no archiving, no audio playback.
* Report: the DA report carries a `voicemail` object {enabled,
  role_held, last_export_at, last_rows, last_status, last_max_id}.

### Voicemail failure classes (borrow script exit codes)

| Status | Meaning | Handling |
|---|---|---|
| OK (0) | cycle complete | triage the tagged export |
| ADB_UNREACHABLE (3) | ADB lane down | log only; keepalive and self-heal own recovery |
| ROLE_CMD_BLOCKED (4) | shell cannot change role holders | needs-you queue item, dedup voicemail-role-blocked; manual fallback |
| EXPORT_MISSING (5) | export file never updated | surface in main |
| RESTORE_FAILED (6) | phone may still have Muse as default dialer | surface in main IMMEDIATELY |

### Voicemail hard rules

* Never leave Device Assistance as the default dialer.
* Every default-app change auto-turns-off Samsung's "Call & text on
  other devices"; if Watch or tablet calling breaks, that is the
  first suspect.
* The voicemail shade notification is never dismissed (deny-list
  class), and the borrow leg package-gates: only Fi, Samsung dialer,
  Samsung in-call UI, or Samsung VVM notifications run the borrow;
  the Voice app runs the voice leg; a Messages transcript text runs
  the text leg.

## v1.31.0 — Duo plugin extraction (built + installed on the Duo, 2026-11-22)

- **What**: at Jonathan's order, every Surface Duo-specific feature moved out of the core into a separate plugin app, **Muse Duo Companion** (`com.jonathancruzate.metamuseduo`, project `~/workspace/muse-duo-companion/`, skill `local-muse-duo-companion`, connector `custom.duo-companion`), on the Galaxy Buds precedent. Record: `docs/v1.31.0-duo-plugin-extraction-2026-11-22.md`.
- **Moved to the plugin**: the wake ritual (USER_PRESENT evaluation, posture, debounce, fire bookkeeping), Duo debug mode, execution of `duo_debug_on` / `duo_debug_off` / `duo_debug_get` / `duo_panels_get` (read-only), the Duo snapshot for the relay report, the Duo settings/status UI, and the wake pair (new; DuoPanel owns the windowing). `DuoRitual.java` and `DuoPosture.java` are deleted from the core (dex string count 0).
- **Core keeps (generic host duties)**: DuoRouter (BudsRouter-shaped; explicit components, nonce-matched DuoResultReceiver; a missing plugin returns a typed result), `duo_*` allowlist routing, PluginVoiceService (signature-permission-guarded generic endpoint for plugin-requested voice activations; VoiceBridge generalized, the ritual payload constant moved to the plugin), report snapshot passthrough, minimal DeviceProfile Duo detection + duo-bridge wire identity + phone-surface gating. IPC is signature-permission guarded both ways.
- **Plugins section (new core UI)**: MainActivity lists each registered plugin (Galaxy Buds, Duo Companion) with installed state and version, an Open action (explicit intent into the plugin's own UI) and an Uninstall action (system flow). The old Duo section is gone. The first uninstall attempt self-closed because the core lacked `REQUEST_DELETE_PACKAGES`; the permission was added and the flow retested (prompt shown, cancelled, plugin intact).
- **Drawer rule (Jonathan, 2026-11-22)**: plugins carry NO launcher activity and never appear in the app drawer, Galaxy Wearable style; the host's Plugins section is the management surface. The Duo Companion complies from birth (launcher query on the Duo shows no entry). The Galaxy Buds plugin still has a drawer launcher; converting it is a follow-up, not done in this run.
- **Panels prop**: the `duo_panels_on` shell template is DELETED from ShellAllowlist, and the v1.26 ritual's ensure-on write of `persist.debug.phh.duo.panels` did NOT carry over. The plugin reads the prop read-only; it stays `false`, verified repeatedly including via `duo_panels_get`.
- **Debug semantics SUPERSEDED (the v1.29.0 rules above are historical)**: in the plugin, the debug flag **persists until explicitly turned off** (`duo_debug_off` or the in-app toggle). Clear-on-start is deleted entirely; the 60-minute TTL is replaced by a 12-hour backstop, and `duo_debug_get` now returns `duo_debug=on set_at=<ms> expires_at=<ms> suppressions=<n>`. Reason: the old semantics failed live on 2026-11-22 (a verified arm read back off within ~3 minutes after a service start, set_at wiped, while Jonathan was watching TV and the ritual kept greeting the TV). The remote flag and the toggle are one flag with identical semantics.
- **Migration**: one-time host-to-plugin handover of the legacy Store values on the plugin's first run, verified against the pre-install relay baseline (fires, ritual state, posture, last_fire_at matched exactly; suppressions +1 from a final old-core suppression).
- **Late defects fixed in the installed builds**: (1) plugin snapshot staleness — DuoStore `apply()` writes lost across process deaths; fixed with `commit()` everywhere (DuoPanel's launch-log write got the same fix). (2) Wake-pair result delivery lost through two activity trampolines under voice churn; redesigned to a per-attempt reply PendingIntent minted by the plugin with a nonce-checked receiver, 12 s timeout.
- **Relay**: the sanitizer gained the new `duo` report fields (debug, debug_set_at, suppressions, plugin_version, plugin_present, wake_pair_*) in all three repo copies, smoke-tested on a scratch port, deployed live (backup `server.js.bak-20261122-pre-v131-duo-plugin`).
- **Builds**: core APK 6,306,972 bytes, SHA-256 `e1c7862bd76cc7e8d87b143af706b55dec9177cb46b1173e4d5ac3ac22222b36`, gate suite 269 PASS / ALL_PASS. Plugin build of record 54,783 bytes, SHA-256 `7fe17a2a08821920ed0dfab3442271d524ea63c720c459501704a3bde78f3b94`.
- **Install state**: Duo ONLY (read-back DA 1.31.0/45, plugin 1.0.0/1, DuoPanel 0.2.1/13). The S24+ stays on 1.30.1 and the Shield on 1.30.3; the slimmed core goes to the phone only after the Duo proves it, as a separate step.
- **Verification (2026-11-22)**: relay round-trips of all four `duo_*` templates through the plugin; suppression on real USER_PRESENT wakes; the four-fact persistence bar (arm at 08:32:48Z → plugin force-stop → get still on, same set_at, `expires_at` = +12 h → lock/wake: suppressions 16 → 17, fires unchanged at 37, last evaluation `debug_suppressed`).
- **Known gap (pre-existing, not a regression)**: after an in-place upgrade, BridgeService does not restart by itself (MainActivity starts it only when the service flag is off). Recover with the in-app Start bridge tap. Fix candidate for a later build: start-on-create when the flag is on but the service is dead.
## v1.31.1 — link_open launch fix: resolve-then-pin (built + installed on the PHONE + live-verified, 2026-11-22)

- **What**: `link_open` (v1.28.0) failed its live proof on the phone under active use: the executor fired the ACTION_VIEW intent **unpinned**, and on this phone (S24+, Android 16 / One UI) an unpinned https VIEW from the background never foregrounds a handler — three attempts (cmd-12383262, cmd-7718d414, cmd-f38d0c1f) burned the full verify window with the foreground parked in Twitter/Gmail (`bal_blocked`). Differential probes the same hour proved the launch mechanism itself is fine: `app_launch` (explicit component) foregrounded Chrome and the Meet app reliably. Fix in `NativeCommands.openLink` only (the `checkLinkOpen` validator is byte-unchanged): **resolve-then-pin** — query the PackageManager for the URL's handlers, pick (1) the host's native meeting app when it handles the URL, (2) the system default when it is a real app (never a resolver package), (3) Chrome, then Samsung Internet, (4) any other non-resolver handler; `setPackage` the intent to the pick and launch as before. The foreground verify accepts the expected set plus the pinned target; the success string now reads `foreground=<pkg> host=<host> via=<pinned pkg>`; no handler at all is the new typed `no_handler` error. Record: `docs/v1.31.1-link-open-pin-fix-2026-11-22.md` (including the note on cmd-12383262's anomalous one-off ok read — best explanation: a double execution whose later bal_blocked result overwrote a first warm-state pass; unprovable from the surviving records, and the failure was treated as the truth).
- **Build**: versionCode 46 / 1.31.1; gate suite **269 PASS, ALL_PASS** (gate unchanged); APK 6,286,221 bytes, SHA-256 `368d5b690f85ce121f3e8cf0cb40f0cbea8080f23ded2dd5ca26cb71f52d9dd6`, family cert unchanged.
- **Install state**: PHONE — staged at `~/da-update-serve/` on the box, `self_update` cmd-a95e2a7f-c645-4ea5-8429-fd15fa9c584e, relay report of 2026-11-22T18:57:53Z reads `self_update {1.31.1, code 46, stage installed}` (phone v1.30.1 → v1.31.1, no hands on it). Side effect to know: this also brought the phone onto the v1.31 slimmed-core line (the Duo plugin duties stay Duo-gated; nothing Duo activates on the phone). Duo and Shield unchanged.
- **Live proof (2026-11-22 ~14:00 EST)**: three `link_open https://meet.google.com/` runs, each read back after settling — cmd-4eaa434b ok, fg=Chrome via=tachyon, 334 ms (weak form: Chrome pre-state); cmd-deacd46a ok, fg=`com.google.android.apps.tachyon` via=tachyon, 408 ms (Gmail pre-state — a genuine switch into the Meet app); cmd-7b90d502 ok, fg=tachyon via=tachyon, 334 ms (Gmail pre-state again, spaced). Foreground sane afterward, queue empty. **link_open is live-verified; the v1.28 section's "NOT live-verified" label is superseded by this section.**
## v1.35.0: command-driven routine firing (built + installed on the PHONE 2026-11-24)

Full record: `docs/v1.35-routine-fire-2026-11-24.md`. The MacroDroid retirement build: a generic Samsung Routine firing module in Device Assistance, recovered from the pre-v1.23 `RoutineFirer` (GitHub `jonathancruzate/muse-phone-bridge` @ 8cd7445) and generalized to a 16-key registry: sleep, home, away, morning, theater, driving, exercise, work, relax, before_bed, commute_home, commute_work, meeting, power_standard, power_max, status_full.

- **Firing is capture-based** (Samsung signature-gates the direct APIs): link once per key in-app via Samsung's CREATE_SHORTCUT picker, store the minted shortcut intent URI + routine name in prefs (`rf_link_<key>` / `rf_link_name_<key>`), replay to fire.
- **Command-driven ONLY.** New native template `routine_fire <key>` (ShellAllowlist gate, fixed key pattern; typed errors not_linked / bal_blocked / routine_app_missing / fire_failed / profile_gated). There is NO Actuation engine, NO desired-poll firing, NO reconciler hook, NO arm switch: the v1.23 double-fire failure mode is excluded by construction. BridgeService and Reconciler are untouched.
- **New native template `sound_set <sound|vibrate|mute>`** (AudioManager ringer + read-back; typed `policy_access_not_granted` without Notification Policy Access). DND stays on the existing `dnd_on` / `dnd_off` templates, never duplicated.
- **MainActivity** gains a phone-only "Routine firing" link section (one Link button + linked-name display per key, request codes 80 to 95; deliberately no test-fire button, no arm checkbox). TV/Duo profiles gate the whole module off.
- **Report gains `routine_fire`** (phone only): `{linked: {key: name or ''}, last_fire: {key, at, result}}`. Whitelist passthroughs shipped in the same handling in BOTH sanitizers (mode-sync Worker worker.js + box device-relay server.js, backups `*.bak-20261124-v135-routinefire`; Worker deployed with bindings preserved, relay restarted).
- **Build:** 111 app classes, guards passed, APK 6,290,317 bytes, SHA-256 `19629e3e6f24b2a85ff278651df2f8ab78f8e00a1a871b2aa6ed8f072354146e`, family signer unchanged. Gate suite 300 PASS / 0 FAIL (28 new routine_fire + sound_set checks; legacy key `night` refused, the registry name is `sleep`).
- **Installed on the phone** via self_update cmd-4fc54d34-24fe-418a-abe2-0d5c70212a63 (phone 1.33.0 code 48 to 1.35.0 code 50 in one step). Fresh relay report 2026-11-24T10:50:38Z: self_update stage installed, `routine_fire` present with all 16 keys unlinked and last_fire empty. The module is inert until Jonathan links routines in-app.
- **Server-side prep (NOT activated):** mode-sync.sh, routine-control.sh, battery-guardian.py, and movie_bundle.py in the smart-home goal bin each gained a `PHONE_ACTUATOR` env switch (default `macrodroid`, live behavior unchanged; backups `*.bak-20261124-v135prep`). The `da` leg enqueues `routine_fire <key>` singly via phone-bridge-cmd.sh and verifies via the command result (done+ok) or, in mode-sync, the existing observed-report gate. Do NOT flip until all 16 keys are linked and read back in the report.
- **Low Battery verdict:** nothing acts on MacroDroid's Low Battery status POST (battery-guardian samples the phone itself), and DA's battery push channel was removed in v1.33.0. The Low Battery macro needs no replacement. (The `BatteryPush.java` under `github-export/app/src` is a stale pre-v1.33 snapshot, not live source.)
- **SUPERSEDED 2026-11-26 / 2026-11-29 / 2026-12-01 (the two bullets above are the Nov 24 state, kept for the record):** the `PHONE_ACTUATOR` switch was flipped to `da` as the live default in all four scripts on 2026-11-26 (MacroDroid fully decommissioned the same day), and **all 16 keys are linked**, verified live 2026-11-29 (MacroDroid decommissioning completion) and again 2026-12-01 on v1.39.0 (fresh relay reports 05:52Z and 06:15Z, `routine_fire.linked` 16/16 named). The module is LIVE, not inert. The canonical registry, owners, and firing discipline are the "Bixby Routines full registry" section immediately below.

---

*Operational sections resume here: the Bixby Routines registry, the phone host-script procedures, the device status reads, and the mode mechanics addendum below are operational and synced with the installed skill. The v1.41 through v1.51.2 build records follow them.*

## Bixby Routines full registry — all 16 keys linked and leveraged (canonical, verified 2026-12-01)

Device Assistance v1.39.0, fresh relay reports 2026-12-01T05:52Z and 06:15Z: `routine_fire.linked` names all 16 keys. Firing lane for every key: ONE explicit command, singly, never batched: `~/workspace/cloudflare-workers/mode-sync/phone-bridge-cmd.sh enqueue routine_fire <key>` (relay-only; the mode-sync Worker was retired 2026-11-29 and MacroDroid was decommissioned 2026-11-26 — never route routine actuation through either again).

**Firing discipline (hard rules, every key, every caller):**
1. **Check-first against a FRESH Device Assistance report** (`observed.raw_mode` / `observed.mode` + the running-routines list, via `bin/phone-status-read.py` or the relay report). Samsung Modes are mutually exclusive and Switch routines are momentary toggles: firing the already-current mode toggles it OFF. Skip-fire when the target state already holds.
2. **Singly only.** One enqueue, await its done+ok command result, then verify on a **fresh post-fire report** (a sample at or after the fire). A command ack alone never proves the phone state.
3. **Away is a latch with no Samsung Mode behind it.** mode-sync.sh §2.5 believed-state toggle-clear owns away transitions end to end; no other lane fires `away` directly.
4. **Power exception:** `power_standard` / `power_max` are linked but are **not the lever** — the routine's power-saving action does not reliably land (Nov 29: 6 executed fires, 0 landings). Power saving is owned by battery-guardian.py's direct `settings_put global low_power` lane. No automation may fire routine_fire for power.
5. There is NO auto-fire engine in the app by design; every fire comes from an owner lane below acting on its trigger.

| Key | Linked Samsung routine | What it does | Owner automation / lane | Trigger condition | Verification read-back |
|---|---|---|---|---|---|
| sleep | Switch Sleep mode | Engages Sleep Mode (house Night) | mode-sync.sh `night` (sole writer); Night Guard algorithmic pass fed by bedtime-predict-evening + sleep cascade; mode-reconcile-backstop hook keeps it converged | Predicted/believed bedtime reached + home presence corroboration, no awake veto | Fresh DA report observed raw_mode = Sleep; mode-sync fresh-ack + observed gate |
| home | Switch Home mode | Engages Home Mode | mode-sync.sh `home` (sole writer); presence/departure lanes call mode-sync only | Arrival home, morning exit from Sleep, drift repair | Fresh DA report observed raw_mode = Home (raw_mode wins over mode) |
| away | Switch Away mode | Away latch (no Samsung Mode behind it) | mode-sync.sh `away` §2.5 believed-state toggle-clear (sole owner — no second away path) | Verified departure (departure-leg-watch hook, presence lanes) | mode-sync §2.5 latch state + fresh DA report running list |
| morning | Turn on Wake-up time | Wake-up time button (momentary, ends on its own) | mode-sync.sh `morning` (sole writer) | Wake window / Get Up start in the sleep schedule | Fresh DA report observed = Morning; mode-sync ack gate |
| theater | Switch Theater mode | Theater overlay for screenings | movie_bundle.py (apply = on, --restore = off); routine-control.sh on/off theater on-demand | A screening starts / ends (movie bundle lifecycle) | Shared believed state (routine-control-state.json) + fresh DA report running list names/clears Theater |
| driving | Switch Driving mode | Driving mode overlay | routine-control.sh on/off driving (paired, check-first) | A driving leg starts / ends (departure handling, on-demand agent fire) | Believed state + fresh DA report running list |
| exercise | Switch Exercise mode | Exercise mode overlay | routine-control.sh on/off exercise (paired, check-first) | A workout starts / ends (workout handling, on-demand agent fire) | Believed state + fresh DA report running list |
| work | Switch Work mode | Work mode overlay | routine-control.sh on/off work (paired, check-first) | Work block starts / ends (calendar work handling, on-demand agent fire) | Believed state + fresh DA report running list |
| relax | Switch Relax mode | Relax mode overlay | routine-control.sh on/off relax (paired, check-first) | A relax/wind-down context starts / ends (on-demand agent fire) | Believed state + fresh DA report running list |
| before_bed | Turn on Before bed | Before-bed button (momentary) | Bedtime predictor (wind_down_at/before_bed_at) + mode-reconcile-backstop hook before-bed leg/wake; fired via routine-control.sh on before-bed | Predicted wind-down point (predicted bedtime minus the 45-minute Wind Down lead), gated on tonight's sleep-schedule window + fresh home fix + Phase 2 awake veto; ahead of and separate from the sleep fire (wired 2026-12-01) | Check-first on a fresh DA report; command done+ok result; momentary, no latch to read back |
| commute_home | Turn on Commute to Home | Commute-to-home button (momentary) | Calendar event stream §9 commute decision (main agent executes via routine-control.sh on commute-home); departure-copilot.py --commute home | Confirmed departure on the work→home leg; replaces the driving fire for that leg, never both (wired 2026-12-01) | Check-first on a fresh DA report; command done+ok result; momentary |
| commute_work | Turn on Commute to work | Commute-to-work button (momentary) | departure-leg-watch hook step b3; calendar stream §9 backstop; departure-copilot.py --commute work; commute-to-work-auto carries the intent in its output spec | Confirmed home departure to the office at the predicted leave-by; replaces the driving fire for that leg, never both (wired 2026-12-01) | Check-first on a fresh DA report; command done+ok result; momentary |
| meeting | Meeting | Meeting routine (owns DND while it runs) | routine-control.sh on/off meeting (paired, check-first; never fire during a live meeting to test) | A meeting block starts / ends (calendar meeting handling, on-demand agent fire) | Believed state + fresh DA report running list |
| power_standard | Switch Power saving standard | Power-saving switch routine | **NOT THE LEVER** — battery-guardian.py direct `settings_put global low_power 1` lane owns power saving | Guardian's charge-horizon logic wants standard power saving | DA report `phone_status.power_save` after the settings_put set (never a routine fire) |
| power_max | Switch Power saving standard (same routine, intentional duplicate) | Same routine as power_standard | **NOT THE LEVER, manual-only** — max is never automatic (2026-11-22 order); guardian steps a believed-max phone down via settings_put | Jonathan's manual call only | DA report `phone_status.power_save` |
| status_full | Device status full | Fires the full 19-field device-status dump | Every lane's read-back poke: mode-sync.sh verify loop, routine-control.sh sound_verify, battery-guardian sampling | Any lane needs fresh ground truth before/after a fire | The dump itself, parsed into the DA report's observed + phone_status |

Full leverage audit and change log: `~/workspace/muse-device-assistance/docs/routine-leverage-map-2026-12-01.md`.

**Registry follow-on (2026-12-05, DA v1.49.0):** the `status_full` row above is the 2026-12-01 snapshot, kept for the record. The key was REMOVED from the app in v1.49.0 (15 keys remain) and Jonathan deleted the on-phone "Device status full" routine the same day; ground truth is the census report only. The last live consumer of the poke, battery-guardian.py's post-fire verification, was retired the same day: `verify_power_actual()` no longer enqueues a routine_fire for the dump — it polls the DA report through Home Assistant (`sensor.da_phone_6e38847f_report`) and compares `phone_status.power_save`, the same census-era read mode-sync.sh / mode-verify-async.sh use. No live lane fires or references status_full for verification anymore.

---

## Phone host-script procedures and status reads (absorbed from local-phone-automations, 2026-11-26, Tending §24 C13)

Tombstone: Absorbed local-phone-automations on 2026-11-26 (Tending §24 run). Decision-engine verdict: MERGE-WITH-CONDITIONS. This section is append-only: the live content of the absorbed skill (host-script procedures for mode-sync.sh / routine-control.sh / battery-guardian.py / movie_bundle.py, relay reads via phone-status-read.py, and the Device status reads section) lives here now. The absorbed skill's MacroDroid history does NOT live here: it is preserved in full at `~/workspace/custom-skills/local-archive/phone-automations-SKILL.md.full-20261126`, and `local-phone-automations` is now a pointer stub.

### Guardrails (VERBATIM from local-phone-automations — hard rules, do not paraphrase away)

> **RETIRED CHANNEL NOTICE (2026-11-26): MacroDroid is fully decommissioned.** Jonathan disabled the last macros on-phone (universal `Muse`, Mode Poll, Low Battery) on 2026-11-26, `PHONE_ACTUATOR=da` is the live default in mode-sync.sh / routine-control.sh / battery-guardian.py / movie_bundle.py, the webhooks file was archived to `hidden_files/retired/macrodroid-webhooks.json.archived-20261126`, and the Worker's legacy phone-lane secret acceptance was retired the same night (legacy secret now 403s; lane secrets only). **Never fire a MacroDroid webhook again.** The live phone action lane is Muse Device Assistance via the device relay: `routine_fire <key>` and `sound_set` through `~/workspace/cloudflare-workers/mode-sync/phone-bridge-cmd.sh`, owned by bin/mode-sync.sh (house modes), bin/routine-control.sh (routines, DND, ringer), and bin/battery-guardian.py (power saving). Phone ground truth (mode, power saving, ringer, battery) reads from the relay report (`observed` + `phone_status`) via bin/phone-status-read.py. Everything below about MacroDroid channels is history, kept for the record.

**The URL is a capability secret: anyone holding it can trigger his phone. Never print, paste, log, or send it anywhere; read the file at fire time.**

### mode-sync.sh operating rules (from the absorbed skill — the fire path is now the Device Assistance actuator per the guardrail notice above; the verification and one-writer rules are unchanged)

- **House modes go through the layer, never raw fires.** `~/workspace/goals/manage-my-smart-home/bin/mode-sync.sh <home|away|night|morning> [source]` writes the desired mode to the relay, fires `routine_fire <key>` singly via Device Assistance (night maps to the `sleep` key), and verifies by fresh-report read-back. Raw routine fires outside mode-sync are only for repairing/testing the layer itself, with the reason recorded. (Pre-2026-11-26 text of this bullet described the retired Worker/webhook path.)
- **ONE WRITER MEANS ONE — including on-device automation (the Nov 10–13 Sleep failure, root-caused 2026-11-13 02:57 EST):** the Muse Device Assistance app's Phase 2 actuation was armed in-app and fired the target Switch routine itself within seconds of every desired write — mode-sync.sh writes desired FIRST and fires its webhook seconds later, so every scripted mode change got two toggles of the same switch (app 02:57:31, script 02:57:36 on the proof run) and landed back where it started; his phone showed Sleep "for a second, then switches to home." Any component that can fire a Switch routine is a writer of house modes, wherever it runs — a shadow/reconcile loop that fires is NOT a shadow. Resolution (his order, same night): actuation disarmed in-app, then REMOVED from the app entirely (v1.23.0) so mode-sync.sh is the only writer by construction. Never reintroduce a second firing path against the same desired store; a future phone-side applier must REPLACE mode-sync's phone leg in the same change, never run alongside it.
- **An ack proves a fire only if it is FRESH (2026-11-13):** verification requires actual.reported_at at or after the fire that claims it. mode-sync.sh enforces this (`fresh_ack_check`: Worker-KV-first reads, freshness gate on both in_sync and mode-match) — before the gate, its verify loop accepted a bare mode-match against the device-relay store whose actual froze at home on 2026-11-09, so HOME fires "verified" hollowly for four days while Sleep fires timed out unverified in the same loop. Any new verify/read-back path inherits this rule; status_full dumps remain ground truth over every store. **OBSERVED GATE (2026-11-16, after the second false verify that day):** a FRESH ack still only proves the macro ran (its body echoes the applied target), so mode-sync.sh's verify loop now also polls the Device Assistance `/phone-bridge/report` every iteration: a post-fire observed sample (the app's parse of the phone's own Modes dump) matching the target verifies on its own, a post-fire sample naming a different mode blocks ack verification and the run FAILS as FALSE-ACK, and the fresh-ack skip-fire is likewise blocked when a recent (≤30m) observed sample contradicts the ack. No observed sample at all = ack-only verification, logged as ACK-ONLY with the limit stated. Night/home only (proven observed vocabulary); backup `mode-sync.sh.bak-20261116-observed-verify`, fixtures 8/8, live-tested the same night. **OBSERVED-REQUIRED (2026-11-23, his "fix it all" after the 2026-11-22 19:19 Home sync ack-verified while the phone sat in mode None all evening):** for home/night the ack alone NEVER verifies anymore — the verify loop pokes `?do=status_full` (up to 2 pokes; the DA app parses that dump into the relay report's observed sample, proven live) and only an observed match verifies; a fresh ack with no observed sample by window end FAILS the run as unverified (the reconcile backstop owns retry). morning/away keep ack verification. Same run's companion fixes: the dead routines census (reader tombstoned since 2026-11-09) is short-circuited so it no longer burns 40-90s per run or pushes verified runs past caller timeouts before the state file writes; the Worker-KV mirror and KV mode-state reads went 15s -> 30s timeouts (+ one mirror retry) because the Worker intermittently answers in ~30s and the 15s cuts were manufacturing mirror failures and frozen-relay fallbacks. Backup `mode-sync.sh.bak-20261123-fixall`; live test 2026-11-23 00:51 EST: exit 0 in 3m03s, phone verified via DA observed after a status_full poke, mirror + platform + HA verified, state file written. **RAW WINS + toggle-off sequel (2026-11-23 01:00-01:08 EST, his report "home turned off again"):** that test run itself toggled Home off — its KV pre-read timed out, it fell back to the frozen relay ack, fired into the already-latched Switch Home, and the macro's run (KV-acked 00:52:28, after curl had logged the fire FAILED) flipped the latch off. The DA report then compounded it: its `mode` field read 'Home' while `raw_mode` read 'None' (the dump's running list merely names the 'At Home' routine), so the observed gate and the ack-only backstop both believed Home. Rules now in code: (1) observed predicates take **raw_mode over mode** whenever raw_mode is present — raw_mode is the dump's literal Current mode field; (2) mode-sync's OBSERVED SKIP-FIRE: a recent (≤30m) observed sample naming the target blocks re-fire whenever the ack pre-read is stale/missing; (3) the mode-reconcile backstop has an OBSERVED OVERRIDE: a fresh DA observed sample overrides the ack stores' in_sync verdict in both directions for home/night (backup `mode-reconcile-backstop.sh.bak-20261123-observed-override`). Repair run 01:04 EST verified end-to-end (skip blocked by observed 'none' → one fire → observed verify → dumps 01:06:59 + 01:08:51 read Home, held). Never fire a mode whose latch state is unverified when a fresh observed sample already names the target. **THIRD FAILURE + the override's own bug (2026-11-23 12:27 EST, his "mode sync is broken again"):** the phone's own Sleep/Wake-up cycle cleared Home in the morning (mode None at the 12:29 dump; house stayed Home) while the ack stores still claimed in_sync — and the backstop never healed it because the OBSERVED OVERRIDE installed at 01:03 was itself broken: for a stale/absent sample its python printed `" 0"`, `read` put `"0"` in OBS_MODE, the `-n` test passed, and it overwrote A_MODE/A_EPOCH/IN_SYNC with garbage on every poll (the tell: the stranded log's "actual age" ≈ the current epoch, A_EPOCH≈0; backstop inert 01:40→12:24, sightings 44). Fixes the same handling: (1) the override prints a **SKIP sentinel** for no-sample and the apply test requires `!= "SKIP"` — never let a two-field `read` receive an empty first field; (2) **OBSERVED SELF-POKE:** when the sample is stale/absent for a home/night desired, the backstop pokes one `status_full` (≤1/hour, sidecar `~/hooks/state/mode-reconcile-backstop-poke.json`), waits 20s, and re-reads, so its verdicts always rest on fresh ground truth instead of going blind 30 min after the last dump; (3) **latch desync is real:** a phone-side mode change (Sleep engaging, Wake-up exiting) clears the Mode but NOT the Switch routine's latch, so the next fire toggles the latch OFF and the mode stays None behind a fresh ack (the 12:34 run failed truthfully as FALSE-ACK); recovery is a second fire once the observed sample still reads none (12:41 run: verified via DA observed ~10s; independent dumps 12:43:10 + 12:44:31 read Current mode = Home, held). Rule: a FALSE-ACK with observed 'none' after a phone-side clear is a latch-desync signature — re-fire once, verify observed, never trust the ack either time. Backup `mode-reconcile-backstop.sh.bak-20261123-override-fix`; the fixed backstop dry-runs "phone mode in sync" grounded in a fresh observed sample. **FOURTH FAILURE — platform-first Night + post-adoption clear + stale location feed (2026-11-24, his 02:02 report "Mode sync had failed AGAIN"):** (1) at 02:01 the SmartThings platform flipped to Night (phone's own ST notification, 02:01:01) with NO mode-sync run at all — desired stayed home and the phone stayed Home (01:41 dump), so a platform/HA-side Night transition that bypasses mode-sync.sh propagates nowhere; the backstop cannot adopt what its ack/observed stores do not yet show. (2) The phone's own Sleep engaged on-phone later (DA sample 03:55 raw=Sleep) and the backstop adopted it at 04:11 (mode-sync night, adoption guard pass, phone skip-fired as already-Sleep, all legs verified) — but by 04:41 a fresh poke read raw_mode=None again: Sleep had cleared phone-side a second time, behind a desired/ack state that read night/in_sync, and no lane had noticed yet. (3) The repair run was first night-guard REFUSED (exit 3) because evidence 4 (algorithmic) reads `~/workspace/location/hidden_files/location-state.json`, which had been frozen since 2026-11-21 — a stale location feed silently disarms the guard even with the user verifiably home inside the intended sleep window. Repair that night: refreshed location-state from a live `location.get` (home, 14.8 m, 04:42, single-fix pattern), guard passed algorithmic, one night fire engaged Sleep (latch was off), verified via DA observed, and independent pokes at 04:44:47 and 04:46:09 both read raw_mode=Sleep, held; alarms verified (Wake 06:30, Vyvanse 06:30 Tue). Rules: a platform mode change with no matching mode-sync.log entry is a propagation gap, not a phone-leg failure — say which leg never ran; an adoption skip-fire convergence is not a hold guarantee, so a post-adoption phone-side clear still needs a fresh observed check before anyone claims sync; and when the night guard refuses on algorithmic evidence, check the location feed's age before concluding there is no sleep evidence.
- **Clean-slate reset for drifted Switch latches (Jonathan's procedure, proven 2026-11-13 02:39–02:43 EST):** when a Switch routine is latched in drift (desired fires do nothing, or the app verdict reads drift), reset before syncing: fire each house-mode switch trigger once and read a status_full dump after each — a latched switch toggles OFF (running count drops by one, Current mode unchanged); a switch that was off toggles ON and engages its mode (fire it once more to clear, or proceed if it's the target). When no Switch Home/Switch Sleep/Switch Away latch remains on, fire the target normally. His words: "make sure no other switches are on and then switch home mode."
- **Routines-conflict check wraps EVERY mode sync, before AND after (his order, 2026-10-15) — MODE-CONFLICT LEG SUPERSEDED 2026-10-28:** since his matched-mode fix (see Mode mechanics addendum), Samsung Modes clear each other, so a previous *Mode* (Sleep/Home/Morning/Theater etc.) is NOT a conflict to toggle off before a sync and must never be toggle-cleared first — fire the target Mode and it displaces. The census remains an informational before/after read for non-Mode routine latches (e.g. power-saving switches, which do NOT clear each other). The historical procedure in the rest of this bullet applied to the pre-fix stacking era. Ground truth (his statement, same day): every active Bixby routine always has a running notification, so the notification tray is the census of what is actually running on the phone. Procedure for any agent-run mode sync: (1) BEFORE firing, read the tray via the device bridge (`notifications.get`) and take the Modes and Routines census — the `#routine` running summary, or fire `?do=status_full` and parse dump field 2 (Currently running routine) when a fresher or fuller read is needed. (2) A routine CONFLICTS when its active state contradicts the sync target: a different house-mode routine still latched (Sleep/Wake-up time/Home/Away), or a context routine whose held settings fight the target (Theater overlay, Work, Driving, Exercise, a meeting/DND routine outside its context). A running routine holding a setting also blocks later overrides until stopped (the Home routine's volume hold is the standing example). (3) Turn each conflicting routine OFF before the sync fires — mode routines exit by their own switch semantics (re-fire the applied mode's own step), never by stacking the new mode over them. (4) AFTER the sync verifies, re-read the census and confirm the target mode's routine is the running one and no conflicting routine remains or has re-latched. (5) Census limit: Samsung's summary names the first routines plus "and N others" — when the unnamed tail could hide a conflict, say so rather than reporting a clean pass; an unreadable census is a failed check, not a pass. The `#routine` census notification itself is never dismissed (it is the standing census surface); a status dump notification is dismissed after parsing, per the cleanup rule. First live test 2026-10-15 07:05 EDT: status_full dump landed ~1s after the fire; running = "Wake-up time, Home, and 5 others", Current mode field = None, no named conflict against the just-synced Morning state. Bash-only callers of mode-sync.sh (presence-watch legs) cannot read the tray; the script-level equivalent is WIRED (2026-10-15, Smart Home lane core + main finishing pass, live-tested 07:17 EDT): mode-sync.sh §0.5 reads the `#routine` census from the phone-notify ingress with a TIERED read — (A) the newest ingress census aged ≤600s is used as-is (the routines app re-pushes on its own ~3-8 min cadence; measured idle-phone latency for a fire→push runs to minutes, so a fire-only read missed live at 07:14), (B) else one status_full fire + wait (capped 90s) for a post-fire push, (C) else the newest census marked STALE: logging and safe-direction decisions only — never toggles or blocks on stale data (a toggle fired at a routine that already stopped turns it ON). No census anywhere = genuinely blind = exit 4 fail-closed before any desired write/fire. PRE actions on a fresh census follow his control taxonomy (his correction, 2026-10-15 07:13): Pingwina can only control "Switch to" routines (toggles) and "Turn on" routines (buttons); every other running routine is an AUTOMATIC counterpart to those manual controls and is never touched. Toggle-off levers: re-fire the latched routine's own trigger. That covers the Sleep/Home/Theater switches AND any routine latched "until you stop it", whatever its class — live-verified 2026-10-15: re-running ?do=power&m=max ("Turn on Power saving maximum") cleared the Maximum power-saving latch held since Oct 14 20:31 (running count 5 → 4, his on-phone confirmation). The latch state decides, not the Switch/Turn-on label. Wake-up time is a momentary BUTTON with no latch — it is waited out (20s + fresh re-census), never toggled. Away/Work/Driving/Exercise mode conflicts block or warn, never a toggle attempt. SKIP-FIRE (his correction, 2026-10-15 07:10: "If a routine is running, you don't need to turn its switch on, for example Home and Switch Home mode"): when the census names the target's own routine already latched (Home for home, Sleep for night), mode-sync.sh does NOT re-fire that switch (a re-fire would toggle it OFF) — the phone leg reports verified-by-census; morning (a Turn on button) and away keep the normal fire. POST (§5.5, forced fresh): a fresh post census naming a conflict sets FAIL=1; a stale or unreadable post census is informational when the phone leg verified by ack (the ack read-back is the pass criterion, the census is the guard) and fails the run only when neither surface confirms the sync. The ack-based toggle-off in the phone leg is likewise census-gated: it fires only for a latch the live census shows running, never on a stale acked actual alone. **CORRECTION (his order, 2026-10-15 07:21, with his shade screenshot as evidence): the Device Status / `#routine` SUMMARY is not the census and cannot clear anything.** The census is the individual running notifications themselves — one "X running" card per active mode/routine in the shade. The summary names only the first routines and hides the rest in "and N others", and those tails hide real latches: his 07:20 screenshot showed Switch Away mode latched since Oct 14 ("until you stop it"), Turn on Power saving maximum latched since Oct 14 8:31 PM, and Switch Home mode latched at 06:46 (by main's pre-census stale-ack toggle-off fire) — none of them named in the summary the script censused. Verified surface limits (2026-10-15 07:20-07:22): the individual running cards appear NEITHER in the device-bridge tray pull (which returns the summary/dump only) NOR in the Worker ingress (500 items scanned; only `#routine` summaries from the routines package) — today they are readable only from the shade itself. Consequences: (1) the script's summary census remains a partial signal for the NAMED routines it gates on; a non-zero tail is UNVERIFIED, never a clean pass, and a tail can hide a latched switch (an away sync firing while Switch Away mode hides latched in the tail would toggle it OFF). (2) Agent-run checks read the running cards from the shade when the stakes warrant (his screenshot is the ground-truth method); do not present the summary as a completed census to him. (3) Root cause found (Smart Home lane scoping, 2026-10-15): Notify Push forwards everything verbatim; the Worker drops the cards — DEFAULT_THROTTLE_POLICY in worker.js carries a blanket drop for package com.samsung.android.app.routines, and the 2026-10-09 merge rule (KV config can only ADD drops) means un-dropping needs a Worker code change + redeploy (main-owned), not a config tune. Scoped fix set: (1) Worker narrows the routines drop (package → throttle_ms ~60s, existing 10-min package|title|text dedupe bounds volume; final rule form set at implementation from live card title/text shapes); (2) Notify Push v2 adds a Notification-cleared leg for the routines package with an EVENT:CLEARED marker so stops become events too (posts alone never show a stop); (3) a standing routines-census state file folds ingress events (post → latch with first-seen, cleared → remove), cross-checked against each status_full summary count (mismatch = census partial), and mode-sync §0.5 prefers the fresh state file over the tiered summary read. Rides the TeamViewer import session + the Worker redeploy; nothing needs Jonathan.

## Activate/deactivate pairs — STANDING RULE (Jonathan's order, 2026-10-29)

**Every routine Pingwina controls ALWAYS has an automation that activates it AND an automation that deactivates it.** No one-way controls: an automation that turns a routine on must have its deactivation counterpart wired in the same handling that creates it, and a routine with no pair does not get fired. Audit run 2026-10-29 03:24 EDT against the universal macro's full branch map; pairs as verified then:

**2026-12-01 transport note:** the pairs below now execute through Device Assistance `routine_fire <key>` (and the native `sound_set` / `dnd_on` / `dnd_off` templates), NOT the MacroDroid branches named in the table's first column — those branch names are the historical mapping. Owners are unchanged. One pair changed substance: power saving is no longer fired as a routine at all — battery-guardian.py sets it directly via `settings_put global low_power` (see the registry table above); the table's power row is the pre-2026-11-29 protocol, kept for the record. The canonical per-key owner/trigger/verification map is the "Bixby Routines full registry" section above.

| Routine (universal macro branch) | Activate automation | Deactivate automation |
|---|---|---|
| Switch Sleep mode (`mode&m=night`), Switch Home mode (`home`), Switch Away mode (`away`) | `mode-sync.sh <mode>` — presence-watch, sleep cascade, tell-muse, morning chain | `mode-sync.sh` to the next mode — matched Modes clear each other (2026-10-28 fix), so a transition IS the deactivation; Mode Poll + mode-reconcile-backstop keep desired/actual converged |
| Turn on Wake-up time (`mode&m=morning`) | `mode-sync.sh morning` | Momentary button — fires once and ends; superseded by the next mode. Nothing to deactivate |
| Switch Theater mode (`mode&m=theater`) | `movie_bundle.py` apply (screening automation) + `routine-control.sh on theater` on-demand | **`movie_bundle.py --restore` (fixed 2026-10-29 — restore previously never touched Theater)** + `routine-control.sh off theater`. Toggle semantics, gated on the restore point's `theater_on` + shared believed state in `hidden_files/routine-control-state.json` — never a blind re-fire |
| Switch Driving / Exercise / Work / Relax mode (`mode&m=driving\|exercise\|work\|relax`) | `routine-control.sh on <target>` (check-first; unknown state fails closed) | `routine-control.sh off <target>` (same switch fire toggles the latch off, check-first) |
| Power saving standard / maximum (`power&m=standard\|max`, both SWITCHES since 2026-10-28) | `battery-guardian.py` — **standard only since 2026-11-22: max is manual-only, never automatic (his order, too restrictive); the guardian caps at standard and steps a believed-max phone down** | `battery-guardian.py` `transition_power()` toggle-off protocol (fires the believed switch off; charging → want=off). **There is NO `m=off` branch** — the 'Turn off Power saving' routine was deleted 2026-10-28 and the dead branch was dropped from the macro build 2026-10-29; never fire `m=off` |
| DND (`dnd&m=on\|off`) | `routine-control.sh on dnd` (native SetPriorityMode) | `routine-control.sh off dnd` — a true native pair, not a toggle |
| Sound states (`sound&m=sound\|vibrate\|mute`) | `routine-control.sh on <state>` | Absolute states, not latches: setting one deactivates the others; `routine-control.sh off mute\|vibrate` returns the ringer to sound |
| Meeting (`do=meeting`) | `routine-control.sh on meeting` | `routine-control.sh off meeting` (toggle, check-first; the routine owns DND while running) |
| Turn on Commute to Home / Work (`commute&m=home\|work`), Turn on Before bed (`mode&m=before_bed`) | `routine-control.sh on commute-home\|commute-work\|before-bed` | Momentary buttons — they end on their own; `off` reports n/a |
| Wake on LAN (`do=wol`) | **Manual only — never automated (his order 2026-10-02)** | n/a |
| Game mode (`mode&m=game`) | **NOT controllable** — no 'Switch Game mode' routine exists on the phone; the branch is an empty placeholder. Needs Jonathan to create that one routine on-phone; the pair wires through routine-control the day it exists | — |
| speak / status / status_full | Momentary actions / reads — no state, no pair needed | n/a |

`routine-control.sh` (bin/, built 2026-10-29) is the paired control surface for everything without a dedicated layer. It refuses house modes (mode-sync is the one writer) and power (battery-guardian owns it), tracks believed state per switch, refuses a fire that would toggle the wrong way, and fails closed on unknown state until an agent verifies via status_full census and re-runs with `--force`.

## Safety bounds (standing)

- Samsung Modes on the phone are effectively exclusive in effect: a mode change is one activation, never fire two mode paths together.
- Webhook URLs are secrets (see Channel 1). Keywords are not secrets — they are absolute set-operations, benign and phone-local (command-injection boundary).
- Keep the `#` prefix on every keyword so ordinary notification text never collides.
- One-writer rule: mode-sync.sh is the sole writer of house modes; the speak webhook's writers are the speak skill's recorded consumers; keyword fires follow the registry below — add a row before any automation fires a trigger it doesn't already own.
- Return-path rule (panel #sprint-20261002-device-status-integration; corrected by Jonathan 2026-10-02): a routine that RETURNS data uses either labeled fields in its notification text or a saved positional mapping he confirms (as with #device-status) — without one of those, treat the payload as informational-only, never drive a consequential decision off values a routine edit could silently reorder.
- Pingwina never creates, edits, or deletes his Bixby routines or MacroDroid macros on the device. That side is his; she ships files and instructions.


## Authorized firers (registry — add a row before any automation fires a trigger)

**2026-12-01 transport note:** the Triggers column below records the retired MacroDroid webhook syntax for provenance. The live trigger for every routine row is `phone-bridge-cmd.sh enqueue routine_fire <key>` singly (or the named native template), fired by the same owner automation, under the firing discipline in the "Bixby Routines full registry" section above. Never fire the webhook forms again.

| Automation | Triggers | Reason |
|---|---|---|
| mode-sync.sh (called by tell-muse-fire.sh, presence-watch) | universal `muse` webhook `?do=mode&m=<mode>` | The single mode entry point (his order 2026-10-08). Rewired to the universal macro 2026-10-14. |
| Movie/screening automation (movie_bundle.py) | universal `muse` webhook `?do=mode&m=theater` | Phone Theater overlay during screenings; replaces the retired #movie-theater-mode keyword. Rewired 2026-10-14. Apply = activate; --restore = deactivate (pair completed 2026-10-29). |
| routine-control.sh (main agent, on-demand) | universal `muse` webhook `?do=mode&m=theater\|driving\|exercise\|work\|relax`, `?do=meeting`, `?do=dnd&m=on\|off`, `?do=sound&m=*`, `?do=commute&m=*`, `?do=mode&m=before_bed` | The paired activate/deactivate surface for every MacroDroid-controlled routine without a dedicated layer (standing rule 2026-10-29, see the Activate/deactivate pairs section). Check-first, believed-state tracked; never house modes (mode-sync) or power (battery-guardian). |
| Pingwina on-demand + speak consumers (wea-watch, bedtime nudges, morning-briefing fallback) | universal `muse` webhook `?do=speak` (POST text) | Spoken announcements via the Spoken announcements section below. Emergency/urgency rules live there. Rewired 2026-10-14. **Route superseded 2026-11-11 (deprecated 2026-11-08) for Muse-initiated spoken contact in favor of Device Assistance `voice_mode` (see the section banner); existing consumers are a migration list, not a pattern for new work.** |
| calendar-event-stream §9 | ~~#meeting~~ RETIRED 2026-10-14 with all Bixby keywords (meeting context now: universal macro `?do=meeting` branch if ever needed; §9 body migration is main-lane follow-up) | — |
| Pingwina on-demand (main agent or device-capable worker) | universal `muse` webhook `?do=status` | Status query (see Device status reads). Event-triggered ONLY, never scheduled: sound-mode check before critical DAYTIME events, pre-travel low-battery warn (<25% + 1h+ travel, deduped). Never in quiet hours (10 PM–7 AM); fail-open; delta-only logging; 30-min cache. (Replaced the #device-status keyword fire 2026-10-14.) |
| Device status reads (this skill, absorbed device-status) | universal `muse` webhook `?do=status` | Webhook status read (the mute-first Bixby workflow is RETIRED 2026-10-14). |
| braava-nightly-mop | universal `muse` webhook `?do=status_full` + shade grab (RE-POINT: replaces its retired #device-status fire) | Sleep detection: fire status_full, parse the dump's field 1 (Current mode) from the Modes and Routines notification via the device bridge — the same ground truth as before, new door (verified 2026-10-14). Main lane owns the body change. Scoped quiet-hours exception stands. |
| — | ALL Bixby keywords (#sound, #mute, #device-status, #meeting, lights/TV, #power-saving-*, #dnd-*, #wake-on-lan, context keywords, mode keywords, `hey`) | RETIRED 2026-10-14, completely. Never fire any of them; every function lives in Channel 1 (universal macro branches) or the platforms now. |


## Device status reads (the `device-status` skill — absorbed 2026-10-10)

### Three channels (2026-10-08)
- **On-demand request/response (primary, and now the ONLY responder).** Pingwina fires the universal macro's `?do=status` webhook; the MacroDroid status branch POSTs the 5 fields — battery, charging, wifi_ssid, ringer_mode, screen_on — through the `phone-status` ingress in seconds. Pingwina accepts only a response with `received_at` NEWER than the request; no POST within 180s = unknown, never stale data. Full procedure below. The `phone-status-drain` hook (120s poll) keeps the latest record in `~/hooks/state/phone-status-latest.json` either way. **The status fields carry NO Current mode** — since the Bixby keyword retirement (2026-10-14), phone mode truth is the Worker mode-state record only.
- **MacroDroid event push (alerts only).** Low-battery events (< 20%) stay push-based: the macro fires on its own when the battery crosses the threshold, independent of any request. This is the only unsolicited push — no periodic timer.
- **Deep reads / Current mode (webhook status_full).** Fire the universal macro's `?do=status_full` branch: its routine step runs his "Device status full" routine, which posts the full 19-field dump as a "Device Status" notification from Modes and Routines (`com.samsung.android.app.routines`). Grab it ~5–10s after the fire via `device.invoke` → `notifications.get`, parse positionally per the 19-field mapping in Channel 3 (field 1 = Current mode), then dismiss that notification by key in the same turn. Verified live 2026-10-14 09:22 EDT. (The dump does NOT arrive through the phone-notify ingress — the shade grab is the read path. The keyword-fired version and the mute-first workflow are retired/historical.)
- **adb deep reads (EMERGENCY DIAGNOSTICS ONLY — the adb-tailscale channel was retired 2026-10-10, wave 4; full text archived at `~/workspace/custom-skills/local-archive/adb-tailscale-SKILL.md.full-20261010`).** The helper scripts in `~/workspace/bin/adb-*.sh` remain on disk for break-glass diagnostics (`dumpsys`, `logcat`, file pulls) when every live channel — MacroDroid push, Bixby keywords, TeamViewer — is down. Not a routine read path: the tunnel ran ~90% connection failures, which is why the channel was deprecated. Same operating rules below apply.

### Purpose
On-demand reads of the S24+'s live state via the universal macro's webhook status branch (below). The Bixby keyword path is retired (2026-10-14); there is no second responder anymore.

### On-demand request/response (primary, 2026-10-08; webhook-only since 2026-10-14)

One fire, one responder: Pingwina GETs the universal `?do=status` webhook and the macro POSTs the 5-field status within seconds.

1. **Check cache.** Read `~/hooks/state/phone-status-latest.json`. If `received_at` is within 30 min, use it — no request.
2. **Fire the webhook.** GET the universal macro's `?do=status` URL (the `muse` URL from macrodroid-webhooks.json). Record the request timestamp (epoch) before firing. The fire leaves no notification and no tray residue — no cleanup step.
3. **Wait for the MacroDroid POST.** Run `~/workspace/bin/request-device-status.sh --since <request_epoch> --timeout 180`. It polls the `phone-status` KV queue until an item with `received_at` NEWER than the request arrives, stores it as latest (verify-then-mark), and prints the fields as JSON.
4. **Log.** One line in the daily log per poll: what gated it plus the decision-relevant deltas. Never the full dump.

**Timeout is honest.** No POST in 180s = "unknown" — never report the cached values as current. Fail-open, never blocks the consumer.

### Mute-first Bixby workflow — RETIRED 2026-10-14 (historical; the keywords are dead, never run this)

Legacy steps (mute → poll → parse → restore → dismiss → log), kept only for when the MacroDroid request/response loop is down:

1. **Mute.** `device.invoke` → `reminder.set` on the S24+ (`reminders_json: [{"hour": H, "minutes": M, "message": "#mute"}]`), 1–2 min out. Wait ~90s past fire time.
2. **Poll.** Same call with message `#device-status` (lite) or `#device-status-full` (full 19-field dump), 1–2 min out. Wait ~90s past fire time. Prefer lite for automated polls; full only when the dump is needed.
3. **Read.** `device.invoke` → `notifications.get`; take the newest "Device Status" notification from `com.samsung.android.app.routines`. Split the body on `|` (older routine versions used zero-width spaces). Parse positionally: lite format per the lite mapping below, full dump per the field mapping table in `~/workspace/custom-skills/local-phone-automations/SKILL.md` ("#device-status field mapping"). If the field count is wrong or values obviously mismatch the mapping, treat the read as informational-only and ask Jonathan to confirm the routine changed. Never guess a remap.

#### Lite field mapping (#device-status — 6 fields, verified 2026-10-02 6:18 PM EDT)
| # | Field | Example |
|---|---|---|
| 1 | Current mode | None |
| 2 | Date and time | October 2 at 6:18 PM |
| 3 | Charging status | Wired charging |
| 4 | Battery level | 100% |
| 5 | Power saving status | Off |
| 6 | Sound mode status | Sound |
4. **Restore.** Restore SOUND only: if this poll fired #mute, fire `#sound` to return the phone to its pre-poll sound state (his instruction: mute, then back with #sound) — skip the fire if the dump shows the phone was already silent/vibrate before the poll; restore what was there, never upgrade silent → sound. Reminder ~1 min out; confirm creation from the invoke result. **Do NOT re-fire mode keywords** (adjudicated 2026-10-10, wave 4 — supersedes the pre-merge device-status text): the poll reads the mode, it never changes it; mode keywords are one-writer (calendar-event-stream §9) and check-first, so re-firing the just-read current mode is a duplicate fire by definition. The table below is a read-only reference for what field #1's values mean, not a fire list.
5. **Dismiss.** After the restore fire lands, `notifications.get` and dismiss every Bixby-channel notification by key (`notifications.action`, action `dismiss`): the fired reminder notifications and all `com.samsung.android.app.routines` response notifications ("Muted", "Device Status", etc.). His standing order 2026-10-02: every keyword fire ends with a clean tray. Never `dismiss_all` — target keys only.
6. **Log.** One line in the daily log per poll: what gated it plus the decision-relevant deltas. Never the full dump.

### Mode value reference (field #1 — read-only; mode keywords retired 2026-11-22 at Jonathan's order: nobody fires them anymore, phone modes are detection-owned via Samsung Modes + mode-sync; this table only decodes what the phone reports)
| Bixby mode value | Keyword (§9's) |
|---|---|
| Sleep | #sleep-mode |
| Work | #work-mode |
| Relax | #relax-mode |
| Driving | #driving-mode |
| Exercise / Workout | #exercise-mode |
| Movie theater / Cinema | #movie-theater-mode |
| None | #sound |

Exact Bixby mode strings to be confirmed on the first live non-None observation; update this table then.

### Output contract
Return the parsed fields the caller asked for (or the full 19-field map) plus the notification's timestamp. Never invent a field value.

### Operating Rules
- On-demand request/response is the primary path (2026-10-08; webhook-only since the 2026-10-14 keyword retirement). 30-minute cache: never fire a status read within 30 minutes of a fresh status. Event-triggered only, never scheduled (panel #sprint-20261002-device-status-integration). Authorized consumers: sound-mode check before critical daytime events, pre-travel low-battery warn (under 25% with 1h+ travel, deduped). The morning wake check (§9b) and braava sleep verification previously gated on the Bixby dump's Current mode — that signal no longer exists; both re-point to Worker mode-state / Health Connect sleep (main-lane follow-up, flagged 2026-10-14).
- Timeout is honest: no response within 180s of the request = "unknown". Never present cached values as current. Fail-open: a missing or failed read never blocks the consumer.
- Never in quiet hours (10 PM–7 AM).
- Every poll must gate a concrete decision. No curiosity polling.
- Never auto-correct from a read (state, not causality). Never second-guess his on-phone routines.
- Never fire #away/#home/#wakeup/#before-bed/#before-away/#commute-home/#commute-work. Never automate #wake-on-lan.
- The fire reminder itself is a high-priority notification with sound: a poll is an interrupt, not a silent read. Keep polls rare.
- Routine-posted notifications are readable: anything his Bixby routines post (app `com.samsung.android.app.routines`, e.g. "Device Status", "Muted") shows up in `notifications.get`. Useful for confirming a routine's side effects (the "Muted" notification on 2026-10-02 proved his tweak was muting the phone). His routines don't post persistent ongoing-status notifications, so live routine state still comes from field #2 of the status dump.
- 2026-10-02: #mute verified working 7:48 PM (his confirmation after the 7:42 PM fire). Earlier 6:15/6:24/7:22 PM failures were the wrong keyword (#mute-phone was correct 7:37–7:39 PM, then he changed it back to #mute). #sound verified working ~8:00 PM (his confirmation; landed ~4 min after the 7:56 PM fire — the 7:53/7:59 PM reads showing Mute were early, not failures).
- Bixby channel is immediate when it works (his correction 2026-10-02 8:00 PM — not slow). Failures are misses, not delays: occasional fires never trigger (7:50 PM #sound never detected; 7:56 PM detected immediately). Sound keywords (#mute/#sound) are unstable but functional — they work, but a fire occasionally misses. On no-effect, retry once rather than waiting it out; only conclude the routine is broken after a retry also misses. Leading-space (" #mute") and "command #mute" variants: parked 2026-10-02 8:14 PM, unstable but functional per his note.

## Mode mechanics addendum (encoded 2026-10-18 at the dreaming fan-out — his corrections of 2026-10-17; superseded in part 2026-10-28, see below)

- **Switch-twice rule (his correction, 2026-10-17 08:56) — SUPERSEDED for matched real Modes by the 2026-10-28 fix below:** ending a Switch-class mode means firing THAT mode's own trigger. If Muse did not start the mode (e.g. the schedule started Sleep mode), fire the trigger TWICE — on, then off — like resetting a light switch. ~~Firing a different mode (Home, Morning) does not clear it; it flips the wrong switch.~~ That last claim was true only while the Home/Morning Switch routines ran settings without activating a real matching Samsung Mode — they stacked on Sleep instead of displacing it. It no longer holds for Home/Morning (below). The own-trigger toggle still applies to ending a Switch *routine latch* with nothing replacing it.
- **MODES CLEAR EACH OTHER + MATCH MODES ACROSS ALL PLATFORMS (his fix, 2026-10-28 11:58 EDT — "This is how I fixed it, learn from this... turns out we had to match the modes across all platforms" / "Modes clear each other"):** Samsung Modes are mutually exclusive — turning ON one Mode automatically clears the previously active Mode. The fix that makes displacement actually work: every house-mode Switch routine must END with a **"Turn on mode" step for the SAME mode it represents**, matching the SmartThings / Google Home location mode of the same name. Evidence (his screenshots, 2026-10-28): the Modes list now shows **Home** as a real Mode (ON, "Until Switch Home mode routine stops"), and the **Switch Home mode** routine's Then list ends with **Turn on mode: Home** (after Keep unlocked / Battery protection Basic / Vibrate / lock-screen shortcuts / charging-conditional AOD / Eye comfort Adaptive / Grayscale Off / Wi-Fi On / Control SmartThings Switch on / Raise wrist to wake On). He applied the same fix to **Morning** mode. **Live verification 2026-10-28:** pre-check status_full 11:56 read Current mode=Sleep; ONE direct fire `?do=mode&m=home` cleared Sleep — Worker ack actual=home / in_sync=true at 11:57:06 (first fresh ack since Oct 19) and status_full at 11:57:24 read Current mode=Home. Contrast the same morning 09:16–09:17: firing Sleep's own switch twice did NOT clear Sleep. **Rules now:** (1) mode-to-mode transitions for matched Modes (Home, Morning — and Sleep/Night, which was already a real Mode) fire the TARGET mode directly; no toggle-off-first, no switch-twice, no census-clearing of the previous mode. (2) Check-first + skip-fire still stand: never re-fire a mode that is already the current mode (a Switch routine re-fire can still toggle its routine latch off). (3) A Switch routine that lacks the matching "Turn on mode" step is BROKEN by definition — it will stack, not displace; when a mode fails to clear another, check for that step first before inventing toggle theories.
- **MODE-DRIFT RECONCILIATION IS MUSE'S JOB (his delegation, 2026-10-28 18:53 — "Up to you, you run all automations"):** when his manual Modes/Routines edits leave the phone's Current mode drifted (e.g. **None** while he is home and the ST/GH location mode is Home), restore the correct mode via `mode-sync.sh <mode> <source>` without asking — check-first (status_full), fire, verify by read-back dump. First application 2026-10-28: Mode sat at None ~50 min after his power-routine edits; `mode-sync.sh home manual-restore-20261028` verified on the phone leg and the 18:55 status_full read-back showed Current mode = Home.
- **PHONE MODES CAN WRITE BACK — ECHO/LOOP RULE (learned 2026-10-30; Jonathan diagnosed it — "switch home mode was also calling smartthings to change to home" — and fixed it phone-side):** a Samsung Mode's action bundle can include Control SmartThings steps that change SmartThings state, including the location mode — a mode is a potential WRITER, not a pure endpoint. A platform flip produced by a phone mode's own embedded action is an ECHO of that mode change, never an independent change to adopt back to the phone; adopting echoes created the 2026-10-29/30 endless loop (Sleep started and ended within a minute, later fires countermanded, goodnight stranded). If phone/platform modes oscillate: stop the adoption lanes FIRST, inspect each Mode's action bundle for ST write-back (Modes & Routines → Mode → its actions), remove it so modes stay pure endpoints, then test once. Corollary to the 2026-10-28 matched-mode rule: direct target-fire displacement holds only for healthy bundles — while a bundle is broken, his manual sequence (switch the CURRENT mode OFF first, then switch the target ON) is the reliable transition. Evidence standards: a webhook HTTP 200 proves MacroDroid's cloud accepted the trigger, NOT that the phone executed it — execution evidence is a FRESH ack (check `reported_at`) or his screen; a stale-ack `in_sync=true` reads as UNKNOWN, and a mode change is verified only when it HOLDS across watcher poll cycles, not when it converges for a moment at fire time.
- **POWER ROUTINES REBUILT BY JONATHAN (2026-10-28 evening, his report + confirmation):** he **DELETED the "Turn off Power saving" routine** and **converted "Turn on Power saving standard" and "Turn on Power saving maximum" from buttons to on/off SWITCHES**. Consequences: (1) the universal macro's `?do=power&m=off` branch now points at a deleted routine and is **DEAD — never fire it** (the webhook still returns OK; nothing happens on the phone). (2) Power saving OFF is a *state*, not a routine: it means neither power switch is on. (3) The battery guardian's `transition_power()` implements the switch model: toggle the believed switch off (standard/max only), settle 5s, toggle the target switch on; a fire failure aborts with believed unchanged so switches never stack. (4) Guardian `mode_believed="off"` reads as "no power switch on" — verified consistent 2026-10-28 18:25 (status_full: Power saving Off, believed=off, no power switch running in the named census slots).
- **POWER-SAVING ESCALATION LADDER — STANDARD FIRST, THEN MAXIMUM (his correction, 2026-11-01 — "You seem to always go to the maximum power saving instead of standard first and then maximum"):** escalation moves at most ONE step per transition — off → standard → maximum — never off → maximum in one jump, in the battery guardian AND in any manual power fire. Root cause found in `battery-guardian.py`: the picker chose the lightest mode whose next-charge projection cleared the 15% reserve, and whenever standard's projection also missed (long gap to the next charge + ~12%/hr off-drain) it fell through straight to maximum — the log through 2026-11-01 shows 26 maximum fires vs 8 standard, including off→max at 32% on 2026-11-01 15:53 EST, the fire that prompted his comment. Fix the same day: a ladder cap in the guardian's decide block (backup `battery-guardian.py.bak-20261101-ladder`; py_compile + dry-run verified); the level≤20 hysteresis bypass still lets a critical phone take the second step on the next tick, and the wake-a-human line still fires off the maximum projection, so the ladder costs no safety. Side benefit: standard will finally accrue measured drain samples (its rate was still the 5.94 seed because it almost never stayed on).
- **AWAY IS NOT A MODE — ITS LATCH NEVER SELF-CLEARS; mode-sync §2.5 NOW CLEARS IT (fix 2026-11-02, his order — "Conflicting routines running, fix and make sure it never happens again"):** the 2026-10-28 "Modes clear each other" rule applies ONLY among real Samsung Modes (Home/Morning/Sleep/Theater…). **Switch Away mode flips no Samsung Mode** (mode-sync §2 header has said so all along) — it is a pure routine latch ("Until you stop it"), so firing Home/Night/Morning never clears it. Recurrence record: latched Oct 14 (cleared manually Oct 15), Nov 1 (cleared manually at his catch), and Nov 1 19:40 EST by presence-watch-leg2's away sync — the Nov 2 03:50 EST leg4 night sync then logged "phone current mode is away; firing night directly — no toggle-off fire" and Away co-ran with the location-triggered **At Home** routine all day (his screenshot 2026-11-02 17:26: At Home running 4:11 PM + Switch Away running 11/1/26; fresh dump 17:30 field1=None, field2="At Home, Switch Away mode, or 1 other"). **Fix in `mode-sync.sh` §2.5 (backup `mode-sync.sh.bak-20261102-away-latch`):** believed-state toggle-clear — `hidden_files/away-latch-state.json` records the latch (updated on every verified away fire and every clear; seeded off from the 2026-11-02 17:31 dump, field2 "At Home or Device status full", no tail, after one away toggle fire). A non-away sync with the latch believed on (latch file on, OR a fresh ≤1800s ack reading actual=away — the Mode Poll's own away applications land on the second signal) re-fires `?do=mode&m=away` ONCE before the target fire to toggle the latch off, then forces the target fire (no skip-fire may consume the run; the clear's ack superseded the pre-read). Symmetrically, an away sync onto an already-latched switch now skip-fires (belief + fresh ack) instead of toggling it off — the 2026-10-15 landmine closed from both directions. Never a blind toggle: no believed-on signal, no fire; a phone-side manual toggle by Jonathan is the known desync edge — re-seed the latch file from a status_full dump. Live verification 2026-11-02: manual clear + `mode-sync.sh home` verified on all legs (Worker seq139 home, ST Home, HA home, dump field1=Home, field2 named At Home only); a second patched home run correctly skip-fired with NO away toggle (believed off). The clear path's first natural away→non-away transition is the remaining proof — it must log `AWAY-LATCH CLEAR` in mode-sync.log; Tending checks for it after the next away sync.
- **Reporting-leg failure mode (verified 2026-10-17/18):** the phone can stop REPORTING its mode while the fire path still works — mode-state actual goes stale (last ack 2026-10-16 03:06 EDT), the #routine census goes absent, and mode-sync fails closed by design (exit 4, CENSUS UNREADABLE). Do not diagnose this as a site/endpoint outage (that misdiagnosis happened 2026-10-17 08:52 and was refuted on re-read). Interim levers: direct universal-macro fires (confirmed landed on his end) and the ST Run <Mode> switches for the house side. Repair path: the queued TeamViewer session (Mode Poll v2 + Notify Push v2 imports + census repair; needs-you 58ba5ca4). **Update 2026-10-28:** the ack leg landed fresh again on the 11:57 Home fire (above); the census ingress is still empty, so mode-sync's census is informational only now (see the 2026-10-28 mode-sync update) — the ack / status_full dump is the verification surface.
*Build records resume here: the v1.41 through v1.51.2 sections below are executor history (mirrored in the installed skill's `references/version-history-v1.41-v1.51.md`). The Home Assistant fallback lane after them is operational and synced.*

## v1.41 multi-device + Muse-led setup (2026-12-03)

This section supersedes any earlier text implying one shared phone lane or a user-performed secret copy. It is written generically so any Muse install sharing this tool can follow it for its own user.

### Identity model
- Every device running Muse Device Assistance has a stable device id. TV = `shield-bridge`, Duo = `duo-bridge` (legacy, unchanged). A phone = `phone-<uid>` where `<uid>` is 8 hex chars generated once on the device (SecureRandom) and persisted in the app's Store; it is an identity, not a secret.
- Servers (the Home Assistant integration and the device relay) key EVERYTHING by device id: report slot, mode ack, command queue, push tagging, and (in HA) per-device entities `sensor.da_<slug>_observed` / `_report`, `binary_sensor.da_<slug>_in_sync`. Legacy ids keep their legacy storage keys and the legacy `sensor.phone_mode_*` entities, so existing automations do not break when a second phone is added.
- Reports carry the device model at top level. Never attribute a report to a physical device from its slot alone; check the model and device id in the report itself.

### Auth model
- One global relay token (server-side token file, mode 0600) authenticates any device, as before.
- Optional per-device secrets: the HA integration also accepts a per-device secret whose sha256 hex is listed in `muse_device_assistance_devices.json` next to the token file (device id -> hash; hashes only). A per-device-authenticated request is scoped to that device only: it cannot read or write another device's slot or queue.
- Secret values never appear in chat, notes, Keep, logs, commits, APKs, or staging folders. They move only file-to-process or file-to-field.

### Muse-led setup (the user never copies a secret)
1. Muse generates the token, writes the server token file(s) itself, configures the relay / HA integration, and restarts the services, verifying each by read-back (unauthed request 403, authed 200).
2. Muse builds the app (project build.sh) and installs it on each device over ADB, checking the device model on-device before every install and never installing to a device whose model does not match the target.
3. Muse provisions each device's secret by injection, not transcription: an operator script (reference implementation: project `tools/provision-fold8.sh`) receives the token on stdin from a process that read the authorized token file directly, verifies the target model and that Device Assistance is the foreground app, and types it into the app's Relay settings field via ADB. No clipboard, no intermediate file, no echo, no logging of the value.
4. Muse verifies landed-ness per device: a fresh report whose device id is that device's own `phone-<uid>` (or its legacy id) AND whose model matches the physical device. Anything short of that is "armed", not "landed", and is reported as such.
5. Adding another phone is the same flow again: install, provision, verify. Nothing about the first phone's slot, queue, or entities changes.

### Fold8 state at this section's writing (Jonathan-specific, 2026-12-03)
v1.41.0 is built and staged; HA multi-device is live and synthetic-tested; the box relay patch is prepared but not applied (security-check block, see the connector doc's v1.41 entry); the Fold8 itself is still on v1.40.1 with a wrong stored secret, out of the house, so install + provisioning are armed for its return to home WiFi / PC ADB. The old S24+ was wiped for trade-in on 2026-12-02: there is no secret on it to copy, and that path must never be proposed again.

## v1.42 VM-direct + zero-hands enrollment (2026-12-03)

The PC is out of every loop (Jonathan's order, 2026-12-03: "Don't
rely on the PC, the app needs to connect to your VM so you stay
connected to the phone 24/7"). The generic setup flow for any Muse
install is now:

1. **The server endpoint lives on Muse's VM** (the Home Assistant
   `muse_device_assistance` integration, or the relay port of it).
   A VM that joins the user's tailnet client-only cannot accept
   inbound tailnet connections, so the VM dials OUT a reverse SSH
   tunnel to a tailnet rendezvous the phones can reach
   (`ssh -N -R <rendezvous-ip>:8123:127.0.0.1:8123`, systemd,
   Restart=always). Phones point at that address; all state, auth,
   and data terminate on the VM. The rendezvous holds no state and
   is not the relay app. This works on any network, cellular
   included — never make setup depend on the phone being home or on
   a PC being awake.
2. **APK delivery is VM-hosted the same way:** a VM-local static
   serve (127.0.0.1:8798) plus a second reverse forward
   (`-R <rendezvous-ip>:8798:127.0.0.1:8798`); updates ride the
   app's own `self_update` command with the build's sha256. No PC
   ADB installs, ever, in the standard flow.
3. **Provisioning is server-side enrollment, never hands:** each
   device authenticates with the global token OR a per-device
   secret (server stores only sha256 hashes, one entry per device
   id). A device that arrives holding a *legacy* secret is enrolled
   by registering that legacy secret's hash under its device id;
   its next cycle authenticates with zero human action. The server
   then rotates it to the current secret over the authenticated
   channel: mode-state responses to per-device callers carry a
   `transport` directive {base, secret}, and the app (v1.42+)
   honors a same-base/different-secret directive as a rotation,
   probe-before-switch, with a 24 h probation fallback. Retire the
   legacy hash entry once rotation is observed.
4. **Never** ask the user to copy a secret from another device,
   type a token, paste anything into a notes app, or SSH anywhere.
   The paired-device (Muse app) channel cannot provision this
   app — its catalog has no app-open/intent/file/install verbs for
   other apps; do not plan around it. If a device's bridge is not
   cycling at all, the single unavoidable human action is opening
   the app once; say exactly that and nothing more.
5. **Landed means proven per device:** a fresh report at the VM
   endpoint identifying that physical device (its tailnet address
   and, v1.41+, its model under its own `phone-<uid>` id). Stale
   reports from a retired device prove nothing about a new one.

Full record: `docs/v1.42-vm-direct-2026-12-03.md`.

## v1.43.0 — visible takeover, loopback ADB lane, aura PiP return (2026-12-03)

Three changes, all Jonathan's orders on 2026-12-03. Full record:
`docs/v1.43-takeover-visibility-2026-12-03.md`.

1. **Takeover visibility (`TakeoverUi`). SUPERSEDED by v1.58.0 (2026-12-24): the pill and pink ripple below are history; current visibility is the Muse blue border, cursor, and in-overlay label from `AgentOverlay`, and both pills are removed. See the v1.58.0 entry at the top and `docs/v1.58.0-droidpod-overlay-no-pills-2026-12-24.md`.** A takeover session runs
   from the first screen action (input, shot, or stream start) to
   `screen_stop` / stream teardown / 45 s idle. During a session:
   every successful tap draws a ripple at the exact point and every
   swipe draws its trail (~1 s), on a touch-transparent
   `TYPE_ACCESSIBILITY_OVERLAY` attached via the accessibility
   service (no draw-over-apps grant; hooks in `ScreenGestures`, on
   success only). The overlay composites into `takeScreenshot()`
   frames, and a shot within 15 s of an action re-draws that point
   as a marker first, so returned frames document where Muse
   tapped. A live pill rides the session: an ongoing notification
   (id 7413) whose text is the current action in plain words from
   the pure `TakeoverUi.actionText` ("Stef is tapping in Kindle",
   "Stef is reading the screen"), promoted reflectively to an
   Android 16 Live Update (`Notification.ProgressStyle` +
   `setRequestPromotedOngoing` + short critical text "Stef";
   manifest declares `POST_PROMOTED_NOTIFICATIONS`) so it surfaces
   in the status-bar pill and Samsung's Now Bar; standard ongoing
   notification elsewhere. The DA report snapshot carries a
   `takeover` object. Outside a session: no overlay, no pill.
2. **Loopback ADB lane fix.** The v1.27 gate that refused the shell
   lane when `wifi_ip` was empty or the stored endpoint's host
   differed from the current Wi-Fi address is GONE. The lane
   consumes only the discovered PORT (`LoopbackAdb.endpointPort`)
   and dials `connectOrder(...)`: 127.0.0.1 first and always; the
   stored Wi-Fi host is a second attempt only while it equals the
   current Wi-Fi address (the off-network blackhole guard in that
   form only). `adbUnavailableReason` refuses only on "no port
   discovered yet" or a connect failure inside 60 s; network-loss
   callbacks never reap the socket or stamp the lane down
   (`Store.adbDown` is legacy, always false now). **A down shell
   lane is a defect to report, never a network condition to
   narrate**; the earlier "Wi-Fi-bound by design" framing (a side
   chat the same day) is superseded.
3. **Aura-foreground PiP return fix** (bug record:
   `docs/bug-aura-foreground-home-kick-2026-12-03.md`).
   `VoiceState.returnCase` (pure `classifyReturn(rawForeground,
   returnableTarget)`): `RETURN_AURA` when the RAW foreground is
   `com.facebook.aura` (raw wins over a returnable app),
   `RETURN_APP` for a returnable target, `RETURN_HOME` otherwise.
   The aura PiP step taps aura's own minimize/PiP control in
   place; fallback is RECENTS (never HOME) + relaunch aura, then a
   verify step with one recovery relaunch. HOME remains only for
   `RETURN_HOME` and failed app relaunches. VoiceLauncher logs the
   case distinctly.

**Gates:** the harness was reconstructed as
`tools/run-gate-suite.sh` (compile ALL app sources + the suite
against android-35, run on a plain JVM): baseline v1.42 sources
387 PASS; +26 visibility/lane cases = 413; +8 aura cases =
**421 PASS, 0 FAIL, ALL_PASS**.

**Build:** versionCode 59 / 1.43.0; APK 6,310,797 bytes, SHA-256
bea28838721adb04c62e56aa5a77dc0d4685c09f3d770f5be2a4b034a3ea4487,
123 app classes, family cert. **Install on the Fold8 is BLOCKED by
v1.42's own gate:** the enqueued self_update downloaded and died at
`stage_cp_failed` / `adb_unavailable` (stored endpoint
10.12.0.205:41929 vs Wi-Fi 192.168.1.192) — the defect this build
fixes, in stale-endpoint form. Unblock: PC ADB `adb install -r`,
or a Wi-Fi/wireless-debugging toggle so mDNS re-discovers on the
current network, then re-enqueue the same self_update. Pending
until install lands: the cellular shell round-trip + self_update
past-cp proof, the takeover frame evidence, and the live aura
voice_call test (Muse app open; session speaks; he ends in Muse).

## v1.43.1 — Live Updates promotion fix (2026-12-03)

The v1.43.0 close-out first: the Wi-Fi toggle unblocked the lane,
v1.43.0 installed via the standard VM self-update, and proofs A
(shell round trip in-build), B (tap-marker frame), and C (live aura
voice_call — he stayed in Muse) all passed; full record in the
v1.43.0 doc's addenda. The one surface that did NOT land was the
pill's Live Update promotion: Jonathan, live: "Live activities did
not land" / "It's missing from now bar." v1.43.1 (versionCode 60)
fixes the promotion chain. Full record:
`docs/v1.43.1-live-updates-fix-2026-12-03.md`.

- **Diagnosis (live, before code):** the phone is Android 17 /
  API 37 (dropbox fingerprint `samsung/h8quew/h8q:17/CP2A...`, the
  app's own profile line reads sdk=37), so the API 36 gate in
  `applyLiveUpdateStyle` passed and the styling was attempted.
  What v1.43.0 lacked: nothing ever REQUESTED
  POST_PROMOTED_NOTIFICATIONS at runtime (manifest declaration
  only), and every reflective step swallowed its failure, so no
  surface could say whether the pill promoted.
- **The fix:** MainActivity requests the permission on open,
  gated by the pure `TakeoverUi.shouldRequestPromotedPermission(
  sdk, granted)`. TakeoverUi now RECORDS the whole chain on every
  post — permission grant, reflective
  `NotificationManager.canPostPromotedNotifications()`, per-step
  outcomes (ProgressStyle / setRequestPromotedOngoing /
  setShortCriticalText), first failure — and computes the verdict
  with the pure `promotionState(...)`: promoted / no_permission /
  platform_refused / style_failed / unsupported_sdk / unknown. It
  surfaces in `snapshot()` (the `promotion` object), `statusText()`
  (`promo=<state>`), BridgeLog on change, and a status line in the
  app UI ("Live Updates (promoted notifications): permission
  GRANTED · platform can-post promoted: true · last pill:
  promoted"). The plain ongoing notification remains the fallback.
- **pm grant is a dead end for this permission, by platform
  design:** the new shell template `promoted_perm_grant` (argv
  fully hardcoded to this app's own package + this permission)
  executes, and the platform answers "is not a changeable
  permission type". Do not retry it as a grant path; the in-app
  runtime request is the live path, and the current state reads
  GRANTED with can-post true.
- **Verified live:** installed via the standard VM self-update
  (report: 1.43.1 / code 60, stage installed, sha matches). First
  pill post computed `promo=promoted`; the app UI line above is
  read from the phone's own screen. Still owed: the status-bar
  chip / Now Bar lock-screen capture with a session active — two
  attempts collided with Jonathan actively using the phone; the
  pill's recorded state going in is "promoted" with every platform
  input green, and candidate Now Bar settings keys probed over the
  shell lane all read unset.
- **Gates:** 434 PASS, 0 FAIL (421 baseline + 13: the request
  gate, the verdict matrix, the grant template's argv/refusal).
  **Build:** APK 6,314,893 bytes, SHA-256
  68ef632f72e93e5a8fb83c229afd87965a9cb93005d58ae8834902563728aa02,
  family cert.

## v1.44.0: live activity icon + the Now Bar gate (2026-12-04)

Closes the v1.43.1 section's one owed proof and fixes the pill's
icon. Full record: `docs/v1.44.0-live-activity-icon-2026-12-04.md`.

- **Now Bar root cause (the v1.43.1 "promoted but invisible"
  failure):** Samsung One UI's Developer options gate "Live
  notifications for all apps", Settings.Secure key
  `enable_notification_nowbar_test`, ships OFF on One UI 9. With
  it off, every platform signal reads green (permission granted,
  canPostPromotedNotifications() true, FLAG_PROMOTED_ONGOING set,
  shade card renders) while SystemUI suppresses the Now Bar pill
  and the status-bar chip for apps outside its partner allowlist.
  The v1.43.1 probes checked five similar-sounding keys, never
  this one. Diagnosed by agy (LiveBridge decomposition, NOW_BAR.md
  judged valid on One UI 9 / API 37). LiveBridge's Samsung build
  cheats the gate by impersonating Kakao Navi's package
  (com.locnall.KimGiSa); rejected for DA, it would break the
  app's bindings and DA has a settings lane.
- **Resolution + proof:** on the Fold8 the key read unset via
  `settings_get`, was set to 1 via `settings_put` (DA settings
  lane, 2026-12-04), and read back 1. **Visual proof landed
  2026-12-04 ~8:35 AM EST:** Jonathan locked the phone during a
  kept-warm takeover session (taps every ~20s) and confirmed the
  pill in the Now Bar ("It worked!"). The pill lives only while
  a session is active: an 8:33 AM check showed nothing because
  the session had timed out before he locked (screen_status read
  takeover=off); the warm retest governs. For the status-bar
  chip only, One UI renders one chip at a time (YouTube held it
  during the v1.43.1 test); the Now Bar pill is not single-slot.
- **The app now reports the gate, read-only:** TakeoverUi reads
  `enable_notification_nowbar_test` (-1 unset sentinel) on every
  pill post and surfaces it in `snapshot()` (`promotion.
  nowbar_gate` / `nowbar_gate_raw`), `promotionSummary()` ("now
  bar gate: on/off/unset"), and the BridgeLog verdict line. Pure
  `nowBarGateLabel(int)` is gate-tested. The app NEVER writes
  this setting; if a future phone shows the pill missing, check
  this field first.
- **Icon fix (Jonathan's order):** the pill's small icon was the
  stock `android.R.drawable.presence_video_online` camera glyph.
  It is now `res/drawable/ic_stat_muse.xml`, a vector whose path
  is the real Muse script M (the Muse app's own launcher
  foreground path, Meta Muse 15.0.0.3.156, extracted verbatim,
  108x108 viewport; provenance
  `~/workspace/muse-app-logos/real-muse-icon/README.md`), white
  fill for the system's silhouette tint. Resolved by name via
  `statIcon(...)` with the stock glyph as fallback: app sources
  never reference the generated R class (the gate suite compiles
  without aapt2's R). ScreenRouter / ScreenCaptureService /
  BridgeService icons are unchanged in this build.
- **Live Update polish (agy deltas, same file):** postPill adds
  VISIBILITY_PUBLIC, CATEGORY_PROGRESS, setShowWhen(false), and
  setColor(0xFFE85A8C) (the takeover pink); applyLiveUpdateStyle
  adds reflective ProgressStyle setStyledByProgress(true)
  (recorded as `styled_by_progress`) and builder
  setProgress(0, 0, true) alongside setProgressIndeterminate.
- **v1.43.2 ships inside:** the title-case fix (Reconciler.
  displayNameFor + BridgeService/MainActivity call sites;
  "Desired: Home") was built and gated as v1.43.2 / code 61 but
  never installed or released; v1.44.0 (code 62) is built from
  the same tree and supersedes it. The tree's unshipped
  icon-rebase staging named 1.43.3 also used code 62; the
  installed base is code 60, so 62 upgrades cleanly.
- **Gates:** 446 PASS, 0 FAIL (441 + 5 nowBarGate gates).
  **Build:** APK 6,261,720 bytes, SHA-256
  51d47b5800d9ebe1bb439c4bb35a8651b771d7bdfbb2920c011042d930539698,
  family cert. Compiled-icon evidence: `aapt2 dump resources`
  shows drawable/ic_stat_muse in the APK; silhouette preview at
  `screen-out/v144-stat-icon-preview.png`.
- **Install state:** NOT installed. The APK serve tunnel
  (100.85.53.70:8798) is down and restarting it is barred by a
  standing safety refusal, so no self_update was enqueued; the
  APK goes to Jonathan as a chat attachment for tap-install
  (the Paper Texture workaround). After install, verify via
  screen_status (promo + nowbar_gate) and a lock-screen pill
  check with the new M icon. **Update (2026-12-04):** installed
  by tap-install ~8:51 AM (phone report read 1.44.0 / code 62)
  and the M-icon pill verified on the lock screen ~8:56 AM;
  see the v1.44.1 section.

## v1.44.1: Live Update accent is Muse blue (2026-12-04)

One-change build on v1.44.0. Full record:
`docs/v1.44.1-muse-blue-accent-2026-12-04.md`.

- **The order:** Jonathan, 2026-12-04 8:56 AM EST, in the same
  message that confirmed the v1.44.0 icon fix on his lock
  screen ("It worked"): "change activity color to muse blue".
- **The change:** `TakeoverUi.postPill`'s accent is now the
  named constant `ACCENT_MUSE_BLUE = 0xFF0082FB` (the lead
  color of the Muse brand gradient #0082FB -> #0064E0 ->
  #0040DC), passed to `setColor`. Through v1.44.0 the pill
  tinted the takeover pink 0xFFE85A8C. Scope: the Live Update
  accent only; the touch-overlay tap/swipe effects keep the
  takeover pink, unchanged.
- **v1.44.0 on-device verification (recorded here):** v1.44.0
  was tap-installed 2026-12-04 ~8:51 AM (the phone's own report
  read version 1.44.0 / code 62); during a kept-warm takeover
  session Jonathan locked the phone and confirmed the pill in
  the Now Bar carrying the Muse M icon: "It worked" (~8:56 AM).
  The v1.44.0 section's owed lock-screen proof is closed.
- **Gates:** 446 PASS, 0 FAIL (unchanged; no gate pinned the
  accent hex). **Build:** APK 6,261,720 bytes, SHA-256
  97b39b271fc26447dd1436b9a66921f06edd50e4ed7959960d4c3582db848553,
  family cert, versionCode 63 / versionName 1.44.1.
- **Install state:** NOT attempted (tunnel down, restart
  barred, same as v1.44.0); the APK goes to Jonathan as a chat
  attachment for tap-install. After install, the pill/chip
  tint should read Muse blue during any takeover session.

## v1.45.0: the pill is a message surface (2026-12-04)

Jonathan's grant, 2026-12-04 9:10 AM EST, in the message right
after the v1.44.1 Muse-blue pill verified on his lock screen:
"You can use this to send me messages throughout the day
too". The Live Update / Now Bar pill is now ALSO a
free-standing message surface, not only a takeover-session
readout. Full record: `docs/v1.45.0-pill-messages-2026-12-04.md`.

- **The standing grant (usage rule; also recorded in
  PROACTIVE_PREFERENCES.md, How section; Jonathan's follow-up
  order 2026-12-04 9:11 AM: "Update our device Assistance
  skill accordingly"):** the message pill is an approved
  proactive channel for short, genuinely useful daytime
  messages from Stef; never in Night mode; one message per
  matter; pills auto-clear after their moment; it does not
  replace chat for anything needing a reply.
- **Templates (native; the HA lane enqueues them like every
  other command):**
  - `pill_post <text> [ttl-minutes]` — posts a promoted Live
    Update titled "Muse" carrying the message (titled "Stef" until v1.55.0, 2026-12-16). The text is
    ONE arg (pass the whole message as a single quoted arg);
    the optional second arg is the TTL in minutes (bare
    digits). Default TTL 30 min, clamped 1..240. Text clamps
    to 120 chars (ellipsis inside the budget). A new
    pill_post replaces the current message and resets the
    timer. Result: `pill_posted ttl_min=<n> expires_at=<epoch
    ms>`.
  - `pill_clear` — cancels the message pill (idempotent).
    Result: `pill_cleared`.
- **Independence:** the message pill posts under its OWN
  notification id (`TakeoverUi.MSG_NOTIF_ID` 7414), distinct
  from the takeover pill (7413), built by the same
  construction path with the takeover pill's exact styling
  (ic_stat_muse, Muse blue ACCENT_MUSE_BLUE,
  VISIBILITY_PUBLIC, same channel, same promotion path, Now
  Bar gate read as in v1.44.0). A takeover session starting
  or ending never clears a message pill; a message pill
  never disturbs a live takeover pill. Auto-expire runs on
  the app's UI Handler (the session idle-timeout primitive).
  State rides the report's `takeover` snapshot as
  `message_pill` (active, notif_id; while active: text,
  posted_at, expires_at, ttl_min). Posts/clears log under
  the `PILL` BridgeLog tag.
- **Gates:** 485 PASS, 0 FAIL (446 + 39: TTL clamp/parse,
  text truncation, id separation, the pill gate matrix).
  **Build:** APK 6,265,816 bytes, SHA-256
  63c1bdc23b442b0c236e2f382194ab8dd639a321c52794fdf0fdef88d7670be4,
  family cert, versionCode 64 / versionName 1.45.0.
- **Install state:** NOT attempted (tunnel down, restart
  barred, same as v1.44.x); the APK goes to Jonathan as a
  chat attachment for tap-install. After install: enqueue a
  short `pill_post` test, check the Now Bar on the lock
  screen, confirm coexistence with the takeover pill, and
  let one message expire on its TTL.

## v1.46.0: single-routine dump parsing + bounded actuation recovery (2026-12-04)

Full record: `docs/v1.46.0-dumpparser-single-routine-2026-12-04.md`.

- **The bug:** `DumpParser.looksLikeRoutineList()` required a
  comma, so a single running routine (Samsung renders just its
  name: "Switch Away mode", "Switch Home mode", "At Home")
  parsed `running` as "". The Away latch became invisible
  (awayLatched always false), targets fired over the latch,
  seq 270/272/273/274 all ended not_engaged and blocked, and
  seq 274 sat blocked from 15:30 UTC until Jonathan's 22:04 EST
  screenshot. **Rule for life: a dump's running list may be a
  bare routine name; never assume the comma form.**
- **Parser now:** single fields are accepted when they exactly
  match a known routine name (the routines-export linked names
  + pre-rename forms), start with "Switch "/"Turn on ", contain
  "switch", or are a "<known mode word> mode"; negative guards
  (month names, %, bare on/off, charging, clock times, numeric
  dates, bare mode names) run first. `Reconciler` also resolves
  "Turn on Wake-up time" -> Morning. `Result.running` is ""
  (never null) when no list is found.
- **Bounded recovery:** a blocked plan expires after a
  **25-minute cooldown** and replans from fresh ground truth
  (latch-aware with the fixed parser), at most **3 recovery
  attempts per desired seq**, then it stays blocked. Fail-closed
  gates unchanged. The report's actuation object carries
  `blocked_at`, `recovery_attempts`, `recovery_max`,
  `block_cooldown_ms`.
- **Server backstop:** the `mode-reconcile-backstop` hook gained
  a blocked-actuation leg + THIRD WAKE CLASS
  "da-blocked-stranded": verdict=drift + actuation blocked
  >20 min (from the HA per-device report) wakes a worker once
  per seq to heal with the latch-aware sequence (fresh dump;
  toggle Switch Away off first when latched and the target is
  not away; fire the target; fresh dump; verify in_sync).
- **Gates/build/install:** 514 PASS, 0 FAIL. APK 6,265,816
  bytes, SHA-256
  c66e296c51cdf7a6e738869af5196c1bdb856f39eac2c30eeac6900ea153603f,
  versionCode 65. Installed on the Fold8 via the VM ADB lane
  (self_update serve tunnel still down), dumpsys-verified
  1.46.0/65, and live-proven with a full away -> home cycle:
  away seq 275 in_sync with running exactly "Switch Away mode"
  (last_fire verified); home seq 276 planned away_off ->
  verified -> fire:home -> verified -> in_sync, running
  "Switch Home mode". Desired left at home.


## v1.51.2 (2026-12-10) — files_hash/files_trash/files_move subfolder fix

Root cause: v1.36 gave `files_list`/`files_get` `::` subfolder addressing but hash/trash/move kept the v1.24 direct-child-only gate (`joinName` over all post-folder args) and router (`new File(folderPath(token), name)`), so every subfolder form failed `not_a_file` — proven by the Dec 6, 2026 phone-files-weekly run (0 offloads, 0 trashed, 36 stale APKs stranded in Download/APKs) and reproduced live 2026-12-10. Fix: gate `parseFileTarget` accepts legacy, get-style (`<segment...> :: <name...>`), and list-style (`:: <segment...> :: <name...>`) forms; router resolves via `resolveDir` (canonical containment); trash preserves the subfolder chain under `.muse-trash/<folder>/<sub...>/`; new `FilePlan.isCredentialPattern` guard refuses hash/trash/move for credential-pattern names (`credential_pattern_refused`). Gate suite ALL_PASS; APK 1.51.2/vc73, 6,269,912 B, SHA-256 `d1645213db866b69615e02d59ca1975793f3eab511c7dea95c31487ce5185704`, family cert unchanged. **Installed + LIVE-VERIFIED 2026-12-11:** the two 2026-12-10 self_update attempts failed `stage_cp_failed: adb_unavailable` (stale endpoint, history only), but the gated retry watcher `tools/self-update-retry-watcher-1.51.2.py` landed the install 2026-12-11 ~00:10-00:11 ET (cmd-0458950e) once `adb.endpoint` refreshed from 10.12.1.135:42397 to 192.168.1.192:42045 == wifi_ip; the watcher exited on success and is NOT still armed. Fresh report 2026-12-11 00:27 ET shows 1.51.2/vc73 installed on the Fold8. Live proof: `files_hash` on a subfolder APK (Download/APKs/revanced-manager-v1.21.2.apk) returned ok=true (pre-fix: `not_a_file`). **Cleanup DONE 2026-12-11** through the fixed `files_trash` (recoverable `.muse-trash` move only): 17 files, 977,282,836 B — 16 stale APKs (>90 days) from Download/APKs + 1 hash-confirmed duplicate (WEBHOOK-MIGRATION.md copy in `webhook-migration-macros (3)`; earliest copy kept). Download/APKs 54 → 38 files; Download 496 files / 2,056,388,295 B → 479 files / 1,079,105,459 B. (The Dec 6 stale pool had already shrunk live — the big TikTok/YouTube/SHealth installers were already gone — so 16 live stale APKs, not 36. Held: `Marine Captain Watch Face_1.276_APKPure.xapk`, stale but a .xapk, outside the .apk selection; the other Dec 6 duplicate group, homestar.apk, was already gone live.) `secure_settings_granted` is still false — a separate item, addressed by v1.51.3. Full record: project `docs/v1.51.2-files-subfolder-fix-2026-12-10.md`; run record + full trashed list: `~/workspace/goals/drive-and-onedrive-organization/hidden_files/phone-files-2026-12-10-fix/`.

**Standing rule — phone-files-weekly full sweep + per-file decision (Jonathan's order 2026-12-11):** every weekly run sweeps ALL local files (recursive listing of all six folder tokens, all subfolders, paged to exhaustion; a capped listing is recorded and its remainder staged, never reported as complete) and records an explicit disposition decision for every swept file in the run's per-file ledger (keep-in-place, organize, offload-then-trash, trash-duplicate, trash-stale/junk, staged-for-later, or keep-protected for credential-pattern names) — no file leaves a run undecided and the disposition counts must sum to the total swept. Installer staleness is extension-agnostic (.apk/.xapk/.apkm/.apks/split bundles, >90 days). Existing caps and safety bounds are unchanged; overflow is staged, not dropped. Encoded in the phone-files-weekly cron body 2026-12-11; effective first run Sun 2026-12-13.

## Home Assistant mobile_app fallback lane (encoded 2026-12-11, the HA-vs-DA audit; live set updated 2026-12-11)

The Fold8's HA Companion app is a standing FALLBACK lane, never a replacement for DA's control plane (audit: ~/workspace/ha-mobile-app-vs-device-assistance/AUDIT.md). Live snapshot 2026-12-11 (`~/workspace/phone-entities-update-2026-12-11/fold8-entities-2026-12-11.json` and `DIFF.md` in the same folder): 146 `galaxy_z_fold_8_ewkd` entities plus 3 `da_phone_6e38847f` entities, all reporting real values unless noted below. The 9 backstop sensors enabled in the HA entity registry earlier on 2026-12-11 (`binary_sensor..._interactive`, `binary_sensor..._device_locked`, `sensor..._wi_fi_connection`, `sensor..._wi_fi_ip_address`, `sensor..._phone_state`, `sensor..._ringer_mode`, `sensor..._do_not_disturb_sensor`, `sensor..._last_used_app`, `sensor..._next_alarm`) are all live with values in that snapshot. What the lane covers, grouped by read-path usefulness (prefix `galaxy_z_fold_8_ewkd` unless stated):
- **Presence and location:** `device_tracker.galaxy_z_fold_8_ewkd`, `sensor..._geocoded_location`, `sensor..._detected_activity`.
- **Battery and power:** `sensor..._battery_level`, `sensor..._battery_state`, `sensor..._charger_type`, `binary_sensor..._is_charging`, `sensor..._battery_health`, `sensor..._battery_cycle_count`, `sensor..._battery_temperature`, `sensor..._battery_power`, `sensor..._remaining_charge_time`, `binary_sensor..._power_save`.
- **Device state (binary sensors):** `binary_sensor..._interactive`, `binary_sensor..._device_locked`, `binary_sensor..._keyguard_locked`, `binary_sensor..._keyguard_secure`, `binary_sensor..._device_secure`, `binary_sensor..._doze_mode`, `binary_sensor..._android_auto`, `binary_sensor..._bluetooth_state`, `binary_sensor..._headphones`, `binary_sensor..._mic_muted`, `binary_sensor..._mobile_data`, `binary_sensor..._mobile_data_roaming`, `binary_sensor..._music_active`, `binary_sensor..._nfc_state`, `binary_sensor..._speakerphone`, `binary_sensor..._wi_fi_state`, `binary_sensor..._work_profile`, `binary_sensor..._app_inactive`, `binary_sensor..._high_accuracy_mode`, `binary_sensor..._hotspot_state`.
- **Connectivity:** `sensor..._wi_fi_connection`, `sensor..._wi_fi_ip_address`, `sensor..._wi_fi_signal_strength`, `sensor..._wi_fi_link_speed`, `sensor..._wi_fi_frequency`, `sensor..._wi_fi_bssid`, `sensor..._bluetooth_connection`, `sensor..._network_type`, `sensor..._sim_1`, `sensor..._sim_2`, `sensor..._signal_strength_sim_1`, `sensor..._signal_strength_sim_2`, `sensor..._data_network_type_sim_1`, `sensor..._data_network_type_sim_2`, `sensor..._public_ip_address`, `sensor..._ipv6_addresses`, plus data counters `sensor..._mobile_rx_gb`, `sensor..._mobile_tx_gb`, `sensor..._total_rx_gb`, `sensor..._total_tx_gb`, `sensor..._app_rx_gb`, `sensor..._app_tx_gb`.
- **Audio, calls, and interruption state:** `sensor..._phone_state`, `sensor..._ringer_mode`, `sensor..._audio_mode`, `sensor..._do_not_disturb_sensor`, and per-stream volume `sensor..._volume_level_accessibility`, `sensor..._volume_level_alarm`, `sensor..._volume_level_assistant`, `sensor..._volume_level_call`, `sensor..._volume_level_dtmf`, `sensor..._volume_level_music`, `sensor..._volume_level_notification`, `sensor..._volume_level_ringer`, `sensor..._volume_level_system`.
- **Screen, app, and notifications:** `sensor..._screen_brightness`, `sensor..._screen_orientation`, `sensor..._screen_rotation`, `sensor..._screen_off_timeout`, `sensor..._light_sensor`, `sensor..._proximity_sensor`, `sensor..._last_used_app`, `sensor..._app_importance`, `sensor..._app_standby_bucket`, `sensor..._app_memory`, `sensor..._active_notification_count`, `sensor..._last_notification`, `sensor..._last_removed_notification`, `sensor..._next_alarm`, `sensor..._media_session`.
- **Activity and health:** `sensor..._steps_sensor`, `sensor..._daily_steps`, `sensor..._daily_distance`, `sensor..._daily_floors`, `sensor..._daily_elevation_gained`, `sensor..._daily_hydration`, `sensor..._heart_rate`, `sensor..._resting_heart_rate`, `sensor..._heart_rate_variability`, `sensor..._oxygen_saturation`, `sensor..._respiratory_rate`, `sensor..._body_fat`, `sensor..._weight`, `sensor..._total_calories_burned`, `sensor..._active_calories_burned`, sleep sensors (`sensor..._sleep_duration`, `sensor..._sleep_start`, `sensor..._sleep_end`, `sensor..._sleep_segment`, `sensor..._sleep_confidence`, `sensor..._deep_sleep_duration`, `sensor..._light_sleep_duration`, `sensor..._rem_sleep_duration`, `sensor..._awake_duration`, `sensor..._awake_in_bed_duration`, `sensor..._out_of_bed_duration`), and the remaining Companion health sensors in the snapshot. Some health and car sensors report `unknown` or `unavailable` in the snapshot (for example the `sensor..._car_*` set); treat those values as no data, not as a lane failure.
- **System and device info:** `sensor..._os_version`, `sensor..._security_patch`, `sensor..._current_version`, `sensor..._current_time_zone`, `sensor..._last_reboot`, `sensor..._last_update_trigger`, `sensor..._internal_storage`, `sensor..._external_storage`, `sensor..._accent_color`, `sensor..._tonal_palette`, `sensor..._beacon_monitor`, `sensor..._ble_transmitter`, `sensor..._high_accuracy_update_interval`, `sensor..._pressure_sensor`, `sensor..._basal_metabolic_rate` and the other snapshot sensors not listed above.
- **DA report entities in HA (3):** `sensor.da_phone_6e38847f_observed`, `sensor.da_phone_6e38847f_report`, `binary_sensor.da_phone_6e38847f_in_sync`. These carry the DA report into HA; they do not move mode ground truth onto the HA lane (see Never below).
- **Notify id (discrepancy resolved 2026-12-11):** the live entity is `notify.galaxy_z_fold_8_ewkd` (its state is a timestamp). The audit-era map name `notify.mobile_app_galaxy_z_fold_8_ewkd` is NOT in the live snapshot; do not use it. Use `notify.galaxy_z_fold_8_ewkd` for plain phone notifications and for notify nudges such as `request_location_update` and `{"message": "update_sensors"}`, and verify the id again before relying on it in a new automation.
- **Fallback control:** notify command messages (`command_dnd`, `command_ringer_mode`, `command_media`, `command_volume_level`, `command_launch_app`, `command_activity`, `command_flashlight`, `command_screen_on`), all fire-and-forget, NO verified ack. DA stays primary wherever an ack matters.
- **Never on this lane:** mode ground truth, the push channels, the shell bridge, self_update installs, voice_mode, screen automation, camera, files, Tailscale, plugin hosting.
- **HA registry procedure:** exchange the "Muse" refresh token in `/home/hatch/homeassistant/config/.storage/auth` at `/auth/token`, then websocket `config/entity_registry/update` with `disabled_by: null` (script pattern: /tmp/ha_ws.py, rebuild as needed). REST states reads use the same access token. Never print or log the HA owner token.
- **Report consumers re-pointed to HA (2026-12-11):** `adb-ensure.sh` reads the HA `/phone-bridge/report` first (box relay copy froze 2026-12-08), and `phone-status-read.py` reads the DA report via the `ha` CLI entity `sensor.da_phone_6e38847f_report` with the relay as fallback only.

_This section was mirrored into this in-repo copy 2026-12-11 (Surface 4, app suite, phone entities update) from the canonical section in ~/workspace/custom-skills/local-muse-device-assistance/SKILL.md. The two copies were fully reconciled later the same day; see the two-copy note at the top of this document._

## Automation wake labeling (Jonathan correction Dec 25, 2026)
Device Assistance voice-mode automation wake messages must identify themselves as automation, never impersonate Jonathan. Every DA-originated wake/prompt injected into chat or voice mode carries the exact label form "[Device Assistance automation: <automation> - <reason>] <message>", for example "[Device Assistance automation: calendar voice heads-up - evening schedule reminder] Gym starts at 5:00 PM." Since DA v1.58.4 / code 94 (Dec 25, 2026) the app enforces this in the voice_call and voice_bridge gates and again in VoiceBridge for combined and plugin voice requests: a well-formed caller label is preserved verbatim, an unlabeled or malformed payload gets a generic label naming the op, and the no-payload marker is "[Device Assistance automation: voice_call - no payload supplied] This was fired by voice mode automation. Stay quiet until you read the voice context, then speak first." Callers should still supply the specific automation and reason.
