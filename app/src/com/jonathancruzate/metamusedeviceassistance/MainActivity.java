package com.jonathancruzate.metamusedeviceassistance;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Setup + status screen. Sections: Phase 0 probe, relay settings
 * (secret entered here, on-device only), ground truth vs desired with
 * the reconciler's verdict and live plan, service controls, and the
 * on-device log tail.
 */
public class MainActivity extends Activity {
    private TextView stateView;
    private TextView adbView;
    private android.widget.CheckBox healCheck;
    private TextView grantView;
    private TextView shellView;
    private android.widget.CheckBox shellCheck;
    private boolean syncingShellCheck;
    private TextView extView;
    private TextView filesView;
    private android.widget.CheckBox voiceCheck;
    private boolean syncingVoiceCheck;
    private TextView screenView;
    private android.widget.CheckBox screenCheck;
    private boolean syncingScreenCheck;
    private TextView cameraView;
    private android.widget.CheckBox cameraCheck;
    private boolean syncingCameraCheck;
    private TextView boostView;
    private android.widget.Button boostButton;
    private TextView vmView;
    private android.widget.CheckBox vmCheck;
    private boolean syncingVmCheck;
    private TextView rfView;
    private LinearLayout pluginsRoot;
    private TextView pushView;
    private android.widget.CheckBox[] pushChecks;
    private boolean syncingPushCheck;
    private EditText pairAddrField;
    private EditText pairCodeField;
    private TextView lcView;
    private TextView probeView;
    private TextView logView;
    private EditText baseUrlField;
    private EditText secretField;

    // Wide layout state (v1.56.4, LayoutPolicy 600dp+): section
    // units extracted from the regrouped root, shown one at a
    // time in the detail card. Null/false on phone width.
    private java.util.List<String> wideUnitNames;
    private java.util.List<java.util.List<View>> wideUnitViews;
    private int[] wideAnchorUnits;
    private LinearLayout wideDetailCol;
    private ScrollView wideDetailScroll;
    private LinearLayout wideListPane;
    private ScrollView wideListScroll;
    private LinearLayout wideRail;
    private LinearLayout[] wideRailItems;
    private LinearLayout wideBurger;
    private View[] wideListRows;
    private boolean railExpanded;
    private int selectedUnit;
    private int lastAnchorUnit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // v1.30.1: first launch after install or upgrade reconciles
        // the voicemail component gate before anything else.
        VoicemailModule.reconcileComponents(this);
        // v1.58.0: cancel any stale legacy takeover/message notifications
        // and delete takeover* channels left by pre-v1.58 builds.
        TakeoverUi.cleanupLegacyPillsOnce(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);


        if (DeviceProfile.isTv(this)) {
            BridgeLog.log(this, "PROFILE", "tv profile detected: " + DeviceProfile.describe(this));
            if (!Store.getBool(this, Store.K_SERVICE_ON, false)) {
                BridgeService.start(this);
            }
        }
        if (DeviceProfile.isDuo(this)) {
            // v1.26: a station device comes up armed on app open,
            // like the Shield (BootReceiver does the same at boot).
            BridgeLog.log(this, "PROFILE", "duo profile detected: " + DeviceProfile.describe(this));
            if (!Store.getBool(this, Store.K_SERVICE_ON, false)) {
                BridgeService.start(this);
            }
        }
        if (!DeviceProfile.isTv(this) && !DeviceProfile.isDuo(this)) {
            // v1.40.1: a phone comes up armed on app open too
            // (Jonathan's order, 2026-12-03: "The app should auto
            // start the bridge"). Before this the phone profile's
            // only start path was the Start bridge tap below, so a
            // phone whose bridge was stopped sat silent until
            // someone opened the app AND tapped. BridgeService.start
            // sets K_SERVICE_ON, so BootReceiver also covers
            // reboots after the first open.
            BridgeLog.log(this, "PROFILE", "phone profile detected: " + DeviceProfile.describe(this)
                    + " - auto-starting bridge on app open");
            if (!Store.getBool(this, Store.K_SERVICE_ON, false)) {
                BridgeService.start(this);
            }
        }

        stateView = new TextView(this);
        stateView.setPadding(0, 0, 0, 0);
        root.addView(stateView);

        root.addView(button("Refresh status", v -> refresh()));

        root.addView(button("Grant notification access", v -> {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            startActivity(i);
        }));

        root.addView(button("Allow unrestricted battery", v -> {
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                Toast.makeText(this, "Open battery settings manually for this app",
                        Toast.LENGTH_LONG).show();
            }
        }));

        LinearLayout svcRow = new LinearLayout(this);
        svcRow.setOrientation(LinearLayout.HORIZONTAL);
        Button startBtn = button("Start bridge", v -> {
            BridgeService.start(this);
            toast("Bridge started");
            refreshSoon();
        });
        Button stopBtn = button("Stop bridge", v -> {
            BridgeService.stop(this);
            toast("Bridge stopped");
            refreshSoon();
        });
        svcRow.addView(startBtn);
        svcRow.addView(stopBtn);
        root.addView(svcRow);

        TextView adbLabel = new TextView(this);
        adbLabel.setText("ADB bridge");
        adbLabel.setTextSize(16);
        root.addView(adbLabel);

        adbView = new TextView(this);
        adbView.setTextIsSelectable(true);
        root.addView(adbView);

        healCheck = new android.widget.CheckBox(this);
        healCheck.setText("Self-heal: re-enable wireless debugging when it turns off "
                + "(needs the one-time WRITE_SECURE_SETTINGS grant)");
        healCheck.setChecked(Store.getBool(this, Store.K_ADB_HEAL_ON, true));
        healCheck.setOnCheckedChangeListener((v, checked) -> {
            Store.put(this, Store.K_ADB_HEAL_ON, checked);
            BridgeLog.log(this, "ADB_HEAL", "self-heal " + (checked ? "ARMED" : "DISARMED") + " from UI");
            refresh();
        });
        root.addView(healCheck);

        // v1.51.3: one-tap self-grant of WRITE_SECURE_SETTINGS.
        // The grant is a development permission the shell uid can
        // hand out via pm grant, and this app already holds a paired
        // loopback shell (the same LoopbackAdb.execute lane
        // SelfUpdateRouter stages installs through) — so a lost
        // grant is fixed here, by Jonathan's tap, instead of a
        // manual adb step from another device. Manual ONLY: no
        // auto-grant on boot or on a timer. Success is never
        // claimed from the command alone: the handler re-checks the
        // permission (AdbBridge.secureSettingsGranted, the same
        // check the report's secure_settings_granted field uses)
        // and only a passing re-check counts.
        grantView = new TextView(this);
        grantView.setTextIsSelectable(true);
        root.addView(grantView);

        root.addView(button("Grant secure settings", v -> grantSecureSettings()));

        root.addView(button("Rediscover ADB endpoint", v -> {
            if (android.os.Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.NEARBY_WIFI_DEVICES)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.NEARBY_WIFI_DEVICES}, 41);
                toast("Grant Nearby Wi-Fi, then tap Rediscover again");
                return;
            }
            AdbBridge.startDiscovery(this);
            toast("Discovering…");
            refreshSoon();
        }));

        TextView shellLabel = new TextView(this);
        shellLabel.setText("Local shell");
        shellLabel.setTextSize(16);
        root.addView(shellLabel);

        TextView shellHint = new TextView(this);
        shellHint.setText("One-time pairing: Settings → Developer options → Wireless "
                + "debugging → Pair device with pairing code. Type the address "
                + "(IP:port) and the 6-digit code it shows below, then tap Pair. "
                + "After pairing, the bridge runs the battery self-test and arms "
                + "itself. Only allowlisted commands from the Relay ever run.");
        root.addView(shellHint);

        shellView = new TextView(this);
        shellView.setTextIsSelectable(true);
        root.addView(shellView);

        pairAddrField = new EditText(this);
        pairAddrField.setHint("Pairing address, e.g. 192.168.1.10:37145");
        pairAddrField.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        String wifi = AdbBridge.wifiIp(this);
        if (!wifi.isEmpty()) pairAddrField.setText(wifi + ":");
        root.addView(pairAddrField);

        pairCodeField = new EditText(this);
        pairCodeField.setHint("6-digit pairing code");
        pairCodeField.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(pairCodeField);

        root.addView(button("Pair local shell", v -> {
            String addr = pairAddrField.getText().toString().trim();
            String code = pairCodeField.getText().toString().trim();
            int colon = addr.lastIndexOf(':');
            if (colon <= 0 || code.isEmpty()) {
                toast("Enter the pairing address (IP:port) and code first");
                return;
            }
            String host = addr.substring(0, colon);
            int port;
            try {
                port = Integer.parseInt(addr.substring(colon + 1));
            } catch (NumberFormatException e) {
                toast("Pairing address must end in :port");
                return;
            }
            toast("Pairing…");
            new Thread(() -> {
                boolean ok = LoopbackAdb.ensureIdentity(this)
                        && LoopbackAdb.pair(this, host, port, code);
                if (ok) {
                    Store.put(this, Store.K_SHELL_PAIRED, true);
                    LoopbackAdb.Result r = ShellBridge.runSelfTest(this);
                    runOnUiThread(() -> {
                        toast(r.ok ? "Paired — self-test passed, shell bridge armed"
                                : "Paired, but self-test failed — see log");
                        refresh();
                    });
                } else {
                    runOnUiThread(() -> {
                        toast("Pairing failed — check the code and try again");
                        refresh();
                    });
                }
            }).start();
        }));

        root.addView(button("Run shell self-test (battery)", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = ShellBridge.runSelfTest(this);
                runOnUiThread(() -> {
                    toast(r.ok ? "Self-test passed" : "Self-test failed — see log");
                    refresh();
                });
            }).start();
            toast("Running self-test…");
        }));

        shellCheck = new android.widget.CheckBox(this);
        shellCheck.setText("Local shell: run allowlisted Relay commands over loopback ADB");
        shellCheck.setChecked(Store.getBool(this, Store.K_SHELL_ON, false));
        shellCheck.setOnCheckedChangeListener((v, checked) -> {
            if (syncingShellCheck) return;
            Store.put(this, Store.K_SHELL_ON, checked);
            BridgeLog.log(this, "SHELL", "executor " + (checked ? "ARMED" : "DISARMED") + " from UI");
            refresh();
        });
        root.addView(shellCheck);

        TextView filesLabel = new TextView(this);
        filesLabel.setText("Phone files");
        filesLabel.setTextSize(16);
        root.addView(filesLabel);

        TextView filesHint = new TextView(this);
        filesHint.setText("Lets Muse inventory and organize this phone's "
                + "public folders (Download, Documents, DCIM, Pictures, "
                + "Movies, Music): list, hash, move between folders, "
                + "file loose downloads by type, and trash — trash is a "
                + "MOVE to .muse-trash, never a permanent delete. The "
                + "one-time switch is Android's all files access grant "
                + "below; without it every file command refuses.");
        root.addView(filesHint);

        filesView = new TextView(this);
        filesView.setTextIsSelectable(true);
        root.addView(filesView);

        root.addView(button("Grant all files access", v -> {
            try {
                Intent i = new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(
                            Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception e2) {
                    toast("Could not open all files access settings");
                }
            }
        }));

        root.addView(button("Inventory Downloads now", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = FileRouter.execute(this, "files_list",
                        new String[]{"download", "0"});
                runOnUiThread(() -> {
                    if (r.ok) {
                        String first = r.stdoutTail == null ? ""
                                : r.stdoutTail.split("\n")[0];
                        toast("Downloads: " + first);
                    } else {
                        toast("Inventory refused: " + r.error);
                    }
                    refresh();
                });
            }).start();
            toast("Reading Downloads…");
        }));

        TextView extLabel = new TextView(this);
        extLabel.setText("Device controls");
        extLabel.setTextSize(16);
        root.addView(extLabel);

        TextView extHint = new TextView(this);
        extHint.setText("Relay commands can now also launch apps, open "
                + "navigation, control media + volume, set Do Not Disturb, "
                + "read the foreground app, and switch the flashlight — "
                + "all through the same allowlist, nothing free-form.");
        root.addView(extHint);

        extView = new TextView(this);
        extView.setTextIsSelectable(true);
        root.addView(extView);

        root.addView(button("Flashlight ON (test)", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = NativeCommands.execute(this, "torch_on");
                runOnUiThread(() -> {
                    toast(r.ok ? "Flashlight on" : "Flashlight failed: " + r.error);
                    refresh();
                });
            }).start();
        }));

        root.addView(button("Flashlight OFF (test)", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = NativeCommands.execute(this, "torch_off");
                runOnUiThread(() -> {
                    toast(r.ok ? "Flashlight off" : "Flashlight failed: " + r.error);
                    refresh();
                });
            }).start();
        }));

        TextView voiceHint = new TextView(this);
        voiceHint.setText("\nVoice mode self-activation (optional, OFF by default): "
                + "lets Muse start/stop Muse voice mode from chat, using the same "
                + "accessibility tap as the Voice Mode Shortcut app. Two steps, both "
                + "yours: (1) check the box below, (2) enable this app's accessibility "
                + "service. While either is off, the voice command is refused — the "
                + "capability does not exist.");
        root.addView(voiceHint);

        voiceCheck = new android.widget.CheckBox(this);
        voiceCheck.setText("Voice module: allow Muse voice-mode start/stop from chat");
        voiceCheck.setChecked(Store.getBool(this, Store.K_VOICE_ENABLED, false));
        voiceCheck.setOnCheckedChangeListener((v, checked) -> {
            if (syncingVoiceCheck) return;
            Store.put(this, Store.K_VOICE_ENABLED, checked);
            BridgeLog.log(this, "VOICE", "module " + (checked ? "ENABLED" : "DISABLED") + " from UI");
            refresh();
        });
        root.addView(voiceCheck);

        root.addView(button("Open accessibility settings", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception e) {
                toast("Could not open accessibility settings");
            }
        }));

        root.addView(button("Test voice toggle", v -> {
            LoopbackAdb.Result r = VoiceModeModule.execute(this, "voice_toggle");
            toast(r.ok ? r.stdoutTail : "Voice toggle refused: " + r.error);
            refresh();
        }));

        TextView screenLabel = new TextView(this);
        screenLabel.setText("Screen sharing");
        screenLabel.setTextSize(16);
        root.addView(screenLabel);

        TextView screenHint = new TextView(this);
        screenHint.setText("Lets Muse see this phone's screen and take it over "
                + "from chat: single screenshots, a live stream (about 4 frames/sec "
                + "to the relay), taps, swipes, keys, and typing — all through the "
                + "accessibility service. Optional and OFF by default. Two gates, "
                + "both yours: (1) check the box below, (2) the accessibility "
                + "service above must be running. Each streaming session ALSO needs "
                + "your tap on Android's system consent dialog — no app can skip "
                + "that. A session auto-stops after 10 minutes and shows a "
                + "persistent notification with a Stop button while it runs. While "
                + "the box is unchecked, every screen command is refused — the "
                + "capability does not exist. On TV this section is inert.");
        root.addView(screenHint);

        screenCheck = new android.widget.CheckBox(this);
        screenCheck.setText("Screen sharing module: allow Muse to see and control this screen");
        screenCheck.setChecked(Store.getBool(this, Store.K_SCREEN_ENABLED, false));
        if (DeviceProfile.isTv(this)) screenCheck.setEnabled(false);
        screenCheck.setOnCheckedChangeListener((v, checked) -> {
            if (syncingScreenCheck) return;
            Store.put(this, Store.K_SCREEN_ENABLED, checked);
            BridgeLog.log(this, "SCREEN", "module " + (checked ? "ENABLED" : "DISABLED") + " from UI");
            refresh();
        });
        root.addView(screenCheck);

        screenView = new TextView(this);
        screenView.setTextIsSelectable(true);
        root.addView(screenView);

        root.addView(button("Start screen sharing", v -> {
            if (!Store.getBool(this, Store.K_SCREEN_ENABLED, false)) {
                toast("Screen sharing module is off — check the box first");
                return;
            }
            ScreenConsentActivity.start(this);
        }));

        root.addView(button("Stop screen sharing", v -> {
            LoopbackAdb.Result r = ScreenRouter.execute(this, "screen_stop",
                    new String[0], null);
            toast(r.ok ? "Screen sharing stopped" : "Stop: " + r.error);
            refresh();
        }));

        root.addView(button("Take screenshot (test)", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = ScreenRouter.execute(this, "screen_shot",
                        new String[0], null);
                runOnUiThread(() -> {
                    toast(r.ok ? r.stdoutTail : "Screenshot refused: " + r.error);
                    refresh();
                });
            }).start();
        }));

        TextView cameraLabel = new TextView(this);
        cameraLabel.setText("Camera");
        cameraLabel.setTextSize(16);
        root.addView(cameraLabel);

        TextView cameraHint = new TextView(this);
        cameraHint.setText("Lets Muse take ONE still photo per explicit "
                + "command from chat (rear camera by default, or front), "
                + "uploaded to the relay so Muse can see it — built so a "
                + "voice-mode call can have eyes. Optional and OFF by "
                + "default. Two gates, both yours: (1) check the box below, "
                + "(2) grant the Camera permission when Android asks "
                + "(checking the box asks). There is NO streaming and NO "
                + "background capture: one command, one photo, with the "
                + "system's normal camera-in-use indicator. While the box "
                + "is unchecked, every snapshot command is refused — the "
                + "capability does not exist. Phone only; inert on TV/Duo.");
        root.addView(cameraHint);

        cameraCheck = new android.widget.CheckBox(this);
        cameraCheck.setText("Camera module: allow Muse to take a snapshot photo on command");
        cameraCheck.setChecked(Store.getBool(this, Store.K_CAMERA_ENABLED, false));
        if (DeviceProfile.isTv(this) || DeviceProfile.isDuo(this)) cameraCheck.setEnabled(false);
        cameraCheck.setOnCheckedChangeListener((v, checked) -> {
            if (syncingCameraCheck) return;
            Store.put(this, Store.K_CAMERA_ENABLED, checked);
            BridgeLog.log(this, "CAMERA", "module " + (checked ? "ENABLED" : "DISABLED") + " from UI");
            if (checked && !CameraRouter.permissionGranted(this)) {
                requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 76);
            }
            refresh();
        });
        root.addView(cameraCheck);

        cameraView = new TextView(this);
        cameraView.setTextIsSelectable(true);
        root.addView(cameraView);

        root.addView(button("Take snapshot (test)", v -> {
            if (!Store.getBool(this, Store.K_CAMERA_ENABLED, false)) {
                toast("Camera module is off — check the box first");
                return;
            }
            new Thread(() -> {
                LoopbackAdb.Result r = CameraRouter.execute(this, "camera_snap", "rear");
                runOnUiThread(() -> {
                    toast(r.ok ? r.stdoutTail : "Snapshot refused: " + r.error);
                    refresh();
                });
            }).start();
        }));

        // ---- Shizuku boost section (v1.57.0): OPTIONAL tier 2.
        // Quiet when Shizuku is absent (one status line, no nag);
        // one-tap grant REQUEST when installed+running+ungranted.
        // The grant itself is Jonathan's tap inside Shizuku.
        TextView boostLabel = new TextView(this);
        boostLabel.setText("Shizuku boost (optional)");
        boostLabel.setTextSize(16);
        root.addView(boostLabel);

        TextView boostHint = new TextView(this);
        boostHint.setText("Optional setup step: if Shizuku is installed "
                + "and you grant this app access inside Shizuku, screen "
                + "taps/swipes/keys use shell-identity injection instead "
                + "of accessibility gestures, Muse can force-stop the "
                + "plugin apps, and this app restarts Shizuku after a "
                + "reboot. Without Shizuku everything works exactly as "
                + "before — nothing here is required.");
        root.addView(boostHint);

        boostView = new TextView(this);
        boostView.setTextIsSelectable(true);
        root.addView(boostView);

        boostButton = button("Request Shizuku access", v -> {
            String err = ShizukuBoost.requestPermission(this);
            toast(err == null
                    ? "Approve the request inside Shizuku"
                    : "Shizuku: " + err);
            refreshSoon();
        });
        root.addView(boostButton);

        TextView vmLabel = new TextView(this);
        vmLabel.setText("Voicemail");
        vmLabel.setTextSize(16);
        root.addView(vmLabel);

        TextView vmHint = new TextView(this);
        vmHint.setText("Reads the carrier visual voicemail provider by briefly "
                + "borrowing the default dialer role, exporting to "
                + "Download/MuseVoicemailExport.txt, and handing the role "
                + "straight back to Samsung. Optional and OFF by default. "
                + "While the box is unchecked, the export writes "
                + "MODULE_DISABLED and the voicemail command is refused: "
                + "the capability does not exist. Since v1.30.1 the dialer "
                + "qualification components are also disabled at the OS "
                + "level while the module is off. This app never stays "
                + "the default dialer.");
        root.addView(vmHint);

        vmCheck = new android.widget.CheckBox(this);
        vmCheck.setText("Voicemail module: allow Muse voicemail borrow-and-export");
        vmCheck.setChecked(Store.getBool(this, Store.K_VM_ENABLED, false));
        vmCheck.setOnCheckedChangeListener((v, checked) -> {
            if (syncingVmCheck) return;
            Store.put(this, Store.K_VM_ENABLED, checked);
            VoicemailModule.reconcileComponents(this);
            BridgeLog.log(this, "VOICEMAIL", "module " + (checked ? "ENABLED" : "DISABLED") + " from UI");
            refresh();
        });
        root.addView(vmCheck);

        vmView = new TextView(this);
        vmView.setTextIsSelectable(true);
        root.addView(vmView);

        root.addView(button("Test voicemail export", v -> {
            new Thread(() -> {
                LoopbackAdb.Result r = VoicemailModule.execute(this, "voicemail_export");
                runOnUiThread(() -> {
                    toast(r.ok ? r.stdoutTail : "Voicemail export refused: " + r.error);
                    refresh();
                });
            }).start();
        }));

        // ---- Routine firing section (v1.35): link one Samsung
        // routine per registry key. Linking is Jonathan's tap on
        // Samsung's own CREATE_SHORTCUT picker; the minted shortcut
        // intent is stored on-device and replayed ONLY by an
        // explicit routine_fire relay command (RoutineFirer).
        // There is deliberately NO test-fire button and NO arm
        // switch here: the v1.23 removal happened because the old
        // Routine firing section (v1.35 links; v1.40 live reconciler). Phone only.
        if (!DeviceProfile.isTv(this) && !DeviceProfile.isDuo(this)) {
            TextView rfLabel = new TextView(this);
            rfLabel.setText("Routine firing");
            rfLabel.setTextSize(16);
            root.addView(rfLabel);

            TextView rfHint = new TextView(this);
            rfHint.setText("Tap Link for a key, then pick the Samsung routine that "
                    + "key should fire. The app stores Samsung's own shortcut "
                    + "for it and replays it when Muse sends an explicit "
                    + "routine_fire command. Since v1.40 the four house modes "
                    + "(home, sleep, morning, away) also fire from the bridge's "
                    + "own reconciler: on drift it runs the plan one verified "
                    + "step per cycle, and this app is the phone's only mode "
                    + "writer. Every other key fires only by explicit command.");
            root.addView(rfHint);

            rfView = new TextView(this);
            rfView.setTextIsSelectable(true);
            root.addView(rfView);

            for (int i = 0; i < RoutineFirer.KEYS.length; i++) {
                final String key = RoutineFirer.KEYS[i];
                final int req = 80 + i;
                root.addView(button("Link routine: " + RoutineFirer.label(key)
                        + " (" + key + ")", v -> startRoutineLink(key, req)));
            }
        }

        // ---- Plugins section (v1.31.0): every registered
        // plugin, managed from inside this app (Jonathan's
        // standing plugin rule, 2026-11-22: plugins are
        // drawer-hidden and host-managed, Galaxy Wearable style).
        // Replaces the v1.26 Duo section: the Duo feature set
        // lives in the Muse Duo Companion plugin now, and this
        // section is its host-side surface (state, Open,
        // Uninstall) alongside the Galaxy Buds plugin.
        TextView pluginsLabel = VdsUi.text(this, "Plugins", 20, 600,
                VdsUi.textPrimary(this));
        pluginsLabel.setPadding(0, (int) VdsUi.dp(this, 16), 0, 0);
        root.addView(pluginsLabel);
        pluginsRoot = new LinearLayout(this);
        pluginsRoot.setOrientation(LinearLayout.VERTICAL);
        root.addView(pluginsRoot);
        renderPlugins();

        TextView pushLabel = new TextView(this);
        pushLabel.setText("Push channels");
        pushLabel.setTextSize(16);
        root.addView(pushLabel);

        TextView pushHint = new TextView(this);
        pushHint.setText("Each channel, when ON, pushes changes from this "
                + "device to Muse as they happen — no pulling. OFF means "
                + "not registered, not read, not pushed. All default OFF "
                + "except Mode reconcile (the bridge's existing loop). "
                + "Live since v1.7: Notifications, Calendar, Contacts, "
                + "Messages, Phone dialer, and Call log. "
                + "(The Health Connect channel was removed in v1.12 — "
                + "health data flows through the Health Connect "
                + "connector — and the Low Battery channel in v1.33: "
                + "battery decisions belong to the battery guardian.) "
                + "On TV every channel is gated off.");
        root.addView(pushHint);

        pushView = new TextView(this);
        pushView.setTextIsSelectable(true);
        root.addView(pushView);

        pushChecks = new android.widget.CheckBox[PushChannels.ALL.length];
        for (int i = 0; i < PushChannels.ALL.length; i++) {
            final PushChannels.Channel ch = PushChannels.ALL[i];
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(ch.label);
            cb.setChecked(Store.getBool(this, ch.toggleKey, ch.defaultOn));
            if (DeviceProfile.isTv(this)) cb.setEnabled(false);
            if (DeviceProfile.isDuo(this)) cb.setEnabled(false);
            cb.setOnCheckedChangeListener((v, checked) -> {
                if (syncingPushCheck) return;
                onPushToggled(ch, checked);
            });
            pushChecks[i] = cb;
            root.addView(cb);
        }

        TextView lcLabel = new TextView(this);
        lcLabel.setText("Launcher Pack");
        lcLabel.setTextSize(16);
        root.addView(lcLabel);

        TextView lcHint = new TextView(this);
        lcHint.setText("The Muse Launcher Pack widgets can run the same "
                + "allowlisted commands as the Relay channel, locally: "
                + "opening the pairing window below mints a one-time token "
                + "the pack claims (its app signature is verified first). "
                + "Revoke here or in the pack's setup at any time.");
        root.addView(lcHint);

        lcView = new TextView(this);
        lcView.setText(LocalChannel.statusText(this));
        root.addView(lcView);

        root.addView(button("Open pairing window (5 min)", v -> {
            LocalChannel.openPairingWindow(this);
            lcView.setText(LocalChannel.statusText(this));
        }));

        root.addView(button("Revoke Launcher Pack pairing", v -> {
            LocalChannel.revokePairing(this);
            lcView.setText(LocalChannel.statusText(this));
        }));

        TextView settingsLabel = new TextView(this);
        settingsLabel.setText("Relay");
        settingsLabel.setTextSize(16);
        root.addView(settingsLabel);

        baseUrlField = new EditText(this);
        baseUrlField.setHint("Server base URL, e.g. http://100.85.53.70:8123 (the Muse VM endpoint)");
        baseUrlField.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        // v1.39: no default/prefill — the retired mode-sync URL is
        // gone. A fresh install shows an empty field; an existing
        // install keeps its stored base (the pref value wins).
        baseUrlField.setText(Store.get(this, Store.K_BASE_URL, ""));
        root.addView(baseUrlField);

        secretField = new EditText(this);
        secretField.setHint("Mode-state secret (entered on device, never in the APK)");
        secretField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secretField.setText(Store.get(this, Store.K_SECRET, ""));
        root.addView(secretField);

        root.addView(button("Save relay settings", v -> {
            Store.put(this, Store.K_BASE_URL, baseUrlField.getText().toString().trim());
            Store.put(this, Store.K_SECRET, secretField.getText().toString().trim());
            BridgeLog.log(this, "SETUP", "relay settings saved (configured="
                    + Store.relayConfigured(this) + ")");
            toast("Saved");
            refresh();
        }));

        root.addView(button("Sync now (fetch desired + report)", v -> {
            new Thread(() -> {
                RelayClient.fetchDesired(this);
                Reconciler.evaluate(this);
                RelayClient.postReport(this, "manual");
                refreshSoon();
            }).start();
            toast("Syncing…");
        }));

        TextView probeLabel = new TextView(this);
        probeLabel.setText("Probe");
        probeLabel.setTextSize(16);
        root.addView(probeLabel);

        root.addView(button("Run Phase 0 probe", v -> {
            new Thread(() -> {
                String result = Probe.run(this);
                runOnUiThread(() -> {
                    probeView.setText(result);
                });
            }).start();
        }));

        probeView = new TextView(this);
        probeView.setTextIsSelectable(true);
        root.addView(probeView);

        TextView logLabel = new TextView(this);
        logLabel.setText("Log");
        logLabel.setTextSize(16);
        root.addView(logLabel);

        logView = new TextView(this);
        logView.setTextSize(11);
        logView.setTextIsSelectable(true);
        root.addView(logView);

        // Suite design system: group sections into cards under muted
        // headers, restyle the whole tree, floating pill nav.
        java.util.Map<String, View> sectionHeaders = regroupSections(root);
        VdsUi.applyTree(this, root);
        root.setBackgroundColor(VdsUi.bg(this));
        if (LayoutPolicy.isWide(
                getResources().getConfiguration().screenWidthDp)) {
            // Wide/foldable form (suite spec): icon rail left,
            // list pane carrying the header row, selected
            // section as the detail rounded card. No floating
            // pill nav; the rail carries the same destinations.
            setContentView(buildWideRoot(root, pad));
        } else {
            // Header row (suite spec, Samsung form): title left,
            // real action icons right on the same line, scrolls
            // with content. Inserted after applyTree so the 22sp
            // title is not restyled.
            root.addView(buildHeader(), 0);
            root.setPadding(pad, pad, pad, (int) VdsUi.dp(this, 132));
            ScrollView scroll = new ScrollView(this);
            scroll.setBackgroundColor(VdsUi.bg(this));
            scroll.addView(root);
            android.widget.FrameLayout frame =
                    new android.widget.FrameLayout(this);
            frame.addView(scroll);
            frame.addView(buildPillNav(scroll, sectionHeaders));
            applySystemBarInsets(frame);
            setContentView(frame);
        }
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /**
     * Push-channel toggle handler (v1.6, design §4) — follows the
     * voiceCheck/shellCheck pattern: Store.put, a BridgeLog line, and a
     * refresh. Turning a channel ON also jumps its cursor to now (no
     * historical dump without asking) and starts its permission flow:
     * Notifications is already granted (status only); Calendar /
     * Contacts / Messages / Dialer / Call Log request their runtime
     * permission here (their observers are v1.7 — toggle + Store + log
     * + permission is the whole v1.6 surface for them).
     */
    private void onPushToggled(PushChannels.Channel ch, boolean checked) {
        if (DeviceProfile.isTv(this)) {
            toast("Push channels are gated off on TV");
            refresh();
            return;
        }
        if (DeviceProfile.isDuo(this)) {
            toast("Push channels are gated off on the Duo profile");
            refresh();
            return;
        }
        Store.put(this, ch.toggleKey, checked);
        BridgeLog.log(this, "PUSH", "channel " + ch.id + " "
                + (checked ? "ON" : "OFF") + " from UI");
        if (checked) {
            Store.put(this, ch.cursorKey, System.currentTimeMillis());
            switch (ch.id) {
                case "notifications": {
                    String listeners = Settings.Secure.getString(getContentResolver(),
                            "enabled_notification_listeners");
                    boolean granted = listeners != null
                            && listeners.contains(getPackageName());
                    toast(granted
                            ? "Notifications: notification access already granted"
                            : "Notifications: grant notification access (button above)");
                    BridgeLog.log(this, "PUSH", "notifications access "
                            + (granted ? "already granted" : "NOT granted"));
                    break;
                }
                case "calendar":
                    requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 71);
                    break;
                case "contacts":
                    requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, 72);
                    break;
                case "messages":
                    requestPermissions(new String[]{
                            android.Manifest.permission.READ_SMS,
                            android.Manifest.permission.RECEIVE_SMS}, 73);
                    break;
                case "dialer":
                    requestPermissions(new String[]{android.Manifest.permission.READ_PHONE_STATE}, 74);
                    break;
                case "call_log":
                    requestPermissions(new String[]{android.Manifest.permission.READ_CALL_LOG}, 75);
                    break;
                default:
                    // battery + mode_reconcile need no permission.
                    break;
            }
        }
        refresh();
    }

    // ---- v1.35 routine link flow (recovered from the pre-v1.23
    // Phase 2 UI; request codes 80..95, one per registry key) ----
    private void startRoutineLink(String key, int requestCode) {
        if (!RoutineFirer.linkFlowAvailable(this)) {
            BridgeLog.log(this, "LINK", "CREATE_SHORTCUT picker NOT resolvable on this "
                    + "build: link flow unavailable for " + key);
            toast("Samsung's shortcut picker isn't available on this build: see log");
            return;
        }
        try {
            startActivityForResult(RoutineFirer.buildLinkIntent(), requestCode);
        } catch (Exception e) {
            BridgeLog.log(this, "LINK", "startActivityForResult failed for " + key
                    + ": " + e.getClass().getSimpleName() + " " + e.getMessage());
            toast("Could not open the routine picker: see log");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        int idx = requestCode - 80;
        if (idx < 0 || idx >= RoutineFirer.KEYS.length) return;
        String key = RoutineFirer.KEYS[idx];
        if (resultCode != RESULT_OK || data == null) {
            BridgeLog.log(this, "LINK", "link cancelled for " + key);
            refresh();
            return;
        }
        Intent shortcut = null;
        try {
            shortcut = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
        } catch (Exception ignored) {}
        String name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
        if (shortcut == null) {
            BridgeLog.log(this, "LINK", "picker returned NO shortcut intent for " + key
                    + ": the CREATE_SHORTCUT contract is not honored on this build");
            toast("Picker returned no shortcut: see log");
            refresh();
            return;
        }
        Store.put(this, RoutineFirer.linkKey(key),
                shortcut.toUri(Intent.URI_INTENT_SCHEME));
        if (name != null) Store.put(this, RoutineFirer.linkNameKey(key), name);
        BridgeLog.log(this, "LINK", "linked " + key + " -> " + name);
        toast("Linked " + key + (name != null ? ": " + name : ""));
        refresh();
    }

    /**
     * v1.51.3 "Grant secure settings" tap handler. Runs
     * `pm grant <our package> android.permission.WRITE_SECURE_SETTINGS`
     * through the paired loopback shell — the exact mechanism
     * SelfUpdateRouter uses to stage installs (LoopbackAdb.execute),
     * not a second shell path and not a shell_bridge command, so no
     * allowlist entry is involved. Every outcome is BridgeLogged
     * under ADB_GRANT and shown in grantView; success requires the
     * post-command re-check (AdbBridge.secureSettingsGranted) to
     * pass, never just a clean command stream.
     */
    private void grantSecureSettings() {
        if (AdbBridge.secureSettingsGranted(this)) {
            BridgeLog.log(this, "ADB_GRANT", "tap ignored: WRITE_SECURE_SETTINGS already granted");
            toast("Secure settings already granted");
            refresh();
            return;
        }
        if (!Store.getBool(this, Store.K_SHELL_PAIRED, false)) {
            // Not paired: say so plainly and leave the pairing flow
            // below exactly as reachable as it is today.
            BridgeLog.log(this, "ADB_GRANT", "tap refused: loopback shell not paired yet");
            grantView.setText(grantStatusText(
                    "Loopback shell is not paired yet — pair it in the "
                    + "\"Local shell bridge\" section below first, then tap Grant again."));
            toast("Pair the local shell first (section below)");
            return;
        }
        grantView.setText(grantStatusText("Granting via the loopback shell…"));
        toast("Granting secure settings…");
        new Thread(() -> {
            String outcome;
            try {
                LoopbackAdb.Result r = LoopbackAdb.execute(this, new String[]{
                        "pm", "grant", getPackageName(),
                        "android.permission.WRITE_SECURE_SETTINGS"});
                if (!r.ok && "adb_unavailable".equals(r.error)) {
                    outcome = "loopback-unavailable: " + r.stdoutTail;
                    BridgeLog.log(this, "ADB_GRANT", "loopback unavailable: " + r.stdoutTail);
                } else if (AdbBridge.secureSettingsGranted(this)) {
                    // The re-check is the only success criterion.
                    outcome = "granted";
                    BridgeLog.log(this, "ADB_GRANT", "WRITE_SECURE_SETTINGS granted via loopback "
                            + "pm grant and VERIFIED by re-check (cmd ok=" + r.ok + ")");
                } else {
                    outcome = "not-granted";
                    BridgeLog.log(this, "ADB_GRANT", "pm grant ran (ok=" + r.ok
                            + ") but re-check still NOT granted; pm output: "
                            + (r.stdoutTail == null ? "" : r.stdoutTail.trim())
                            + (r.error != null ? " error=" + r.error : ""));
                }
            } catch (Exception e) {
                outcome = "error";
                BridgeLog.log(this, "ADB_GRANT", "grant attempt errored: "
                        + e.getClass().getSimpleName() + " " + e.getMessage());
            }
            final String o = outcome;
            runOnUiThread(() -> {
                switch (o) {
                    case "granted":
                        toast("Secure settings granted and verified");
                        break;
                    case "not-granted":
                        toast("Grant command ran but the permission did not take — see log");
                        break;
                    case "error":
                        toast("Grant attempt errored — see log");
                        break;
                    default:
                        if (o.startsWith("loopback-unavailable")) {
                            toast("Loopback ADB unavailable — reconnect or re-pair the local shell");
                        } else {
                            toast("Grant failed — see log");
                        }
                        break;
                }
                refresh();
            });
        }).start();
    }

    /** Grant status line under the button: live state from the same
     *  check the report uses, plus an optional outcome note. */
    private String grantStatusText(String note) {
        String s = "WRITE_SECURE_SETTINGS: "
                + (AdbBridge.secureSettingsGranted(this)
                        ? "GRANTED — ADB self-heal can re-enable wireless debugging."
                        : "not granted — self-heal cannot re-enable wireless debugging. "
                        + "Tap \"Grant secure settings\" to fix it through the paired loopback shell.");
        return note == null || note.isEmpty() ? s : s + "\n" + note;
    }


    /**
     * Suite layout pass: the flat child sequence built above becomes
     * muted section headers over 20dp cards (flat rows inside). The
     * first group is Status; the Plugins group keeps its own cards
     * unwrapped. Listeners and view state are preserved by re-adding
     * the same view instances.
     */
    private java.util.Map<String, View> regroupSections(LinearLayout root) {
        java.util.List<View> children = new java.util.ArrayList<>();
        for (int i = 0; i < root.getChildCount(); i++) {
            children.add(root.getChildAt(i));
        }
        root.removeAllViews();
        java.util.Map<String, View> headers = new java.util.LinkedHashMap<>();
        String current = "Status";
        LinearLayout card = null;
        boolean prevCheckbox = false;
        for (View child : children) {
            boolean isHeader = child instanceof TextView
                    && !(child instanceof android.widget.CheckBox)
                    && !(child instanceof Button)
                    && !(child instanceof EditText)
                    && Math.abs(((TextView) child).getTextSize()
                            / getResources().getDisplayMetrics().scaledDensity
                            - 16f) < 0.6f;
            boolean isPlugins = child instanceof TextView
                    && "Plugins".equals(String.valueOf(((TextView) child).getText()));
            if (isHeader || isPlugins) {
                current = String.valueOf(((TextView) child).getText()).trim();
                TextView header = VdsUi.sectionHeader(this, current);
                if (headers.isEmpty()) {
                    header.setPadding((int) VdsUi.dp(this, 4), 0,
                            (int) VdsUi.dp(this, 4), (int) VdsUi.dp(this, 8));
                }
                root.addView(header);
                headers.put(current, header);
                card = isPlugins ? null : VdsUi.card(this);
                if (card != null) root.addView(card);
                prevCheckbox = false;
                continue;
            }
            if (card == null && !headers.containsKey(current)) {
                TextView header = VdsUi.sectionHeader(this, current);
                header.setPadding((int) VdsUi.dp(this, 4), 0,
                        (int) VdsUi.dp(this, 4), (int) VdsUi.dp(this, 8));
                root.addView(header);
                headers.put(current, header);
                card = VdsUi.card(this);
                root.addView(card);
            }
            if (child == pluginsRoot) {
                root.addView(child);
                card = null;
                prevCheckbox = false;
                continue;
            }
            if (card == null) {
                card = VdsUi.card(this);
                root.addView(card);
            }
            boolean isCheckbox = child instanceof android.widget.CheckBox;
            if (isCheckbox && prevCheckbox) card.addView(VdsUi.divider(this));
            prevCheckbox = isCheckbox;
            card.addView(child);
        }
        return headers;
    }

    /** Header row (suite spec, Samsung form, Jonathan's correction
     *  2026-12-16): title left at 22sp medium, real action icons
     *  right on the same line. The spaces no-title rule does not
     *  carry to native apps, which have no Muse app bar. */
    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = VdsUi.text(this, "Device Assistance", 22, 600,
                VdsUi.textPrimary(this));
        title.setPadding((int) VdsUi.dp(this, 4), 0, 0, 0);
        row.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.ImageButton refreshBtn =
                new android.widget.ImageButton(this);
        android.graphics.drawable.Drawable icon = getDrawable(
                R.drawable.ic_header_refresh);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(VdsUi.textPrimary(this));
            refreshBtn.setImageDrawable(icon);
        }
        refreshBtn.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        refreshBtn.setContentDescription("Refresh status");
        int s = (int) VdsUi.dp(this, 44);
        refreshBtn.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        refreshBtn.setOnClickListener(v -> refresh());
        row.addView(refreshBtn);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, (int) VdsUi.dp(this, 8), 0,
                (int) VdsUi.dp(this, 4));
        row.setLayoutParams(lp);
        return row;
    }

    /** Floating pill nav (suite spec): card surface, full radius,
     *  5dp padding, 4dp gap, 14dp from bottom, 52dp tall buttons,
     *  each a 21dp icon over its 12sp label. The icon is mandatory
     *  on every button (Jonathan's correction, 2026-12-16): this
     *  nav shipped label-only because a plain Button renders text
     *  only, so the icon rides as a top compound drawable, tinted
     *  to the state text color in styleNavButton. */
    private View buildPillNav(ScrollView scroll,
            java.util.Map<String, View> headers) {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(VdsUi.cardBg(this));
        bg.setCornerRadius(VdsUi.dp(this, 500));
        bg.setStroke(Math.max(1, (int) VdsUi.dp(this, 1)), VdsUi.border(this));
        nav.setBackground(bg);
        int p5 = (int) VdsUi.dp(this, 5);
        nav.setPadding(p5, p5, p5, p5);
        String[] labels = {"Status", "Plugins", "Relay", "Log"};
        int[] icons = {R.drawable.ic_nav_status,
                R.drawable.ic_nav_plugins, R.drawable.ic_nav_relay,
                R.drawable.ic_nav_log};
        Button[] buttons = new Button[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setTextSize(12);
            b.setAllCaps(false);
            b.setTag(icons[i]);
            b.setCompoundDrawablePadding((int) VdsUi.dp(this, 2));
            b.setMinWidth((int) VdsUi.dp(this, 86));
            b.setMinimumWidth((int) VdsUi.dp(this, 86));
            b.setMinHeight((int) VdsUi.dp(this, 52));
            b.setMinimumHeight((int) VdsUi.dp(this, 52));
            b.setPadding((int) VdsUi.dp(this, 16), (int) VdsUi.dp(this, 7),
                    (int) VdsUi.dp(this, 16), (int) VdsUi.dp(this, 7));
            b.setStateListAnimator(null);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMargins((int) VdsUi.dp(this, 4), 0, 0, 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                for (int j = 0; j < buttons.length; j++) {
                    styleNavButton(buttons[j], j == idx);
                }
                View header = headers.get(labels[idx]);
                if (header != null) {
                    scroll.post(() -> scroll.smoothScrollTo(0, header.getTop()));
                }
            });
            buttons[i] = b;
            nav.addView(b);
        }
        styleNavButton(buttons[0], true);
        for (int i = 1; i < buttons.length; i++) styleNavButton(buttons[i], false);
        android.widget.FrameLayout.LayoutParams flp =
                new android.widget.FrameLayout.LayoutParams(
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                        android.view.Gravity.BOTTOM
                                | android.view.Gravity.CENTER_HORIZONTAL);
        flp.setMargins(0, 0, 0, (int) VdsUi.dp(this, 14));
        nav.setLayoutParams(flp);
        return nav;
    }

    /**
     * Wide root (v1.56.4, suite spec at 600dp+ granted width):
     * icon rail | list pane (header row + section list, scrolling)
     * | detail rounded card holding the selected section's own
     * views. The regrouped phone root is split into section units
     * (muted header plus its card, Plugins header plus its root);
     * the same view instances move into the detail card, so
     * listeners, field text, and refresh targets are untouched.
     * Rail destinations are the pill nav's four (Status, Plugins,
     * Relay, Log) with the same labels and icons; Relay and Log
     * are secondary, behind the dotted separator.
     */
    private View buildWideRoot(LinearLayout contentRoot, int pad) {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        LayoutPolicy.WindowClass wc = LayoutPolicy.windowClass(widthDp);
        railExpanded = LayoutPolicy.defaultRailExpanded(widthDp);

        wideUnitNames = new java.util.ArrayList<>();
        wideUnitViews = new java.util.ArrayList<>();
        java.util.List<View> current = null;
        for (int i = 0; i < contentRoot.getChildCount(); i++) {
            View child = contentRoot.getChildAt(i);
            if (isSectionHeader(child)) {
                wideUnitNames.add(String.valueOf(
                        ((TextView) child).getText()).trim());
                current = new java.util.ArrayList<>();
                wideUnitViews.add(current);
            } else if (current == null) {
                wideUnitNames.add("Status");
                current = new java.util.ArrayList<>();
                wideUnitViews.add(current);
            }
            current.add(child);
        }
        contentRoot.removeAllViews();
        String[] labels = {"Status", "Plugins", "Relay", "Log"};
        wideAnchorUnits = new int[labels.length];
        for (int i = 0; i < labels.length; i++) {
            wideAnchorUnits[i] = Math.max(0,
                    wideUnitNames.indexOf(labels[i]));
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(VdsUi.bg(this));
        applySystemBarInsets(root);
        root.addView(buildRail(labels));

        // List pane: pinned header row above scrolling section list so the
        // title never overlaps or clips the first row ("Status").
        wideListPane = new LinearLayout(this);
        wideListPane.setOrientation(LinearLayout.VERTICAL);
        wideListPane.setBackgroundColor(VdsUi.bg(this));
        View header = buildHeader();
        header.setPadding((int) VdsUi.dp(this, 12), (int) VdsUi.dp(this, 8),
                (int) VdsUi.dp(this, 4), (int) VdsUi.dp(this, 4));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, (int) VdsUi.dp(this, 4), 0, (int) VdsUi.dp(this, 4));
        header.setLayoutParams(hlp);
        wideListPane.addView(header);

        LinearLayout listCol = new LinearLayout(this);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding((int) VdsUi.dp(this, 8), (int) VdsUi.dp(this, 4),
                (int) VdsUi.dp(this, 8), pad);
        wideListRows = new View[wideUnitNames.size()];
        for (int i = 0; i < wideUnitNames.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            row.setFocusable(true);
            row.setContentDescription(wideUnitNames.get(i));
            row.setMinimumHeight((int) VdsUi.dp(this, 48));
            row.setPadding((int) VdsUi.dp(this, 14), 0,
                    (int) VdsUi.dp(this, 14), 0);
            TextView name = VdsUi.text(this, wideUnitNames.get(i), 15,
                    500, VdsUi.textPrimary(this));
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (int) VdsUi.dp(this, 48));
            lp.setMargins(0, (int) VdsUi.dp(this, 1), 0,
                    (int) VdsUi.dp(this, 1));
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> selectUnit(idx));
            wideListRows[i] = row;
            listCol.addView(row);
        }
        wideListScroll = new ScrollView(this);
        wideListScroll.setBackgroundColor(VdsUi.bg(this));
        wideListScroll.setFillViewport(true);
        wideListScroll.addView(listCol);
        wideListPane.addView(wideListScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        wideListPane.setLayoutParams(new LinearLayout.LayoutParams(
                (int) VdsUi.dp(this, LayoutPolicy.listPaneWidthDp(
                        widthDp, railExpanded)),
                LinearLayout.LayoutParams.MATCH_PARENT));
        root.addView(wideListPane);

        // Detail content capped at DETAIL_CONTENT_MAX_DP (720dp) and centered
        // inside the rounded detail card on wide/large displays.
        final int detailPad = (int) VdsUi.dp(this,
                wc == LayoutPolicy.WindowClass.MEDIUM ? 16 : 20);
        final int maxContentPx = (int) VdsUi.dp(this,
                LayoutPolicy.DETAIL_CONTENT_MAX_DP);
        wideDetailCol = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int w = View.MeasureSpec.getSize(widthMeasureSpec);
                int mode = View.MeasureSpec.getMode(widthMeasureSpec);
                if (w > maxContentPx) {
                    widthMeasureSpec = View.MeasureSpec.makeMeasureSpec(
                            maxContentPx,
                            mode == View.MeasureSpec.UNSPECIFIED
                                    ? View.MeasureSpec.AT_MOST
                                    : mode);
                }
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        wideDetailCol.setOrientation(LinearLayout.VERTICAL);
        wideDetailCol.setPadding(detailPad, detailPad, detailPad, detailPad);

        android.widget.FrameLayout detailCenter =
                new android.widget.FrameLayout(this);
        detailCenter.addView(wideDetailCol,
                new android.widget.FrameLayout.LayoutParams(
                        android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                        android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                        android.view.Gravity.CENTER_HORIZONTAL
                                | android.view.Gravity.TOP));

        wideDetailScroll = new ScrollView(this);
        wideDetailScroll.setFillViewport(true);
        wideDetailScroll.addView(detailCenter);

        // Detail as the one large rounded card (28dp radius).
        android.graphics.drawable.GradientDrawable card =
                new android.graphics.drawable.GradientDrawable();
        card.setColor(VdsUi.cardBg(this));
        card.setCornerRadius(VdsUi.dp(this, 28));
        card.setStroke(Math.max(1, (int) VdsUi.dp(this, 1)),
                VdsUi.border(this));
        android.widget.FrameLayout detailCard =
                new android.widget.FrameLayout(this);
        detailCard.setBackground(card);
        detailCard.setClipToOutline(true);
        detailCard.addView(wideDetailScroll,
                new android.widget.FrameLayout.LayoutParams(
                        android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                        android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        int m = (int) VdsUi.dp(this, 12);
        detailLp.setMargins(0, m, m, m);
        detailCard.setLayoutParams(detailLp);
        root.addView(detailCard);

        selectUnit(0);
        return root;
    }

    /** Apply system bar, display cutout, and IME insets as padding on the
     *  activity root so edge-to-edge bars never overlap header or nav. */
    private void applySystemBarInsets(View target) {
        final int baseL = target.getPaddingLeft();
        final int baseT = target.getPaddingTop();
        final int baseR = target.getPaddingRight();
        final int baseB = target.getPaddingBottom();
        target.setOnApplyWindowInsetsListener((v, insets) -> {
            int l;
            int t;
            int r;
            int b;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout()
                                | android.view.WindowInsets.Type.ime());
                l = sys.left;
                t = sys.top;
                r = sys.right;
                b = sys.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(baseL + l, baseT + t, baseR + r, baseB + b);
            return insets;
        });
        target.requestApplyInsets();
    }

    /** Regrouped section headers are the 13sp muted TextViews. */
    private boolean isSectionHeader(View child) {
        if (!(child instanceof TextView)
                || child instanceof android.widget.CheckBox
                || child instanceof Button
                || child instanceof EditText) {
            return false;
        }
        float sp = ((TextView) child).getTextSize()
                / getResources().getDisplayMetrics().scaledDensity;
        return Math.abs(sp - 13f) < 0.6f;
    }

    /** Show one section unit in the detail card; sync list row
     *  and rail destination selection. Views move, never rebuild. */
    private void selectUnit(int idx) {
        if (wideUnitViews == null || idx < 0
                || idx >= wideUnitViews.size()) {
            return;
        }
        selectedUnit = idx;
        wideDetailCol.removeAllViews();
        for (View v : wideUnitViews.get(idx)) {
            if (v.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) v.getParent()).removeView(v);
            }
            if (isSectionHeader(v)) {
                v.setPadding((int) VdsUi.dp(this, 4), 0,
                        (int) VdsUi.dp(this, 4),
                        (int) VdsUi.dp(this, 8));
            }
            tuneWideDetailTree(v);
            wideDetailCol.addView(v);
        }
        wideDetailScroll.post(() -> wideDetailScroll.scrollTo(0, 0));
        for (int i = 0; i < wideListRows.length; i++) {
            styleListRow(wideListRows[i], i == idx);
        }
        int anchor = 0;
        for (int i = 0; i < wideAnchorUnits.length; i++) {
            if (wideAnchorUnits[i] <= idx) anchor = i;
        }
        lastAnchorUnit = anchor;
        for (int i = 0; i < wideRailItems.length; i++) {
            styleRailItem(wideRailItems[i], i == anchor);
        }
    }

    /**
     * Keep wide-mode controls proportional inside the detail card without
     * altering listeners, view identity, or compact phone (<600dp) layout.
     */
    private void tuneWideDetailTree(View v) {
        if (v == null || wideDetailCol == null) return;
        if (v instanceof Button) {
            Button b = (Button) v;
            int minW = (int) VdsUi.dp(this, LayoutPolicy.DETAIL_BUTTON_MIN_DP);
            int maxW = (int) VdsUi.dp(this, LayoutPolicy.DETAIL_BUTTON_MAX_DP);
            b.setMinWidth(minW);
            b.setMinimumWidth(minW);
            b.setMaxWidth(maxW);
            android.view.ViewGroup.LayoutParams lp = b.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams ll = (LinearLayout.LayoutParams) lp;
                if (ll.weight == 0f) {
                    ll.width = LinearLayout.LayoutParams.WRAP_CONTENT;
                    ll.gravity = android.view.Gravity.START;
                    b.setLayoutParams(ll);
                }
            }
            return;
        }
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setMaxWidth((int) VdsUi.dp(this, LayoutPolicy.DETAIL_INPUT_MAX_DP));
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            if (g instanceof LinearLayout
                    && ((LinearLayout) g).getOrientation()
                            == LinearLayout.HORIZONTAL
                    && g.getChildCount() >= 2
                    && g.getChildAt(0) instanceof Button) {
                android.view.ViewGroup.LayoutParams rowLp = g.getLayoutParams();
                if (rowLp instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams rll =
                            (LinearLayout.LayoutParams) rowLp;
                    int widthDp = getResources().getConfiguration().screenWidthDp;
                    int railDp = LayoutPolicy.railWidthDp(railExpanded);
                    int listDp = LayoutPolicy.listPaneWidthDp(widthDp, railExpanded);
                    int chromeDp = 12 + (LayoutPolicy.windowClass(widthDp)
                            == LayoutPolicy.WindowClass.MEDIUM ? 32 : 40);
                    int availDp = Math.max(0, widthDp - railDp - listDp - chromeDp);
                    rll.width = availDp > LayoutPolicy.DETAIL_BUTTON_ROW_MAX_DP
                            ? (int) VdsUi.dp(this,
                                    LayoutPolicy.DETAIL_BUTTON_ROW_MAX_DP)
                            : LinearLayout.LayoutParams.MATCH_PARENT;
                    rll.gravity = android.view.Gravity.START;
                    g.setLayoutParams(rll);
                }
            }
            for (int i = 0; i < g.getChildCount(); i++) {
                tuneWideDetailTree(g.getChildAt(i));
            }
        }
    }

    private void styleListRow(View row, boolean active) {
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setColor(active ? VdsUi.selectedFill(this)
                : android.graphics.Color.TRANSPARENT);
        g.setCornerRadius(VdsUi.dp(this, 20));
        row.setBackground(g);
        if (row instanceof LinearLayout
                && ((LinearLayout) row).getChildCount() > 0
                && ((LinearLayout) row).getChildAt(0) instanceof TextView) {
            TextView t = (TextView) ((LinearLayout) row).getChildAt(0);
            t.setTypeface(VdsUi.weight(active ? 600 : 500));
            t.setTextColor(active ? VdsUi.textPrimary(this)
                    : VdsUi.textSecondary(this));
        }
    }

    /** Navigation rail (wide): compact labeled vertical rail (80dp) on
     *  medium/expanded, expanded horizontal-label rail (208dp) on large
     *  or when toggled via hamburger. Dotted separator before secondary
     *  destinations. */
    private View buildRail(String[] labels) {
        int[] icons = {R.drawable.ic_nav_status,
                R.drawable.ic_nav_plugins, R.drawable.ic_nav_relay,
                R.drawable.ic_nav_log};
        wideRail = new LinearLayout(this);
        wideRail.setOrientation(LinearLayout.VERTICAL);
        wideRail.setGravity(android.view.Gravity.TOP
                | android.view.Gravity.CENTER_HORIZONTAL);
        wideRail.setBackgroundColor(VdsUi.bg(this));
        int p = (int) VdsUi.dp(this, 8);
        wideRail.setPadding(p, p, p, p);
        wideRail.setLayoutParams(new LinearLayout.LayoutParams(
                (int) VdsUi.dp(this,
                        LayoutPolicy.railWidthDp(railExpanded)),
                LinearLayout.LayoutParams.MATCH_PARENT));
        wideBurger = railItem(R.drawable.ic_menu, "Menu", true,
                () -> toggleRail());
        wideBurger.setContentDescription(railExpanded
                ? "Collapse menu" : "Expand menu");
        wideRail.addView(wideBurger);
        wideRailItems = new LinearLayout[labels.length];
        for (int i = 0; i < labels.length; i++) {
            if (i == 2) wideRail.addView(dottedSeparator());
            final int idx = i;
            wideRailItems[i] = railItem(icons[i], labels[i], false,
                    () -> selectUnit(wideAnchorUnits[idx]));
            wideRail.addView(wideRailItems[i]);
        }
        styleRailItem(wideBurger, false);
        return wideRail;
    }

    private LinearLayout railItem(int iconRes, String label,
            boolean isBurger, Runnable onTap) {
        LinearLayout item = new LinearLayout(this);
        item.setContentDescription(label);
        item.setClickable(true);
        item.setFocusable(true);
        item.setTag(isBurger);

        android.widget.FrameLayout iconWrap =
                new android.widget.FrameLayout(this);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        android.graphics.drawable.Drawable d = getDrawable(iconRes);
        if (d != null) icon.setImageDrawable(d.mutate());
        int iconSize = (int) VdsUi.dp(this, 24);
        iconWrap.addView(icon, new android.widget.FrameLayout.LayoutParams(
                iconSize, iconSize, android.view.Gravity.CENTER));
        item.addView(iconWrap);

        TextView t = VdsUi.text(this, label, railExpanded ? 14 : 11, 500,
                VdsUi.textPrimary(this));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        item.addView(t);

        applyRailItemLayout(item, isBurger, railExpanded);
        item.setOnClickListener(v -> onTap.run());
        return item;
    }

    private void applyRailItemLayout(LinearLayout item, boolean isBurger,
            boolean expanded) {
        android.widget.FrameLayout iconWrap =
                (android.widget.FrameLayout) item.getChildAt(0);
        TextView t = (TextView) item.getChildAt(1);
        if (expanded) {
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(android.view.Gravity.CENTER_VERTICAL
                    | android.view.Gravity.START);
            item.setMinimumHeight((int) VdsUi.dp(this, 48));
            item.setPadding((int) VdsUi.dp(this, 14), 0,
                    (int) VdsUi.dp(this, 12), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (int) VdsUi.dp(this, 48));
            lp.setMargins(0, (int) VdsUi.dp(this, 2), 0,
                    (int) VdsUi.dp(this, 2));
            item.setLayoutParams(lp);
            iconWrap.setLayoutParams(new LinearLayout.LayoutParams(
                    (int) VdsUi.dp(this, 24),
                    (int) VdsUi.dp(this, 24)));
            t.setTextSize(14);
            t.setGravity(android.view.Gravity.START
                    | android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.setMargins((int) VdsUi.dp(this, 12), 0, 0, 0);
            t.setLayoutParams(tlp);
            t.setVisibility(View.VISIBLE);
        } else {
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(android.view.Gravity.CENTER);
            int minH = isBurger ? (int) VdsUi.dp(this, 48)
                    : (int) VdsUi.dp(this, 56);
            item.setMinimumHeight(minH);
            item.setPadding((int) VdsUi.dp(this, 2),
                    (int) VdsUi.dp(this, isBurger ? 8 : 6),
                    (int) VdsUi.dp(this, 2),
                    (int) VdsUi.dp(this, isBurger ? 8 : 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, (int) VdsUi.dp(this, isBurger ? 0 : 2), 0,
                    (int) VdsUi.dp(this, isBurger ? 6 : 2));
            item.setLayoutParams(lp);
            iconWrap.setLayoutParams(new LinearLayout.LayoutParams(
                    (int) VdsUi.dp(this, isBurger ? 40 : 56),
                    (int) VdsUi.dp(this, isBurger ? 40 : 32)));
            t.setTextSize(11);
            t.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.setMargins(0, (int) VdsUi.dp(this, 3), 0, 0);
            t.setLayoutParams(tlp);
            t.setVisibility(isBurger ? View.GONE : View.VISIBLE);
        }
    }

    /** Hamburger toggle: switch between compact labeled vertical rail (80dp)
     *  and expanded horizontal-label rail (208dp) without rebuilding views. */
    private void toggleRail() {
        railExpanded = !railExpanded;
        wideRail.setLayoutParams(new LinearLayout.LayoutParams(
                (int) VdsUi.dp(this,
                        LayoutPolicy.railWidthDp(railExpanded)),
                LinearLayout.LayoutParams.MATCH_PARENT));
        wideListPane.setLayoutParams(new LinearLayout.LayoutParams(
                (int) VdsUi.dp(this, LayoutPolicy.listPaneWidthDp(
                        getResources().getConfiguration().screenWidthDp,
                        railExpanded)),
                LinearLayout.LayoutParams.MATCH_PARENT));
        applyRailItemLayout(wideBurger, true, railExpanded);
        styleRailItem(wideBurger, false);
        for (int i = 0; i < wideRailItems.length; i++) {
            applyRailItemLayout(wideRailItems[i], false, railExpanded);
            styleRailItem(wideRailItems[i], i == lastAnchorUnit);
        }
        wideBurger.setContentDescription(railExpanded
                ? "Collapse menu" : "Expand menu");
        if (wideDetailCol != null) {
            tuneWideDetailTree(wideDetailCol);
        }
    }

    /** Selected: pill around the full row (expanded) or around the icon
     *  (compact, Material 3 Navigation Rail style). Inactive: transparent. */
    private void styleRailItem(LinearLayout item, boolean active) {
        if (item == null || item.getChildCount() < 2) return;
        android.widget.FrameLayout iconWrap =
                (android.widget.FrameLayout) item.getChildAt(0);
        TextView t = (TextView) item.getChildAt(1);
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setColor(active ? VdsUi.selectedFill(this)
                : android.graphics.Color.TRANSPARENT);
        g.setCornerRadius(VdsUi.dp(this, 500));
        if (railExpanded) {
            item.setBackground(g);
            iconWrap.setBackground(null);
        } else {
            item.setBackground(null);
            iconWrap.setBackground(g);
        }
        int color = active ? VdsUi.textPrimary(this)
                : VdsUi.textSecondary(this);
        if (iconWrap.getChildCount() > 0
                && iconWrap.getChildAt(0) instanceof android.widget.ImageView) {
            ((android.widget.ImageView) iconWrap.getChildAt(0))
                    .setImageTintList(
                            android.content.res.ColorStateList.valueOf(color));
        }
        t.setTextColor(color);
        t.setTypeface(VdsUi.weight(active ? 600 : 500));
    }

    /** Dotted separator before secondary destinations. */
    private View dottedSeparator() {
        View v = new View(this) {
            @Override
            protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                android.graphics.Paint paint = new android.graphics.Paint(
                        android.graphics.Paint.ANTI_ALIAS_FLAG);
                paint.setColor(VdsUi.textSecondary(getContext()));
                float y = getHeight() / 2f;
                float r = VdsUi.dp(getContext(), 1.5f);
                float step = VdsUi.dp(getContext(), 8);
                float inset = VdsUi.dp(getContext(), 10);
                for (float x = inset; x <= getWidth() - inset;
                        x += step) {
                    canvas.drawCircle(x, y, r, paint);
                }
            }
        };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int) VdsUi.dp(this, 12));
        lp.setMargins(0, (int) VdsUi.dp(this, 4), 0,
                (int) VdsUi.dp(this, 4));
        v.setLayoutParams(lp);
        return v;
    }

    private void styleNavButton(Button b, boolean active) {
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable();
        g.setColor(active ? VdsUi.selectedFill(this)
                : android.graphics.Color.TRANSPARENT);
        g.setCornerRadius(VdsUi.dp(this, 500));
        b.setBackground(g);
        b.setTypeface(VdsUi.weight(active ? 600 : 500));
        int color = active ? VdsUi.textPrimary(this)
                : VdsUi.textSecondary(this);
        b.setTextColor(color);
        Object tag = b.getTag();
        if (tag instanceof Integer) {
            android.graphics.drawable.Drawable icon =
                    getDrawable((Integer) tag);
            if (icon != null) {
                icon = icon.mutate();
                icon.setTint(color);
                int size = (int) VdsUi.dp(this, 21);
                icon.setBounds(0, 0, size, size);
                b.setCompoundDrawables(null, icon, null, null);
            }
        }
    }

    private Button button(String label, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(onClick);
        return b;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void refreshSoon() {
        new android.os.Handler(getMainLooper()).postDelayed(this::refresh, 800);
    }

    private void refresh() {
        if (stateView == null) return;
        Reconciler.Verdict v = Reconciler.evaluate(this);
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        long gtAt = Store.getLong(this, Store.K_GT_AT, 0);
        long desiredAt = Store.getLong(this, Store.K_DESIRED_AT, 0);
        long reportAt = Store.getLong(this, Store.K_LAST_REPORT_AT, 0);
        int reportCode = (int) Store.getLong(this, Store.K_LAST_REPORT_CODE, 0);

        StringBuilder sb = new StringBuilder();
        sb.append("Profile: ").append(DeviceProfile.describe(this)).append('\n');
        sb.append("Bridge service: ")
          .append(Store.getBool(this, Store.K_SERVICE_ON, false) ? "ON" : "OFF").append('\n');
        sb.append("Relay configured: ").append(Store.relayConfigured(this)).append('\n');
        sb.append("\nGround truth (from Modes and Routines notifications)\n");
        sb.append("Current mode: ").append(Store.get(this, Store.K_GT_MODE, "—")).append('\n');
        sb.append("Running: ").append(Store.get(this, Store.K_GT_RUNNING, "—")).append('\n');
        sb.append("Last census: ").append(gtAt == 0 ? "never" : fmt.format(new Date(gtAt)))
          .append(" · census ok: ").append(Store.getBool(this, Store.K_GT_PARSE_OK, false)).append('\n');
        sb.append("\nDesired (from relay)\n");
        sb.append("Mode: ").append(Reconciler.displayNameFor(Store.get(this, Store.K_DESIRED_MODE, "—")))
          .append(" · seq ").append(Store.getLong(this, Store.K_DESIRED_SEQ, -1))
          .append(" · fetched ").append(desiredAt == 0 ? "never" : fmt.format(new Date(desiredAt)))
          .append('\n');
        sb.append("\nVerdict: ").append(v.state).append('\n');
        if (v.plan != null && !v.plan.isEmpty()) sb.append("Plan: ").append(v.plan).append('\n');
        if (!DeviceProfile.isTv(this) && !DeviceProfile.isDuo(this)) {
            sb.append(Actuation.uiState(this));
        }
        sb.append("Last report: ").append(reportAt == 0 ? "never"
                : fmt.format(new Date(reportAt)) + " (HTTP " + reportCode + ")").append('\n');

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            sb.append("Battery unrestricted: ")
              .append(pm.isIgnoringBatteryOptimizations(getPackageName())).append('\n');
        }
        sb.append("Takeover overlay: ")
          .append(TakeoverUi.overlaySummary(this)).append('\n');
        stateView.setText(sb.toString());

        if (adbView != null) {
            long epAt = Store.getLong(this, Store.K_ADB_ENDPOINT_AT, 0);
            StringBuilder ab = new StringBuilder();
            ab.append("Wireless debugging: ")
              .append(AdbBridge.wirelessDebuggingOn(this) ? "ON" : "OFF").append('\n');
            ab.append("WRITE_SECURE_SETTINGS grant: ")
              .append(AdbBridge.secureSettingsGranted(this) ? "GRANTED" : "not granted").append('\n');
            ab.append("Connect endpoint: ")
              .append(Store.get(this, Store.K_ADB_ENDPOINT, "—"))
              .append(epAt == 0 ? "" : " (updated " + fmt.format(new Date(epAt)) + ")").append('\n');
            ab.append("Pairing window advertised: ")
              .append(Store.getBool(this, Store.K_ADB_PAIRING_OPEN, false)).append('\n');
            ab.append("Wi-Fi IP: ").append(AdbBridge.wifiIp(this)).append('\n');
            ab.append("Discovered services: ")
              .append(Store.get(this, Store.K_ADB_ENDPOINTS_JSON, "[]")).append('\n');
            adbView.setText(ab.toString());
        }

        if (grantView != null) {
            grantView.setText(grantStatusText(null));
        }

        if (shellView != null) {
            StringBuilder sv = new StringBuilder();
            sv.append("Paired: ").append(Store.getBool(this, Store.K_SHELL_PAIRED, false)).append('\n');
            sv.append("Self-test passed: ")
              .append(Store.getBool(this, Store.K_SHELL_SELF_TEST_OK, false)).append('\n');
            sv.append("Executor armed: ")
              .append(Store.getBool(this, Store.K_SHELL_ON, false)).append('\n');
            sv.append("Loopback connected: ").append(LoopbackAdb.isConnected(this)).append('\n');
            long lastAt = Store.getLong(this, Store.K_SHELL_LAST_AT, 0);
            if (lastAt > 0) {
                sv.append("Last command: ").append(Store.get(this, Store.K_SHELL_LAST_TEMPLATE, ""))
                  .append(" (").append(Store.get(this, Store.K_SHELL_LAST_ID, "")).append(") ok=")
                  .append(Store.getBool(this, Store.K_SHELL_LAST_OK, false))
                  .append(' ').append(Store.getLong(this, Store.K_SHELL_LAST_MS, 0)).append("ms · ")
                  .append(fmt.format(new Date(lastAt))).append('\n');
            }
            shellView.setText(sv.toString());
            if (shellCheck != null) {
                syncingShellCheck = true;
                shellCheck.setChecked(Store.getBool(this, Store.K_SHELL_ON, false));
                syncingShellCheck = false;
            }
        }

        if (filesView != null) {
            filesView.setText(FileRouter.uiState(this));
        }

        if (extView != null) {
            StringBuilder ev = new StringBuilder();
            long torchAt = Store.getLong(this, Store.K_TORCH_AT, 0);
            ev.append("Flashlight: ");
            if (torchAt == 0) {
                ev.append("no state observed yet\n");
            } else {
                ev.append(Store.getBool(this, Store.K_TORCH_ON, false) ? "ON" : "OFF")
                  .append(" (").append(fmt.format(new Date(torchAt))).append(")\n");
            }
            ev.append("Voice module enabled: ")
              .append(Store.getBool(this, Store.K_VOICE_ENABLED, false)).append('\n');
            ev.append("Voice accessibility service: ")
              .append(VoiceModeModule.accessibilityEnabled(this) ? "ENABLED" : "not enabled")
              .append(VoiceModeModule.serviceRunning() ? " · running" : " · not running")
              .append('\n');
            ev.append("Voice session believed active: ")
              .append(Store.getBool(this, Store.K_VOICE_ACTIVE, false)).append('\n');
            extView.setText(ev.toString());
            if (voiceCheck != null) {
                syncingVoiceCheck = true;
                voiceCheck.setChecked(Store.getBool(this, Store.K_VOICE_ENABLED, false));
                syncingVoiceCheck = false;
            }
        }

        if (pushView != null) {
            StringBuilder pv = new StringBuilder();
            boolean tv = DeviceProfile.isTv(this);
            for (PushChannels.Channel ch : PushChannels.ALL) {
                long lp = Store.getLong(this, ch.lastPushKey, 0);
                String err = Store.get(this, ch.lastErrorKey, "");
                pv.append(ch.label).append(": ")
                  .append(tv ? "OFF (TV gated)" : (Store.getBool(this, ch.toggleKey, ch.defaultOn) ? "ON" : "OFF"))
                  .append(" · last push ").append(lp == 0 ? "never" : fmt.format(new Date(lp)));
                if (err != null && !err.isEmpty()) pv.append(" · last error: ").append(err);
                pv.append('\n');
            }
            pv.append("Queued retries: ").append(PushClient.queueSize(this)).append('\n');
            pushView.setText(pv.toString());
            if (pushChecks != null) {
                syncingPushCheck = true;
                for (int i = 0; i < PushChannels.ALL.length && i < pushChecks.length; i++) {
                    PushChannels.Channel ch = PushChannels.ALL[i];
                    pushChecks[i].setChecked(Store.getBool(this, ch.toggleKey, ch.defaultOn));
                }
                syncingPushCheck = false;
            }
        }

        if (screenView != null) {
            screenView.setText(ScreenRouter.uiState(this));
            if (screenCheck != null) {
                syncingScreenCheck = true;
                screenCheck.setChecked(Store.getBool(this, Store.K_SCREEN_ENABLED, false));
                syncingScreenCheck = false;
            }
        }

        if (boostView != null) {
            boostView.setText(ShizukuBoost.uiState(this));
            ShizukuBoost.State bs = ShizukuBoost.state(this);
            if (boostButton != null) {
                boostButton.setEnabled(bs.installed && bs.running
                        && !bs.granted);
                boostButton.setText(bs.granted
                        ? "Shizuku access granted"
                        : "Request Shizuku access");
            }
        }

        if (cameraView != null) {
            cameraView.setText(CameraRouter.uiState(this));
            if (cameraCheck != null) {
                syncingCameraCheck = true;
                cameraCheck.setChecked(Store.getBool(this, Store.K_CAMERA_ENABLED, false));
                syncingCameraCheck = false;
            }
        }

        if (vmView != null) {
            vmView.setText(VoicemailModule.uiState(this));
        if (rfView != null) {
            StringBuilder rv = new StringBuilder(RoutineFirer.uiState(this));
            for (String key : RoutineFirer.KEYS) {
                rv.append(key).append(": ")
                  .append(RoutineFirer.isLinked(this, key)
                          ? RoutineFirer.linkedName(this, key) : "(not linked)")
                  .append('\n');
            }
            rfView.setText(rv.toString());
        }
            if (vmCheck != null) {
                syncingVmCheck = true;
                vmCheck.setChecked(Store.getBool(this, Store.K_VM_ENABLED, false));
                syncingVmCheck = false;
            }
        }

        if (pluginsRoot != null) renderPlugins();

        List<String> tail = BridgeLog.tail(this, 40);
        StringBuilder lb = new StringBuilder();
        for (String line : tail) lb.append(line).append('\n');
        logView.setText(lb.toString());
    }

    /** Plugins section rows (v1.31.0): one VDS card per
     *  registered plugin — name, blurb, installed state/version,
     *  Open + Uninstall when installed. Rebuilt on every refresh
     *  so install/uninstall changes show without a restart. */
    private void renderPlugins() {
        pluginsRoot.removeAllViews();
        for (final PluginRegistry.Plugin p : PluginRegistry.ALL) {
            LinearLayout card = VdsUi.card(this);
            card.addView(VdsUi.text(this, p.label, 17, 600,
                    VdsUi.textPrimary(this)));
            TextView blurb = VdsUi.text(this, p.blurb, 13, 400,
                    VdsUi.textSecondary(this));
            blurb.setPadding(0, (int) VdsUi.dp(this, 4), 0, 0);
            card.addView(blurb);
            String ver = PluginRegistry.installedVersion(this, p);
            TextView status = VdsUi.text(this,
                    ver != null ? "Installed · v" + ver
                            : "Not installed · " + p.namespace
                                    + "_* commands return plugin_not_installed",
                    15, 400,
                    ver != null ? VdsUi.textPrimary(this)
                            : VdsUi.destructive(this));
            status.setPadding(0, (int) VdsUi.dp(this, 6), 0, 0);
            card.addView(status);
            if (ver != null) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, (int) VdsUi.dp(this, 10), 0, 0);
                Button open = VdsUi.pillButton(this, "Open", true);
                open.setOnClickListener(v -> {
                    if (!PluginRegistry.openSettings(this, p)) {
                        toast(p.label + ": settings screen unavailable");
                    }
                });
                LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                olp.setMargins(0, 0, (int) VdsUi.dp(this, 8), 0);
                open.setLayoutParams(olp);
                Button un = VdsUi.pillButton(this, "Uninstall", false);
                un.setTextColor(VdsUi.destructive(this));
                un.setOnClickListener(v -> {
                    if (!PluginRegistry.requestUninstall(this, p)) {
                        toast(p.label + ": uninstall flow unavailable");
                    }
                });
                un.setLayoutParams(new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(open);
                row.addView(un);
                card.addView(row);
            }
            pluginsRoot.addView(card);
        }
        tuneWideDetailTree(pluginsRoot);
    }
}
