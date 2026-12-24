package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * All bridge state in one SharedPreferences file: relay settings (entered
 * on-device, NEVER hardcoded — no secret ships in this APK), the latest
 * ground truth, the latest desired state, the Away-latch belief, and the
 * reconciler's last verdict.
 */
public final class Store {
    private static final String PREFS = "bridge";

    // Settings
    public static final String K_BASE_URL = "base_url";       // e.g. https://vps.taila56db5.ts.net:8443 (box relay, Tailscale Serve form)
    public static final String K_SECRET = "secret";           // mode-state poll secret, entered on device
    public static final String K_SERVICE_ON = "service_on";
    // v1.41 multi-device: this phone's stable relay identity suffix
    // (8 hex chars, SecureRandom, generated once; see deviceUid()).
    // Not a secret: it is the public device id the relay keys on.
    public static final String K_DEVICE_UID = "device_uid";

    // Transport migration (v1.9) — the Relay can hand the app a new
    // base URL + secret (the local relay) inside a mode-state response
    // (RelayClient.handleTransportDirective). The previous pair is
    // kept here so BridgeService's probation fallback can revert if
    // the new base proves unreachable. Secrets live only in these
    // prefs — never in the APK, never in the log.
    public static final String K_BASE_URL_PREV = "base_url_prev";
    public static final String K_SECRET_PREV = "secret_prev";
    public static final String K_TRANSPORT_SWITCHED_AT = "transport_switched_at";         // epoch ms of the switch
    public static final String K_TRANSPORT_PROBATION_UNTIL = "transport_probation_until"; // epoch ms probation ends

    // Ground truth (from GroundTruthListener)
    public static final String K_GT_MODE = "gt_mode";         // Samsung mode name, e.g. "Home", "Sleep", "None"
    public static final String K_GT_RUNNING = "gt_running";   // running routines list text
    public static final String K_GT_AT = "gt_at";             // epoch ms of last census ground truth
    public static final String K_GT_PARSE_OK = "gt_parse_ok";
    // Census ground truth (v1.48.0; sole source since v1.49.0):
    // the per-routine notification census + Settings.Global mode.
    // The Device Status dump / status_full path was removed
    // entirely in v1.49.0. See docs/census-inventory-2026-12-05.md
    // and docs/v1.49.0-status-full-removed-2026-12-05.md.
    public static final String K_GT_SOURCE = "gt_source";           // "census"|""
    public static final String K_CENSUS_MODE = "census_mode";       // Settings.Global mode name or "None"
    public static final String K_CENSUS_RUNNING = "census_running"; // complete comma-joined running list
    public static final String K_CENSUS_AT = "census_at";           // epoch ms of last census rebuild
    public static final String K_CENSUS_LIVE = "census_live";       // listener connected (census is event-live)

    // Desired state (from the Relay)
    public static final String K_DESIRED_MODE = "desired_mode"; // house mode: home|night|morning|away
    public static final String K_DESIRED_SEQ = "desired_seq";
    public static final String K_DESIRED_AT = "desired_at";

    // ADB bridge (v1.1)
    public static final String K_ADB_ENDPOINT = "adb_endpoint";       // "ip:port" of _adb-tls-connect
    public static final String K_ADB_ENDPOINT_AT = "adb_endpoint_at"; // epoch ms of last CONNECT endpoint update (v1.53: pairing resolves never refresh this)
    public static final String K_ADB_ENDPOINTS_JSON = "adb_endpoints_json";
    public static final String K_ADB_PAIRING_OPEN = "adb_pairing_open";
    public static final String K_ADB_HEAL_ON = "adb_heal_on";         // self-heal armed (default true)
    public static final String K_ADB_HEAL_LAST_LOG = "adb_heal_last_log";
    public static final String K_ADB_WIFI_IP = "adb_wifi_ip";
    // v1.27 lag fix (docs/lag-diagnosis-2026-11-18.md): ADB lane
    // health bookkeeping for the fail-fast gate + report visibility.
    // v1.52.0 stale-endpoint auto-cycle (AdbBridge): wireless debugging
    // ON but its mDNS advertisement stale — cycle off->on bookkeeping.
    public static final String K_ADB_CYCLE_STAGE = "adb_cycle_stage";           // "" | "off_pending" | "verify"
    public static final String K_ADB_CYCLE_AT = "adb_cycle_at";                 // epoch ms the OFF write landed
    public static final String K_ADB_CYCLE_REASON = "adb_cycle_reason";         // e.g. endpoint_stale_312m
    public static final String K_ADB_CYCLE_RESULT = "adb_cycle_result";         // pending|recovered_fresh_endpoint|no_fresh_advertisement|reenable_failed|off_write_failed
    public static final String K_ADB_CYCLE_ATTEMPTS = "adb_cycle_attempts";     // attempts in the current episode
    public static final String K_ADB_CYCLE_EPISODE_AT = "adb_cycle_episode_at"; // endpoint_at identifying the episode
    public static final String K_ADB_CYCLE_TOTAL = "adb_cycle_total";           // cumulative cycles fired
    public static final String K_ADB_CYCLE_STALE_SINCE = "adb_cycle_stale_since"; // first tick the current staleness was observed
    public static final String K_ADB_CYCLE_NEXT_AT = "adb_cycle_next_at";       // backoff: earliest next attempt
    public static final String K_ADB_CYCLE_ENDPOINT_BEFORE = "adb_cycle_endpoint_before";
    public static final String K_ADB_CYCLE_LAST_LOG = "adb_cycle_last_log";     // throttled skip logging
    public static final String K_ADB_CYCLE_EPISODE_START = "adb_cycle_episode_start"; // v1.53: start of the 6 h auto-cycle attempt window
    // v1.53.0 active Wi-Fi endpoint probe (AdbBridge): a bounded ADB
    // CNXN handshake against wifi_ip:connect_port, async, persisted
    // for the report's adb.probe object.
    public static final String K_ADB_PROBE_AT = "adb_probe_at";               // epoch ms the last probe completed
    public static final String K_ADB_PROBE_OK = "adb_probe_ok";               // last probe saw STLS/AUTH/CNXN
    public static final String K_ADB_PROBE_FAILS = "adb_probe_fails";         // consecutive probe failures (current endpoint)
    public static final String K_ADB_PROBE_FIRST_FAIL_AT = "adb_probe_first_fail_at"; // epoch ms the current failure run began
    public static final String K_ADB_PROBE_DETAIL = "adb_probe_detail";       // typed outcome: stls|auth|cnxn|connect_refused|timeout|eof|bad_magic|unexpected_<hex>|io_<class>
    public static final String K_ADB_PROBE_ENDPOINT = "adb_probe_endpoint";   // "ip:port" the probe state describes
    public static final String K_ADB_DOWN = "adb_down";                 // legacy: pre-v1.43 Wi-Fi loss set this; v1.43 never sets it (loopback lane)
    public static final String K_ADB_CONNECT_FAIL_AT = "adb_connect_fail_at"; // epoch ms of the last failed connect pass
    public static final String K_ADB_CONNECT_OK_AT = "adb_connect_ok_at";     // epoch ms of the last successful connect

    // Reconciler verdict
    public static final String K_VERDICT = "verdict";         // in_sync|drift|unknown
    public static final String K_PLAN = "plan";               // reconciler plan text when drift

    // Actuation (v1.40) — the live plan-execution state Actuation.java
    // owns: the stored plan for the current desired seq, the step
    // awaiting verification, the per-seq block, the latest decision
    // and last fire (the report's actuation object), and the capped
    // decision history (JSON array string).
    public static final String K_ACT_PLAN_SEQ = "act_plan_seq";
    public static final String K_ACT_PLAN_MODE = "act_plan_mode";
    public static final String K_ACT_PLAN_STEPS = "act_plan_steps"; // comma-joined step ids
    public static final String K_ACT_PLAN_INDEX = "act_plan_index";
    public static final String K_ACT_PENDING_STEP = "act_pending_step";
    public static final String K_ACT_PENDING_KEY = "act_pending_key";
    public static final String K_ACT_PENDING_SEQ = "act_pending_seq";
    public static final String K_ACT_PENDING_DESIRED = "act_pending_desired";
    public static final String K_ACT_PENDING_AT = "act_pending_at";
    public static final String K_ACT_PENDING_CYCLES = "act_pending_cycles";
    public static final String K_ACT_PENDING_GT_AT = "act_pending_gt_at"; // gt timestamp at fire time (v1.47.0 verify gate)
    public static final String K_ACT_PENDING_ESCALATED = "act_pending_escalated"; // v1.51.0: the pending fire already used its wake+unlock re-fire
    public static final String K_ACT_BLOCKED_SEQ = "act_blocked_seq";
    public static final String K_ACT_BLOCKED_SIG = "act_blocked_sig";
    public static final String K_ACT_BLOCKED_REASON = "act_blocked_reason";
    public static final String K_ACT_BLOCKED_AT = "act_blocked_at";
    public static final String K_ACT_RECOVERY_SEQ = "act_recovery_seq";
    public static final String K_ACT_RECOVERY_COUNT = "act_recovery_count";
    public static final String K_ACT_DEC_AT = "act_dec_at";
    public static final String K_ACT_DEC_SEQ = "act_dec_seq";
    public static final String K_ACT_DEC_DESIRED = "act_dec_desired";
    public static final String K_ACT_DEC_OBSERVED = "act_dec_observed";
    public static final String K_ACT_DEC_VERDICT = "act_dec_verdict";
    public static final String K_ACT_DEC_ACTION = "act_dec_action";
    public static final String K_ACT_DEC_STEP = "act_dec_step";
    public static final String K_ACT_DEC_TARGET = "act_dec_target";
    public static final String K_ACT_DEC_ROUTINE = "act_dec_routine";
    public static final String K_ACT_DEC_REASON = "act_dec_reason";
    public static final String K_ACT_LF_SEQ = "act_lf_seq";
    public static final String K_ACT_LF_DESIRED = "act_lf_desired";
    public static final String K_ACT_LF_STEP = "act_lf_step";
    public static final String K_ACT_LF_TARGET = "act_lf_target";
    public static final String K_ACT_LF_ROUTINE = "act_lf_routine";
    public static final String K_ACT_LF_AT = "act_lf_at";
    public static final String K_ACT_LF_GT_AT = "act_lf_gt_at";
    public static final String K_ACT_LF_OUTCOME = "act_lf_outcome";
    public static final String K_ACT_LF_OUTCOME_AT = "act_lf_outcome_at";
    public static final String K_ACT_HISTORY = "act_history";
    public static final String K_LAST_REPORT_AT = "last_report_at";
    public static final String K_LAST_REPORT_CODE = "last_report_code";

    // Loopback shell bridge (v1.4) — in-app pairing with the phone's own
    // wireless debugging; allowlisted commands pulled from the Relay.
    // The RSA key + cert live in app-private FILES (LoopbackAdb), never
    // in prefs; only state flags live here.
    public static final String K_SHELL_PAIRED = "shell_paired";           // pairing completed at least once
    public static final String K_SHELL_SELF_TEST_OK = "shell_self_test_ok"; // battery template passed over loopback
    public static final String K_SHELL_ON = "shell_on";                   // UI switch: executor armed (default false; auto-set true when the self-test first passes)
    public static final String K_SHELL_LAST_ID = "shell_last_id";
    public static final String K_SHELL_LAST_TEMPLATE = "shell_last_template";
    public static final String K_SHELL_LAST_OK = "shell_last_ok";
    public static final String K_SHELL_LAST_MS = "shell_last_ms";
    public static final String K_SHELL_LAST_AT = "shell_last_at";
    // v1.20 local channel (Muse Launcher Pack): pairing token +
    // pending claim window + execution bookkeeping. The token value
    // itself is never logged and never leaves this app except to
    // the cert-verified pack at claim time.
    public static final String K_LC_TOKEN = "lc_token";
    public static final String K_LC_PENDING_TOKEN = "lc_pending_token";
    public static final String K_LC_PENDING_UNTIL = "lc_pending_until";
    public static final String K_LC_PAIRED_AT = "lc_paired_at";
    public static final String K_LC_LAST_TEMPLATE = "lc_last_template";
    public static final String K_LC_LAST_OK = "lc_last_ok";
    public static final String K_LC_LAST_AT = "lc_last_at";
    public static final String K_LC_LAST_MS = "lc_last_ms";
    public static final String K_LC_COUNT = "lc_count";
    public static final String K_LC_REFUSED = "lc_refused";
    public static final String K_LC_WINDOW_START = "lc_window_start";
    public static final String K_LC_WINDOW_COUNT = "lc_window_count";
    // v1.37 local pairing fix: last refusal reason + timestamp, so a
    // failed pairing attempt is diagnosable from the relay report
    // instead of only from the on-device log.
    public static final String K_LC_LAST_REFUSAL = "lc_last_refusal";
    public static final String K_LC_LAST_REFUSAL_AT = "lc_last_refusal_at";

    // v1.5 extension pack — native (on-device) commands.
    // Routine firing (v1.35) — last routine_fire attempt's
    // bookkeeping, mirrored by RoutineFirer and carried in the
    // report's routine_fire.last_fire object. The per-key link
    // intents/names themselves live under rf_link_<key> /
    // rf_link_name_<key> prefs owned by RoutineFirer (the registry
    // is code, not prefs schema).
    public static final String K_RF_LAST_KEY = "rf_last_key";
    public static final String K_RF_LAST_AT = "rf_last_at";
    public static final String K_RF_LAST_RESULT = "rf_last_result";
    // Switch exclusivity (v1.55.0): the persisted explicit-flip
    // coordinator job SwitchExclusivity owns. State is committed
    // before every fire so a restart resumes at verification and
    // can never double-toggle a switch.
    public static final String K_RF_EXCL_STATE = "rf_excl_state"; // running|verified|blocked
    public static final String K_RF_EXCL_TARGET = "rf_excl_target";
    public static final String K_RF_EXCL_DIRECTION = "rf_excl_direction"; // on|off
    public static final String K_RF_EXCL_INVENTORY = "rf_excl_inventory"; // comma-joined keys at start
    public static final String K_RF_EXCL_STEPS = "rf_excl_steps"; // comma-joined remaining step ids
    public static final String K_RF_EXCL_INDEX = "rf_excl_index";
    public static final String K_RF_EXCL_PENDING_STEP = "rf_excl_pending_step";
    public static final String K_RF_EXCL_PENDING_KEY = "rf_excl_pending_key";
    public static final String K_RF_EXCL_PENDING_GT_AT = "rf_excl_pending_gt_at";
    public static final String K_RF_EXCL_PENDING_AT = "rf_excl_pending_at";
    public static final String K_RF_EXCL_PENDING_CYCLES = "rf_excl_pending_cycles";
    public static final String K_RF_EXCL_PENDING_COUNTED_GT_AT = "rf_excl_pending_counted_gt_at";
    public static final String K_RF_EXCL_STARTED_AT = "rf_excl_started_at";
    public static final String K_RF_EXCL_UPDATED_AT = "rf_excl_updated_at";
    public static final String K_RF_EXCL_OUTCOME = "rf_excl_outcome";
    public static final String K_RF_EXCL_FINAL = "rf_excl_final"; // comma-joined final exclusive keys
    public static final String K_RF_EXCL_HISTORY = "rf_excl_history"; // capped JSON array string
    // Actuation plan format version: v2 plans carry switch_off
    // exclusivity steps. A stored pre-v2 plan replans once from
    // fresh ground truth instead of stranding a stacked state
    // behind a completed empty plan.
    public static final String K_ACT_PLAN_VERSION = "act_plan_version";

    public static final String K_TORCH_ON = "torch_on";       // last torch state from the CameraManager callback
    public static final String K_TORCH_AT = "torch_at";       // epoch ms of the last torch callback / set
    // v1.27: foreground cache — the accessibility service records
    // the last non-self foreground package on window-state changes,
    // so the native screen_foreground op is an O(1) read instead of
    // a ~45 KB dumpsys over the shell bridge.
    public static final String K_FG_PACKAGE = "fg_package";
    public static final String K_FG_AT = "fg_at";
    // Voice-mode self-activation module (v1.5) — OPTIONAL, OFF by
    // default; Jonathan enables it in-app. While K_VOICE_ENABLED is
    // false the voice_mode Relay verb is refused: the capability
    // does not exist.
    public static final String K_VOICE_ENABLED = "voice_enabled"; // module switch (default false)
    public static final String K_VOICE_ACTIVE = "voice_active";   // persisted toggle: voice session believed on

    // Muse Wear Installer routing (v1.13) — last wear_install_face
    // job's state, mirrored by WearInstallRouter / WearStatusService
    // and carried in the report's wear_install object.
    public static final String K_WEAR_JOB_ID = "wear_job_id";
    public static final String K_WEAR_LABEL = "wear_label";
    public static final String K_WEAR_STAGE = "wear_stage";
    public static final String K_WEAR_DETAIL = "wear_detail";
    public static final String K_WEAR_AT = "wear_at";

    // Self-update (v1.21) — last self_update job's state, mirrored by
    // SelfUpdateRouter and carried in the report's shell_bridge
    // self_update object. Stage "installing" is written BEFORE pm
    // runs because the install kills this process; the snapshot
    // reconciles it to "installed" once the running versionCode no
    // longer equals K_UPDATE_FROM.
    public static final String K_UPDATE_SHA = "update_sha";
    public static final String K_UPDATE_STAGE = "update_stage";
    public static final String K_UPDATE_DETAIL = "update_detail";
    public static final String K_UPDATE_AT = "update_at";
    public static final String K_UPDATE_FROM = "update_from_code";
    public static final String K_UPDATE_REPORT_DUE = "update_report_due"; // v1.51.0: set at the "installing" mirror; the post-update service start owes a prompt report

    // Phone file management (v1.24) — last files_* op's bookkeeping,
    // mirrored by FileRouter and carried in the report's
    // shell_bridge.files object. There is NO enable switch key:
    // the capability gate is the system's All Files Access grant
    // itself (Environment.isExternalStorageManager), Jonathan's
    // one-time act in Settings / the in-app Phone files section.
    public static final String K_FILES_LAST_OP = "files_last_op";
    public static final String K_FILES_LAST_DETAIL = "files_last_detail";
    public static final String K_FILES_LAST_AT = "files_last_at";

    // Push channels (v1.6) — local push replacement, design
    // docs/local-push-replacement-v1.6-design-2026-11-09.md §4.
    // Every channel is Jonathan-controlled: its own Store key, OFF by
    // default except mode reconcile (the bridge's existing core loop).
    // OFF means not registered, not read, not pushed.
    public static final String K_PUSH_NOTIFICATIONS = "push_notifications"; // default false
    public static final String K_PUSH_CALENDAR = "push_calendar";           // default false
    public static final String K_PUSH_CONTACTS = "push_contacts";           // default false
    public static final String K_PUSH_MESSAGES = "push_messages";           // default false
    public static final String K_PUSH_DIALER = "push_dialer";               // default false
    public static final String K_PUSH_CALL_LOG = "push_call_log";           // default false
    public static final String K_PUSH_MODE_RECONCILE = "push_mode_reconcile"; // default true

    // Per-channel bookkeeping: cursor (last id/ts the channel
    // has consumed; advances only on a 2xx push — see PushClient),
    // last successful push time, and last error string.
    public static final String K_PUSH_NOTIFICATIONS_CURSOR = "push_notifications_cursor";
    public static final String K_PUSH_NOTIFICATIONS_LAST_PUSH = "push_notifications_last_push";
    public static final String K_PUSH_NOTIFICATIONS_LAST_ERROR = "push_notifications_last_error";
    public static final String K_PUSH_CALENDAR_CURSOR = "push_calendar_cursor";
    public static final String K_PUSH_CALENDAR_LAST_PUSH = "push_calendar_last_push";
    public static final String K_PUSH_CALENDAR_LAST_ERROR = "push_calendar_last_error";
    public static final String K_PUSH_CONTACTS_CURSOR = "push_contacts_cursor";
    public static final String K_PUSH_CONTACTS_LAST_PUSH = "push_contacts_last_push";
    public static final String K_PUSH_CONTACTS_LAST_ERROR = "push_contacts_last_error";
    public static final String K_PUSH_MESSAGES_CURSOR = "push_messages_cursor";
    public static final String K_PUSH_MESSAGES_LAST_PUSH = "push_messages_last_push";
    public static final String K_PUSH_MESSAGES_LAST_ERROR = "push_messages_last_error";
    public static final String K_PUSH_DIALER_CURSOR = "push_dialer_cursor";
    public static final String K_PUSH_DIALER_LAST_PUSH = "push_dialer_last_push";
    public static final String K_PUSH_DIALER_LAST_ERROR = "push_dialer_last_error";
    public static final String K_PUSH_CALL_LOG_CURSOR = "push_call_log_cursor";
    public static final String K_PUSH_CALL_LOG_LAST_PUSH = "push_call_log_last_push";
    public static final String K_PUSH_CALL_LOG_LAST_ERROR = "push_call_log_last_error";
    public static final String K_PUSH_MODE_RECONCILE_CURSOR = "push_mode_reconcile_cursor";
    public static final String K_PUSH_MODE_RECONCILE_LAST_PUSH = "push_mode_reconcile_last_push";
    public static final String K_PUSH_MODE_RECONCILE_LAST_ERROR = "push_mode_reconcile_last_error";
    // PushClient retry queue: a JSON array string of failed payloads
    // ({source, ts, items}) kept in prefs; see PushClient.
    public static final String K_PUSH_QUEUE = "push_queue";

    // v1.7 observer row cursors — separate from the per-channel
    // timestamp cursors above (MainActivity seeds those to "now" on
    // toggle-ON). Row-id cursors seed themselves to the current max
    // _ID on first observer run (no historical dump).
    public static final String K_PUSH_MESSAGES_SMS_ID = "push_messages_sms_id";
    public static final String K_PUSH_MESSAGES_MMS_ID = "push_messages_mms_id";
    public static final String K_PUSH_CALL_LOG_ID = "push_call_log_id";
    // (v1.12: the Health Connect channel's Store keys were removed
    // with the channel — see PushChannels.)

    // Screen sharing (v1.25) — see docs/v1.25-screen-sharing-design-2026-11-13.md.
    // The module switch is Jonathan's alone (voice-module pattern):
    // while K_SCREEN_ENABLED is false every screen_* verb except
    // screen_status refuses — the capability does not exist. The
    // MediaProjection consent result itself is NEVER persisted (it
    // lives in ScreenState's memory only, per platform rules); these
    // keys are bookkeeping: stream belief, frame counters, last error.
    public static final String K_SCREEN_ENABLED = "screen_enabled";   // module switch (default false)
    public static final String K_SCREEN_STREAMING = "screen_streaming"; // stream believed live
    public static final String K_SCREEN_STARTED_AT = "screen_started_at"; // epoch ms stream started
    public static final String K_SCREEN_FRAMES = "screen_frames";     // cumulative frames uploaded
    public static final String K_SCREEN_LAST_FRAME_AT = "screen_last_frame_at"; // epoch ms
    public static final String K_SCREEN_LAST_W = "screen_last_w";     // last uploaded frame size
    public static final String K_SCREEN_LAST_H = "screen_last_h";
    public static final String K_SCREEN_LAST_ERROR = "screen_last_error";
    public static final String K_SCREEN_LAST_INPUT = "screen_last_input"; // last input summary
    public static final String K_SCREEN_LAST_INPUT_AT = "screen_last_input_at";

    // Camera snapshots (v1.38) — see docs/v1.38-camera-snap-2026-11-29.md.
    // The module switch is Jonathan's alone (screen-module pattern):
    // while K_CAMERA_ENABLED is false every camera_snap refuses typed
    // (camera_module_disabled) — the capability does not exist.
    // camera_status always answers. These keys are bookkeeping only:
    // enable belief, last capture time, last outcome, last image hash.
    public static final String K_CAMERA_ENABLED = "camera_enabled";   // module switch (default false)
    // v1.57.0 Shizuku optional boost tier (ShizukuBoost): heal
    // bookkeeping + last boosted lane evidence. No enable switch:
    // the boost is on exactly when Shizuku is installed+running+
    // granted, off otherwise, with no nag in either state.
    public static final String K_SHIZUKU_HEAL_AT = "shizuku_heal_at";
    public static final String K_SHIZUKU_HEAL_NEXT_AT = "shizuku_heal_next_at";
    public static final String K_SHIZUKU_HEAL_ATTEMPTS = "shizuku_heal_attempts";
    public static final String K_SHIZUKU_HEAL_RESULT = "shizuku_heal_result";
    public static final String K_SHIZUKU_LAST_LANE = "shizuku_last_lane";
    public static final String K_SHIZUKU_LAST_VERB = "shizuku_last_verb";
    public static final String K_SHIZUKU_LAST_AT = "shizuku_last_at";
    // v1.57.2: binder-pending detection and bounded self-restart state.
    public static final String K_SHIZUKU_WAS_GRANTED = "shizuku_was_granted";
    public static final String K_SHIZUKU_GRANTED_AT = "shizuku_granted_at";
    public static final String K_SHIZUKU_BINDER_PENDING_SINCE = "shizuku_binder_pending_since";
    public static final String K_SHIZUKU_BINDER_PENDING_TICKS = "shizuku_binder_pending_ticks";
    public static final String K_SHIZUKU_SERVER_PID = "shizuku_server_pid";
    public static final String K_SHIZUKU_SELF_RESTART_AT = "shizuku_self_restart_at";
    public static final String K_SHIZUKU_SELF_RESTART_COUNT = "shizuku_self_restart_count";
    public static final String K_SHIZUKU_SELF_RESTART_PID = "shizuku_self_restart_pid";
    public static final String K_SHIZUKU_SELF_RESTART_NEXT_AT = "shizuku_self_restart_next_at";
    public static final String K_CAMERA_LAST_SNAP_AT = "camera_last_snap_at"; // epoch ms of last successful capture
    public static final String K_CAMERA_LAST_STATUS = "camera_last_status";   // last outcome (short string)
    public static final String K_CAMERA_LAST_SHA = "camera_last_sha";         // sha256 of the last captured JPEG

    // Duo companion (v1.26) — DuoRitual bookkeeping, carried in the
    // report's duo object (state only). K_DUO_RITUAL_ENABLED is the
    // ritual master switch — Jonathan's alone (voice-module
    // pattern): default OFF, and while it is off the ritual does
    // not exist; the Duo profile still reports and serves commands.
    public static final String K_DUO_RITUAL_ENABLED = "duo_ritual_enabled"; // default false
    public static final String K_DUO_LAST_FIRE_AT = "duo_last_fire_at";     // epoch ms of last dispatched fire
    public static final String K_DUO_LAST_AT = "duo_last_at";               // epoch ms of last ritual evaluation
    public static final String K_DUO_LAST_RESULT = "duo_last_result";       // last evaluation outcome (short string)
    public static final String K_DUO_FIRES = "duo_fires";                   // cumulative dispatched fires
    public static final String K_DUO_POSTURE_SOURCE = "duo_posture_source"; // hinge|geometry|none
    public static final String K_DUO_PANELS_PROP = "duo_panels_prop";       // on|off|unknown (last read-back)
    // Duo debug mode (v1.29) — while effectively ON, the ritual
    // evaluates but suppresses the voice fire (outcome
    // "debug_suppressed"). Set via the duo_debug_on bridge template
    // or the MainActivity Duo toggle. Auto-expires 60 minutes after
    // K_DUO_DEBUG_SET_AT and is cleared at BridgeService start, so
    // it can never survive a boot or strand the greeting off.
    public static final String K_DUO_DEBUG = "duo_debug";                   // debug flag (default false)
    public static final String K_DUO_DEBUG_SET_AT = "duo_debug_set_at";     // epoch ms the flag was set (TTL authority)
    public static final String K_DUO_DEBUG_SUPPRESSIONS = "duo_debug_suppressions"; // cumulative suppressed evaluations
    // v1.31.0: the Duo feature set was extracted to the Muse Duo
    // Companion plugin. The K_DUO_* keys above are now LEGACY: read
    // once by DuoRouter to build the one-time migration payload,
    // never written again. The keys below are the host's own
    // plugin bookkeeping (migration done flag + the report's
    // cached plugin snapshot).
    public static final String K_DUO_MIGRATED = "duo_state_migrated";       // host->plugin handover done
    public static final String K_DUO_SNAPSHOT_CACHE = "duo_snapshot_cache"; // last good plugin duo JSON
    public static final String K_DUO_SNAPSHOT_AT = "duo_snapshot_at";       // epoch ms of that snapshot

    // Voicemail module (v1.30.0), the Muse Voicemail fold-in.
    // OPTIONAL, OFF by default, VoiceModeModule pattern: while
    // K_VM_ENABLED is false the capability does not exist.
    public static final String K_VM_ENABLED = "vm_enabled";
    public static final String K_VM_LAST_EXPORT_AT = "vm_last_export_at";
    public static final String K_VM_LAST_ROWS = "vm_last_rows";
    public static final String K_VM_LAST_STATUS = "vm_last_status";
    public static final String K_VM_LAST_MAX_ID = "vm_last_max_id";
    // v1.30.1 component gating (DEC-0017 condition 1): the OS-level
    // state of the dialer qualification components, reconciled with
    // K_VM_ENABLED. components_enabled is true only when every
    // qualification component is enabled at the PackageManager level.
    public static final String K_VM_COMPONENTS_ENABLED = "vm_components_enabled";
    public static final String K_VM_COMPONENTS_AT = "vm_components_at"; // epoch ms of last reconcile

    // Tailscale guardian (v1.3.1 detection; v1.3.2 reviver)
    public static final String K_TS_DOWN_SINCE = "ts_down_since";   // epoch ms tailnet first seen down (0 = up)
    public static final String K_TS_LAST_LAUNCH = "ts_last_launch"; // epoch ms of last revive launch attempt
    public static final String K_TS_LAUNCH_COUNT = "ts_launch_count"; // revive attempts in the current episode
    public static final String K_TS_DOWN_COUNT = "ts_down_count";   // cumulative down episodes observed
    public static final String K_TS_LAST_RECOVERED = "ts_last_recovered"; // epoch ms of last recovery
    public static final String K_TS_NOTIFIED = "ts_notified";       // escalation notification posted this episode

    private Store() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String get(Context ctx, String key, String def) {
        return prefs(ctx).getString(key, def);
    }

    public static long getLong(Context ctx, String key, long def) {
        return prefs(ctx).getLong(key, def);
    }

    public static boolean getBool(Context ctx, String key, boolean def) {
        return prefs(ctx).getBoolean(key, def);
    }

    public static void put(Context ctx, String key, String value) {
        prefs(ctx).edit().putString(key, value).apply();
    }

    public static void put(Context ctx, String key, long value) {
        prefs(ctx).edit().putLong(key, value).apply();
    }

    public static void put(Context ctx, String key, boolean value) {
        prefs(ctx).edit().putBoolean(key, value).apply();
    }

    /** Relay configured = base URL and secret both present. */
    public static boolean relayConfigured(Context ctx) {
        return !get(ctx, K_BASE_URL, "").trim().isEmpty()
                && !get(ctx, K_SECRET, "").trim().isEmpty();
    }

    /**
     * v1.41: this install's 8-hex-char device uid, created with
     * SecureRandom and persisted (commit, so it is durable before
     * any report carries it) on the first call; stable afterwards.
     */
    public static synchronized String deviceUid(Context ctx) {
        String uid = get(ctx, K_DEVICE_UID, "");
        if (uid != null && uid.matches("[0-9a-f]{8}")) return uid;
        byte[] b = new byte[4];
        new java.security.SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder(8);
        for (byte x : b) sb.append(String.format(java.util.Locale.US, "%02x", x & 0xff));
        uid = sb.toString();
        prefs(ctx).edit().putString(K_DEVICE_UID, uid).commit();
        return uid;
    }
}
