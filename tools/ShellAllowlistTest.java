import com.jonathancruzate.metamusedeviceassistance.ShellAllowlist;
import com.jonathancruzate.metamusedeviceassistance.Actuation;
import com.jonathancruzate.metamusedeviceassistance.RoutineFirer;
import com.jonathancruzate.metamusedeviceassistance.Reconciler;
import com.jonathancruzate.metamusedeviceassistance.CensusParser;
import com.jonathancruzate.metamusedeviceassistance.SwitchExclusivity;
import java.util.*;
public class ShellAllowlistTest {
  static int fails=0;
  static void expect(boolean cond, String name){ System.out.println((cond?"PASS ":"FAIL ")+name); if(!cond) fails++; }
  public static void main(String[] a){
    expect(ShellAllowlist.check("battery", List.of()).allowed, "battery allowed");
    expect(ShellAllowlist.check("standby_get", List.of("com.arlosoft.macrodroid")).allowed, "standby_get pkg");
    expect(!ShellAllowlist.check("standby_get", List.of("com.x; rm -rf /")).allowed, "injection refused");
    expect(!ShellAllowlist.check("standby_get", List.of("com.x y")).allowed, "space arg refused");
    expect(!ShellAllowlist.check("settings_put", Arrays.asList("global","adb_wifi_enabled","1;reboot")).allowed, "settings_put injection refused");
    expect(ShellAllowlist.check("settings_put", Arrays.asList("global","adb_wifi_enabled","1")).allowed, "settings_put ok");
    expect(!ShellAllowlist.check("settings_put", Arrays.asList("bogus","k","1")).allowed, "bad ns refused");
    expect(!ShellAllowlist.check("logcat_tail", List.of("99999")).allowed, "logcat over-range refused");
    expect(ShellAllowlist.check("logcat_tail", List.of("500")).allowed, "logcat ok");
    expect(!ShellAllowlist.check("rm_rf", List.of()).allowed, "unknown template refused");
    expect(!ShellAllowlist.check("role_holders", List.of("CAMERA")).allowed, "bad role refused");
    expect(ShellAllowlist.check("voicemail_role_borrow", List.of("com.jonathancruzate.metamusevoicemail")).allowed, "borrow ok");
    ShellAllowlist.Gate g = ShellAllowlist.check("standby_set_active", List.of("com.tailscale.ipn"));
    expect(g.allowed && "am set-standby-bucket com.tailscale.ipn active".equals(ShellAllowlist.describe(g)), "describe argv");

    // ---- v1.5 extension pack templates ----
    ShellAllowlist.Gate la = ShellAllowlist.check("app_launch", List.of("com.google.android.apps.maps"));
    expect(la.allowed && "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER com.google.android.apps.maps".equals(ShellAllowlist.describe(la)), "app_launch maps argv");
    expect(!ShellAllowlist.check("app_launch", List.of("maps")).allowed, "app_launch non-pkg refused");
    expect(!ShellAllowlist.check("app_launch", List.of("com.x; rm -rf /")).allowed, "app_launch injection refused");
    expect(!ShellAllowlist.check("app_launch", List.of()).allowed, "app_launch no-arg refused");
    expect(!ShellAllowlist.check("app_launch", Arrays.asList("com.a.b","extra")).allowed, "app_launch 2-arg refused");

    ShellAllowlist.Gate nv = ShellAllowlist.check("nav_open", List.of("Astoria"));
    expect(nv.allowed && "am start -a android.intent.action.VIEW -d google.navigation:q=Astoria com.google.android.apps.maps".equals(ShellAllowlist.describe(nv)), "nav_open argv");
    ShellAllowlist.Gate nvc = ShellAllowlist.check("nav_open", List.of("Astoria,Queens"));
    expect(nvc.allowed && ShellAllowlist.describe(nvc).contains("google.navigation:q=Astoria,Queens"), "nav_open comma argv");
    expect(!ShellAllowlist.check("nav_open", List.of("New York")).allowed, "nav_open space refused");
    expect(!ShellAllowlist.check("nav_open", List.of("A&B")).allowed, "nav_open amp refused");
    expect(!ShellAllowlist.check("nav_open", List.of("q=evil")).allowed, "nav_open equals refused");
    expect(!ShellAllowlist.check("nav_open", List.of("a;b")).allowed, "nav_open semicolon refused");
    expect(!ShellAllowlist.check("nav_open", List.of()).allowed, "nav_open no-arg refused");

    expect(ShellAllowlist.check("media_play_pause", List.of()).allowed, "media_play_pause allowed");
    expect(ShellAllowlist.check("media_next", List.of()).allowed, "media_next allowed");
    expect(ShellAllowlist.check("media_previous", List.of()).allowed, "media_previous allowed");
    expect(!ShellAllowlist.check("media_next", List.of("2")).allowed, "media_next arg refused");
    ShellAllowlist.Gate pp = ShellAllowlist.check("media_play_pause", List.of());
    expect("input keyevent 85".equals(ShellAllowlist.describe(pp)), "media_play_pause argv");

    ShellAllowlist.Gate vr = ShellAllowlist.check("media_volume", List.of("raise"));
    expect(vr.allowed && "cmd media_session volume --stream 3 --adj raise".equals(ShellAllowlist.describe(vr)), "media_volume raise argv");
    expect(ShellAllowlist.check("media_volume", List.of("lower")).allowed, "media_volume lower allowed");
    expect(!ShellAllowlist.check("media_volume", List.of("up")).allowed, "media_volume bad direction refused");
    expect(ShellAllowlist.check("media_volume_set", List.of("0")).allowed, "volume_set 0 allowed");
    expect(ShellAllowlist.check("media_volume_set", List.of("12")).allowed, "volume_set 12 allowed");
    expect(ShellAllowlist.check("media_volume_set", List.of("15")).allowed, "volume_set 15 allowed");
    expect(!ShellAllowlist.check("media_volume_set", List.of("16")).allowed, "volume_set 16 refused");
    expect(!ShellAllowlist.check("media_volume_set", List.of("-1")).allowed, "volume_set -1 refused");
    expect(!ShellAllowlist.check("media_volume_set", List.of("7.5")).allowed, "volume_set float refused");
    expect(!ShellAllowlist.check("media_volume_set", List.of("12 && reboot")).allowed, "volume_set injection refused");
    expect(ShellAllowlist.check("media_volume_get", List.of()).allowed, "media_volume_get allowed");

    ShellAllowlist.Gate dOn = ShellAllowlist.check("dnd_on", List.of());
    expect(dOn.allowed && "cmd notification set_dnd on".equals(ShellAllowlist.describe(dOn)), "dnd_on argv");
    expect(ShellAllowlist.check("dnd_off", List.of()).allowed, "dnd_off allowed");
    expect(!ShellAllowlist.check("dnd_on", List.of("on")).allowed, "dnd_on arg refused");

    ShellAllowlist.Gate fg = ShellAllowlist.check("screen_foreground", List.of());
    expect(fg.allowed && "dumpsys window displays | grep -m 1 mCurrentFocus".equals(ShellAllowlist.describe(fg)), "screen_foreground argv");
    expect(!ShellAllowlist.check("screen_foreground", List.of("x")).allowed, "screen_foreground arg refused");

    // ---- v1.5 native gates (flashlight + voice module) ----
    expect(ShellAllowlist.isNativeTemplate("flashlight"), "flashlight is native template");
    expect(ShellAllowlist.isNativeTemplate("voice_mode"), "voice_mode is native template");
    expect(!ShellAllowlist.isNativeTemplate("battery"), "battery is not native template");
    ShellAllowlist.NativeGate tOn = ShellAllowlist.checkNative("flashlight", List.of("on"));
    expect(tOn.allowed && "torch_on".equals(tOn.op), "flashlight on -> torch_on");
    ShellAllowlist.NativeGate tOff = ShellAllowlist.checkNative("flashlight", List.of("off"));
    expect(tOff.allowed && "torch_off".equals(tOff.op), "flashlight off -> torch_off");
    expect(!ShellAllowlist.checkNative("flashlight", List.of("toggle")).allowed, "flashlight toggle refused");
    expect(!ShellAllowlist.checkNative("flashlight", List.of()).allowed, "flashlight no-arg refused");
    ShellAllowlist.NativeGate tSt = ShellAllowlist.checkNative("flashlight_status", List.of());
    expect(tSt.allowed && "torch_status".equals(tSt.op), "flashlight_status -> torch_status");
    expect(!ShellAllowlist.checkNative("flashlight_status", List.of("x")).allowed, "flashlight_status arg refused");
    ShellAllowlist.NativeGate vT = ShellAllowlist.checkNative("voice_mode", List.of("toggle"));
    expect(vT.allowed && "voice_toggle".equals(vT.op), "voice_mode toggle -> voice_toggle");
    expect(ShellAllowlist.isNativeTemplate("unlock"), "unlock is native template");
    ShellAllowlist.NativeGate unOk = ShellAllowlist.checkNative("unlock", List.of());
    expect(unOk.allowed && "unlock".equals(unOk.op), "unlock no-arg -> unlock op");
    expect(!ShellAllowlist.checkNative("unlock", List.of("x")).allowed, "unlock arg refused");
    expect(ShellAllowlist.checkNative("voice_mode", List.of("on")).allowed, "voice_mode on allowed");
    expect(ShellAllowlist.checkNative("voice_mode", List.of("off")).allowed, "voice_mode off allowed");
    expect(!ShellAllowlist.checkNative("voice_mode", List.of("now")).allowed, "voice_mode bad arg refused");

    // ---- v1.50 voice_call direct payload gate ----
    expect(ShellAllowlist.isNativeTemplate("voice_call"), "voice_call is native template");
    ShellAllowlist.NativeGate vcNone = ShellAllowlist.checkNative("voice_call", List.of());
    expect(vcNone.allowed && "voice_call".equals(vcNone.op) && vcNone.arg == null, "voice_call no-arg allowed with null arg (legacy marker fallback)");
    ShellAllowlist.NativeGate vcPayload = ShellAllowlist.checkNative("voice_call",
        List.of("Time", "to", "head", "out", "for", "the", "office."));
    expect(vcPayload.allowed && "voice_call".equals(vcPayload.op)
        && "Time to head out for the office.".equals(vcPayload.arg), "voice_call phrase args allowed and joined with single spaces");
    ShellAllowlist.NativeGate vcPhrase = ShellAllowlist.checkNative("voice_call",
        List.of("Time to head out", "for the office."));
    expect(vcPhrase.allowed && "Time to head out for the office.".equals(vcPhrase.arg), "voice_call quoted phrase args joined correctly");
    expect(!ShellAllowlist.checkNative("voice_call", List.of("don't")).allowed, "voice_call banned character (apostrophe) refused");
    expect(!ShellAllowlist.checkNative("voice_call", List.of("say \"hi\"")).allowed, "voice_call banned character (double quote) refused");
    expect(!ShellAllowlist.checkNative("voice_call", List.of("back\\slash")).allowed, "voice_call banned character (backslash) refused");
    java.util.List<String> vcLong = new java.util.ArrayList<>();
    for (int i = 0; i < 9; i++) vcLong.add("x".repeat(250));
    expect(!ShellAllowlist.checkNative("voice_call", vcLong).allowed, "voice_call joined payload over 2000 chars refused");
    expect(!ShellAllowlist.checkNative("voice_call", List.of("x".repeat(257))).allowed, "voice_call single arg over 256 chars refused");

    // ---- v1.5.1 Galaxy Buds plugin routing gates ----
    // ---- v1.35 routine_fire + sound_set gates ----
    expect(ShellAllowlist.isNativeTemplate("routine_fire"), "routine_fire is native template");
    expect(ShellAllowlist.isNativeTemplate("sound_set"), "sound_set is native template");
    for (String k : new String[]{"sleep","home","away","morning","theater","driving","exercise","work","relax","before_bed","commute_home","commute_work","meeting","power_standard","power_max"}) {
        ShellAllowlist.NativeGate rg = ShellAllowlist.checkNative("routine_fire", List.of(k));
        expect(rg.allowed && "routine_fire".equals(rg.op) && k.equals(rg.arg), "routine_fire " + k + " allowed");
    }
    expect(!ShellAllowlist.checkNative("routine_fire", List.of("night")).allowed, "routine_fire legacy night key refused");
    // v1.49.0: status_full removed entirely — the allowlist refuses
    // it and the RoutineFirer registry no longer knows the key, so a
    // fire attempt fails typed (unknown_key), never fires.
    expect(!ShellAllowlist.checkNative("routine_fire", List.of("status_full")).allowed, "v1.49 gate: routine_fire status_full refused");
    expect(!RoutineFirer.isKey("status_full"), "v1.49 registry: status_full is not a RoutineFirer key");
    expect(RoutineFirer.isKey("home") && RoutineFirer.isKey("power_max"), "v1.49 registry: remaining keys still registered");
    expect(!ShellAllowlist.checkNative("routine_fire", List.of("bogus")).allowed, "routine_fire bogus key refused");
    expect(!ShellAllowlist.checkNative("routine_fire", List.of()).allowed, "routine_fire no-arg refused");
    expect(!ShellAllowlist.checkNative("routine_fire", List.of("sleep", "home")).allowed, "routine_fire two-arg refused");
    expect(!ShellAllowlist.checkNative("routine_fire", List.of("Sleep")).allowed, "routine_fire case-sensitive refused");
    for (String m : new String[]{"sound","vibrate","mute"}) {
        ShellAllowlist.NativeGate sg = ShellAllowlist.checkNative("sound_set", List.of(m));
        expect(sg.allowed && "sound_set".equals(sg.op) && m.equals(sg.arg), "sound_set " + m + " allowed");
    }
    expect(!ShellAllowlist.checkNative("sound_set", List.of("loud")).allowed, "sound_set bad mode refused");
    expect(!ShellAllowlist.checkNative("sound_set", List.of()).allowed, "sound_set no-arg refused");
    expect(ShellAllowlist.isNativeTemplate("buds_status"), "buds_status is native template");
    expect(ShellAllowlist.isNativeTemplate("buds_noise"), "buds_noise is native template");
    ShellAllowlist.NativeGate bSt = ShellAllowlist.checkNative("buds_status", List.of());
    expect(bSt.allowed && "buds_status".equals(bSt.op), "buds_status -> buds_status");
    expect(!ShellAllowlist.checkNative("buds_status", List.of("x")).allowed, "buds_status arg refused");
    ShellAllowlist.NativeGate bUp = ShellAllowlist.checkNative("buds_volume", List.of("up"));
    expect(bUp.allowed && "buds_vol_up".equals(bUp.op), "buds_volume up -> buds_vol_up");
    ShellAllowlist.NativeGate bDn = ShellAllowlist.checkNative("buds_volume", List.of("down"));
    expect(bDn.allowed && "buds_vol_down".equals(bDn.op), "buds_volume down -> buds_vol_down");
    expect(!ShellAllowlist.checkNative("buds_volume", List.of("raise")).allowed, "buds_volume raise refused (vocabulary is up|down)");
    ShellAllowlist.NativeGate bSet = ShellAllowlist.checkNative("buds_volume_set", List.of("50"));
    expect(bSet.allowed && "buds_vol_set".equals(bSet.op) && "50".equals(bSet.arg), "buds_volume_set 50 op+arg");
    expect(ShellAllowlist.checkNative("buds_volume_set", List.of("0")).allowed, "buds_volume_set 0 allowed");
    expect(ShellAllowlist.checkNative("buds_volume_set", List.of("100")).allowed, "buds_volume_set 100 allowed");
    expect(!ShellAllowlist.checkNative("buds_volume_set", List.of("101")).allowed, "buds_volume_set 101 refused");
    expect(!ShellAllowlist.checkNative("buds_volume_set", List.of("-5")).allowed, "buds_volume_set -5 refused");
    ShellAllowlist.NativeGate bAnc = ShellAllowlist.checkNative("buds_noise", List.of("anc"));
    expect(bAnc.allowed && "buds_noise".equals(bAnc.op) && "anc".equals(bAnc.arg), "buds_noise anc op+arg");
    expect(ShellAllowlist.checkNative("buds_noise", List.of("ambient")).allowed, "buds_noise ambient allowed");
    expect(ShellAllowlist.checkNative("buds_noise", List.of("off")).allowed, "buds_noise off allowed");
    expect(ShellAllowlist.checkNative("buds_noise", List.of("adaptive")).allowed, "buds_noise adaptive allowed (plugin refuses per-model)");
    expect(!ShellAllowlist.checkNative("buds_noise", List.of("loud")).allowed, "buds_noise bad mode refused");
    expect(!ShellAllowlist.checkNative("buds_noise", List.of("anc; reboot")).allowed, "buds_noise injection refused");
    ShellAllowlist.NativeGate bAmb = ShellAllowlist.checkNative("buds_ambient_volume", List.of("3"));
    expect(bAmb.allowed && "buds_ambvol".equals(bAmb.op) && "3".equals(bAmb.arg), "buds_ambient_volume 3 op+arg");
    expect(!ShellAllowlist.checkNative("buds_ambient_volume", List.of("0")).allowed, "buds_ambient_volume 0 refused");
    expect(!ShellAllowlist.checkNative("buds_ambient_volume", List.of("6")).allowed, "buds_ambient_volume 6 refused");
    ShellAllowlist.NativeGate bEq = ShellAllowlist.checkNative("buds_eq", List.of("bass_boost"));
    expect(bEq.allowed && "buds_eq".equals(bEq.op) && "bass_boost".equals(bEq.arg), "buds_eq bass_boost op+arg");
    expect(ShellAllowlist.checkNative("buds_eq", List.of("off")).allowed, "buds_eq off allowed");
    expect(!ShellAllowlist.checkNative("buds_eq", List.of("bass-boost")).allowed, "buds_eq hyphen form refused (underscore vocabulary)");
    expect(!ShellAllowlist.checkNative("buds_eq", List.of("loud")).allowed, "buds_eq bad preset refused");
    ShellAllowlist.NativeGate bLock = ShellAllowlist.checkNative("buds_touch_lock", List.of("on"));
    expect(bLock.allowed && "buds_lock".equals(bLock.op) && "on".equals(bLock.arg), "buds_touch_lock on op+arg");
    expect(!ShellAllowlist.checkNative("buds_touch_lock", List.of("yes")).allowed, "buds_touch_lock yes refused");

    // ---- v1.13: wear_install_face (dedicated validator) ----
    // Its slots are typed values (label / https URL / sha256), never
    // shell text, so the URL legitimately carries characters the
    // shared hygiene() bans for shell args ('?', '&', '=').
    expect(ShellAllowlist.isNativeTemplate("wear_install_face"), "wear_install_face is native template");
    String wSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    ShellAllowlist.NativeGate wOk = ShellAllowlist.checkNative("wear_install_face",
            List.of("swiss-army-v6.2", "https://muse.example.com/faces/swiss.apk?sig=abc&x=1", wSha));
    expect(wOk.allowed && "wear_install".equals(wOk.op)
            && wOk.args != null && wOk.args.length == 3
            && "swiss-army-v6.2".equals(wOk.args[0])
            && wSha.equals(wOk.args[2]), "wear_install_face valid job allowed (op+args)");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a.apk", "xyz")).allowed,
            "wear_install_face bad sha refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a.apk", wSha.toUpperCase())).allowed,
            "wear_install_face uppercase sha refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "http://h.example/a.apk", wSha)).allowed,
            "wear_install_face http refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("Swiss Army", "https://h.example/a.apk", wSha)).allowed,
            "wear_install_face label with space refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a.apk")).allowed,
            "wear_install_face 2 args refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a.apk", wSha, "extra")).allowed,
            "wear_install_face 4 args refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://user@h.example/a.apk", wSha)).allowed,
            "wear_install_face userinfo refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a b.apk", wSha)).allowed,
            "wear_install_face url with space refused");
    expect(!ShellAllowlist.checkNative("wear_install_face",
            List.of("label", "https://h.example/a.apk\";reboot", wSha)).allowed,
            "wear_install_face url injection refused");

    // v1.21 self_update gate: <url> <sha256>; https anywhere, http
    // ONLY to the box tailnet host; args ride NativeGate.args.
    ShellAllowlist.NativeGate uOk = ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk", wSha));
    expect(uOk.allowed && "self_update".equals(uOk.op)
            && uOk.args != null && uOk.args.length == 2
            && "https://h.example/da.apk".equals(uOk.args[0])
            && wSha.equals(uOk.args[1]), "self_update https allowed (op+args)");
    ShellAllowlist.NativeGate uBox = ShellAllowlist.checkNative("self_update",
            List.of("http://100.85.53.70:8795/da.apk", wSha));
    expect(uBox.allowed && "self_update".equals(uBox.op),
            "self_update http to box allowed");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("http://h.example/da.apk", wSha)).allowed,
            "self_update http elsewhere refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("http://100.85.53.71/da.apk", wSha)).allowed,
            "self_update http to box-lookalike refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk", "xyz")).allowed,
            "self_update bad sha refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk", wSha.toUpperCase())).allowed,
            "self_update uppercase sha refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk")).allowed,
            "self_update 1 arg refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk", wSha, "extra")).allowed,
            "self_update 3 args refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://user@h.example/da.apk", wSha)).allowed,
            "self_update userinfo refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/a b.apk", wSha)).allowed,
            "self_update url with space refused");
    expect(!ShellAllowlist.checkNative("self_update",
            List.of("https://h.example/da.apk\";reboot", wSha)).allowed,
            "self_update url injection refused");
    expect(ShellAllowlist.isNativeTemplate("self_update"),
            "self_update is a native template");

    // ---- v1.24: files_* gates (dedicated validator, FilePlan tables) ----
    expect(ShellAllowlist.isNativeTemplate("files_list"), "files_list is native template");
    expect(ShellAllowlist.isNativeTemplate("files_organize"), "files_organize is native template");
    ShellAllowlist.NativeGate fAcc = ShellAllowlist.checkNative("files_access", List.of());
    expect(fAcc.allowed && "files_access".equals(fAcc.op), "files_access no args");
    expect(!ShellAllowlist.checkNative("files_access", List.of("x")).allowed, "files_access arg refused");
    expect(ShellAllowlist.checkNative("files_summary", List.of()).allowed, "files_summary no args");
    ShellAllowlist.NativeGate fList = ShellAllowlist.checkNative("files_list", List.of("download"));
    expect(fList.allowed && fList.args != null && fList.args.length == 2
            && "download".equals(fList.args[0]) && "".equals(fList.args[1]), "files_list folder only");
    ShellAllowlist.NativeGate fList2 = ShellAllowlist.checkNative("files_list", List.of("download", "40"));
    expect(fList2.allowed && "40".equals(fList2.args[1]), "files_list with offset");
    expect(!ShellAllowlist.checkNative("files_list", List.of("download", "-1")).allowed, "files_list negative offset refused");
    expect(!ShellAllowlist.checkNative("files_list", List.of("download", "x")).allowed, "files_list bad offset refused");
    expect(!ShellAllowlist.checkNative("files_list", List.of("/storage/emulated/0/Download")).allowed, "files_list path refused (token only)");
    expect(!ShellAllowlist.checkNative("files_list", List.of("secrets")).allowed, "files_list bad folder refused");
    expect(!ShellAllowlist.checkNative("files_list", List.of()).allowed, "files_list no args refused");
    // Names ride as word args joined with single spaces (typed values).
    ShellAllowlist.NativeGate fHash = ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "My", "Report", "2026.pdf"));
    expect(fHash.allowed && fHash.args != null && "My Report 2026.pdf".equals(fHash.args[1]), "files_hash name joined");
    expect(ShellAllowlist.checkNative("files_hash",
            List.of("download", "plain.pdf")).allowed, "files_hash one-word name");
    expect(!ShellAllowlist.checkNative("files_hash",
            List.of("download", "../secret.txt")).allowed, "files_hash parent ref refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "a/b.txt")).allowed, "files_hash separator refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            List.of("download", ".hidden")).allowed, "files_hash dotfile refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            List.of("download")).allowed, "files_hash no name refused");
    ShellAllowlist.NativeGate fTrash = ShellAllowlist.checkNative("files_trash",
            Arrays.asList("download", "old", "installer.apk"));
    expect(fTrash.allowed && "old installer.apk".equals(fTrash.args[1]), "files_trash name joined");
    ShellAllowlist.NativeGate fMove = ShellAllowlist.checkNative("files_move",
            Arrays.asList("download", "documents", "My", "File.pdf"));
    expect(fMove.allowed && fMove.args != null && fMove.args.length == 3
            && "documents".equals(fMove.args[1]) && "My File.pdf".equals(fMove.args[2]), "files_move slots");
    expect(!ShellAllowlist.checkNative("files_move",
            Arrays.asList("download", "download", "x.pdf")).allowed, "files_move same folder refused");
    expect(!ShellAllowlist.checkNative("files_move",
            Arrays.asList("download", "trash", "x.pdf")).allowed, "files_move to trash refused (use files_trash)");
    expect(!ShellAllowlist.checkNative("files_move",
            Arrays.asList("download", "documents")).allowed, "files_move no name refused");
    expect(ShellAllowlist.checkNative("files_organize", List.of("download")).allowed, "files_organize download");
    expect(!ShellAllowlist.checkNative("files_organize", List.of()).allowed, "files_organize no args refused");
    expect(!ShellAllowlist.checkNative("files_rm", List.of("download", "x.pdf")).allowed, "files_rm unknown refused (no delete template exists)");

    // ---- v1.36: files_list subfolders + files_get fetch ----
    expect(ShellAllowlist.isNativeTemplate("files_get"), "files_get is native template");
    ShellAllowlist.NativeGate fSub = ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "Instagram"));
    expect(fSub.allowed && fSub.args != null && fSub.args.length == 3
            && "pictures".equals(fSub.args[0]) && "".equals(fSub.args[1])
            && "Instagram".equals(fSub.args[2]), "files_list one subfolder");
    ShellAllowlist.NativeGate fSub2 = ShellAllowlist.checkNative("files_list",
            Arrays.asList("dcim", "::", "Camera", "RAW", "40"));
    expect(fSub2.allowed && fSub2.args.length == 4 && "40".equals(fSub2.args[1])
            && "Camera".equals(fSub2.args[2]) && "RAW".equals(fSub2.args[3]),
            "files_list nested subfolders with offset");
    ShellAllowlist.NativeGate fSubNum = ShellAllowlist.checkNative("files_list",
            Arrays.asList("dcim", "::", "2024", "0"));
    expect(fSubNum.allowed && fSubNum.args.length == 3 && "2024".equals(fSubNum.args[2])
            && "0".equals(fSubNum.args[1]), "files_list numeric subfolder with explicit offset");
    ShellAllowlist.NativeGate fSubNumBare = ShellAllowlist.checkNative("files_list",
            Arrays.asList("dcim", "::", "2024"));
    expect(fSubNumBare.allowed && fSubNumBare.args.length == 3
            && "2024".equals(fSubNumBare.args[2]) && "".equals(fSubNumBare.args[1]),
            "files_list numeric subfolder bare");
    expect(!ShellAllowlist.checkNative("files_list", List.of("pictures", "Instagram")).allowed,
            "files_list bare segment refused (needs :: marker)");
    expect(!ShellAllowlist.checkNative("files_list", List.of("pictures", "::")).allowed,
            "files_list :: without segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "..")).allowed,
            "files_list parent-ref segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "../DCIM")).allowed,
            "files_list traversal segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "a/b")).allowed,
            "files_list separator segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", ".thumbnails")).allowed,
            "files_list dotfile segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "/storage/emulated/0/DCIM")).allowed,
            "files_list absolute-path segment refused");
    expect(!ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "a", "b", "c", "d", "e")).allowed,
            "files_list depth 5 refused");
    expect(ShellAllowlist.checkNative("files_list",
            Arrays.asList("pictures", "::", "a", "b", "c", "d")).allowed,
            "files_list depth 4 allowed");
    ShellAllowlist.NativeGate fGet = ShellAllowlist.checkNative("files_get",
            List.of("pictures", "statsfm-share-1773774140659.png"));
    expect(fGet.allowed && fGet.args != null && fGet.args.length == 2
            && "statsfm-share-1773774140659.png".equals(fGet.args[1]), "files_get root image");
    ShellAllowlist.NativeGate fGetSub = ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", "Instagram", "::", "my", "photo.jpg"));
    expect(fGetSub.allowed && fGetSub.args.length == 3
            && "my photo.jpg".equals(fGetSub.args[1])
            && "Instagram".equals(fGetSub.args[2]), "files_get subfolder + joined name");
    ShellAllowlist.NativeGate fGetDeep = ShellAllowlist.checkNative("files_get",
            Arrays.asList("dcim", "Camera", "RAW", "::", "IMG_0001.webp"));
    expect(fGetDeep.allowed && fGetDeep.args.length == 4
            && "RAW".equals(fGetDeep.args[3]), "files_get nested subfolders");
    expect(!ShellAllowlist.checkNative("files_get", List.of("download", "report.pdf")).allowed,
            "files_get pdf refused (not an image)");
    expect(!ShellAllowlist.checkNative("files_get", List.of("download", "notes.txt")).allowed,
            "files_get txt refused (not an image)");
    expect(!ShellAllowlist.checkNative("files_get", List.of("pictures", "clip.mp4")).allowed,
            "files_get video refused (not a still image)");
    expect(!ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", "..", "::", "x.png")).allowed,
            "files_get traversal segment refused");
    expect(!ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", "a/b", "::", "x.png")).allowed,
            "files_get separator segment refused");
    expect(!ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", "::", "../x.png")).allowed,
            "files_get parent-ref name refused");
    expect(!ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", ".hidden.png")).allowed,
            "files_get dotfile name refused");
    expect(!ShellAllowlist.checkNative("files_get",
            Arrays.asList("pictures", "Instagram", "::")).allowed,
            "files_get separator without name refused");
    expect(!ShellAllowlist.checkNative("files_get", List.of("pictures")).allowed,
            "files_get no name refused");
    expect(!ShellAllowlist.checkNative("files_get", List.of("secrets", "x.png")).allowed,
            "files_get bad folder refused");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.imageExtOk("a.JPG"),
            "FilePlan imageExtOk case-insensitive");
    expect(!com.jonathancruzate.metamusedeviceassistance.FilePlan.imageExtOk("a.heic"),
            "FilePlan imageExtOk heic refused");
    expect("/storage/emulated/0/Pictures/Instagram".equals(
            com.jonathancruzate.metamusedeviceassistance.FilePlan.subPath(
                    "pictures", new String[]{"Instagram"})),
            "FilePlan subPath resolves inside base");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.subPath(
            "pictures", new String[]{".."}) == null,
            "FilePlan subPath traversal null");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.subPath(
            "pictures", new String[]{"a", "b", "c", "d", "e"}) == null,
            "FilePlan subPath depth null");
    // FilePlan filing rules, exercised directly.
    expect("Images".equals(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor("photo.JPG")), "category jpg -> Images");
    expect("Documents".equals(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor("report.pdf")), "category pdf -> Documents");
    expect("APKs".equals(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor("app.apk")), "category apk -> APKs");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor("movie.crdownload") == null, "category crdownload -> none");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor("mystery.xyz") == null, "category unknown -> none");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.categoryFor(".hidden.pdf") == null, "category dotfile -> none");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.folderOk("download"), "FilePlan download token");
    expect(!com.jonathancruzate.metamusedeviceassistance.FilePlan.folderOk("android"), "FilePlan android token refused");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.nameOk("a b.pdf"), "FilePlan name with space ok");
    expect(!com.jonathancruzate.metamusedeviceassistance.FilePlan.nameOk(".."), "FilePlan dotdot refused");

    // ---- v1.51.2: files_hash / files_trash / files_move subfolders ----
    ShellAllowlist.NativeGate fHashSub = ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "APKs", "::", "old.apk"));
    expect(fHashSub.allowed && fHashSub.args != null && fHashSub.args.length == 3
            && "old.apk".equals(fHashSub.args[1]) && "APKs".equals(fHashSub.args[2]),
            "files_hash get-style subfolder");
    ShellAllowlist.NativeGate fHashSub2 = ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "::", "APKs", "::", "old installer.apk"));
    expect(fHashSub2.allowed && fHashSub2.args.length == 3
            && "old installer.apk".equals(fHashSub2.args[1]) && "APKs".equals(fHashSub2.args[2]),
            "files_hash list-style subfolder with joined name");
    expect(!ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "::", "APKs", "old.apk")).allowed,
            "files_hash list-style without name separator refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "..", "::", "x.apk")).allowed,
            "files_hash traversal segment refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "a/b", "::", "x.apk")).allowed,
            "files_hash separator segment refused");
    expect(!ShellAllowlist.checkNative("files_hash",
            Arrays.asList("download", "APKs", "::", "Google Passwords.csv")).allowed,
            "files_hash credential-pattern refused");
    expect(!ShellAllowlist.checkNative("files_trash",
            Arrays.asList("documents", "::", "github-recovery-codes.txt")).allowed,
            "files_trash recovery name in segment position is not a target");
    ShellAllowlist.NativeGate fTrashSub = ShellAllowlist.checkNative("files_trash",
            Arrays.asList("download", "APKs", "::", "old.apk"));
    expect(fTrashSub.allowed && "old.apk".equals(fTrashSub.args[1])
            && "APKs".equals(fTrashSub.args[2]), "files_trash get-style subfolder");
    expect(!ShellAllowlist.checkNative("files_trash",
            Arrays.asList("download", "APKs", "::", "my passwords.txt")).allowed,
            "files_trash credential-pattern refused");
    ShellAllowlist.NativeGate fMoveSub = ShellAllowlist.checkNative("files_move",
            Arrays.asList("download", "documents", "APKs", "::", "x.pdf"));
    expect(fMoveSub.allowed && fMoveSub.args.length == 4
            && "x.pdf".equals(fMoveSub.args[2]) && "APKs".equals(fMoveSub.args[3]),
            "files_move get-style source subfolder");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.isCredentialPattern("Google Passwords.csv"),
            "FilePlan credential password");
    expect(com.jonathancruzate.metamusedeviceassistance.FilePlan.isCredentialPattern("github-recovery-codes.txt"),
            "FilePlan credential recovery");
    expect(!com.jonathancruzate.metamusedeviceassistance.FilePlan.isCredentialPattern("old.apk"),
            "FilePlan non-credential apk");

    // ---- v1.25: screen_* gates ----
    expect(ShellAllowlist.isNativeTemplate("screen_shot"), "screen_shot is native template");
    expect(ShellAllowlist.isNativeTemplate("screen_find_tap"), "screen_find_tap is native template");
    expect(!ShellAllowlist.isNativeTemplate("screen_record"), "screen_record is NOT a template");
    expect(ShellAllowlist.checkNative("screen_status", List.of()).allowed, "screen_status no args");
    expect(!ShellAllowlist.checkNative("screen_status", List.of("x")).allowed, "screen_status arg refused");
    expect(ShellAllowlist.checkNative("screen_shot", List.of()).allowed, "screen_shot no args");
    expect(ShellAllowlist.checkNative("screen_start", List.of()).allowed, "screen_start no args");
    expect(ShellAllowlist.checkNative("screen_stop", List.of()).allowed, "screen_stop no args");
    expect(!ShellAllowlist.checkNative("screen_shot", List.of("now")).allowed, "screen_shot arg refused");

    ShellAllowlist.NativeGate tap = ShellAllowlist.checkNative("screen_tap", List.of("500", "250"));
    expect(tap.allowed && tap.args != null && tap.args.length == 2
            && "500".equals(tap.args[0]) && "250".equals(tap.args[1]), "screen_tap coords");
    expect(ShellAllowlist.checkNative("screen_tap", List.of("0", "1000")).allowed, "screen_tap corners ok");
    expect(!ShellAllowlist.checkNative("screen_tap", List.of("1001", "0")).allowed, "screen_tap >1000 refused");
    expect(!ShellAllowlist.checkNative("screen_tap", List.of("-1", "0")).allowed, "screen_tap negative refused");
    expect(!ShellAllowlist.checkNative("screen_tap", List.of("50.5", "0")).allowed, "screen_tap decimal refused");
    expect(!ShellAllowlist.checkNative("screen_tap", List.of("500")).allowed, "screen_tap one arg refused");
    expect(!ShellAllowlist.checkNative("screen_tap", List.of("500", "250", "9")).allowed, "screen_tap extra arg refused");

    ShellAllowlist.NativeGate sw = ShellAllowlist.checkNative("screen_swipe",
            List.of("500", "800", "500", "200", "300"));
    expect(sw.allowed && sw.args != null && sw.args.length == 5 && "300".equals(sw.args[4]), "screen_swipe full");
    expect(ShellAllowlist.checkNative("screen_swipe", List.of("0", "0", "1000", "1000", "2000")).allowed, "screen_swipe max ms ok");
    expect(!ShellAllowlist.checkNative("screen_swipe", List.of("0", "0", "1000", "1000", "2001")).allowed, "screen_swipe ms>2000 refused");
    expect(!ShellAllowlist.checkNative("screen_swipe", List.of("0", "0", "1000", "1000", "49")).allowed, "screen_swipe ms<50 refused");
    expect(!ShellAllowlist.checkNative("screen_swipe", List.of("0", "0", "1000", "1000")).allowed, "screen_swipe missing ms refused");

    expect(ShellAllowlist.checkNative("screen_key", List.of("back")).allowed, "screen_key back");
    expect(ShellAllowlist.checkNative("screen_key", List.of("quick_settings")).allowed, "screen_key quick_settings");
    expect(ShellAllowlist.checkNative("screen_key", List.of("lock")).allowed, "screen_key lock");
    expect(!ShellAllowlist.checkNative("screen_key", List.of("power")).allowed, "screen_key power refused");
    expect(!ShellAllowlist.checkNative("screen_key", List.of("BACK")).allowed, "screen_key case refused");
    expect(!ShellAllowlist.checkNative("screen_key", List.of()).allowed, "screen_key no arg refused");

    ShellAllowlist.NativeGate txt = ShellAllowlist.checkNative("screen_text",
            Arrays.asList("hello", "there", "world"));
    expect(txt.allowed && "hello there world".equals(txt.arg), "screen_text words joined");
    expect(ShellAllowlist.checkNative("screen_text",
            List.of("it's", "5:30!")).allowed, "screen_text punctuation ok");
    expect(!ShellAllowlist.checkNative("screen_text", List.of()).allowed, "screen_text empty refused");
    char[] bigChars = new char[257];
    java.util.Arrays.fill(bigChars, 'a');
    expect(!ShellAllowlist.checkNative("screen_text",
            List.of(new String(bigChars))).allowed, "screen_text arg over 256 refused");
    List<String> manyWords = new java.util.ArrayList<>();
    for (int i = 0; i < 30; i++) {
      StringBuilder w = new StringBuilder();
      for (int j = 0; j < 40; j++) w.append('b');
      manyWords.add(w.toString());
    }
    expect(!ShellAllowlist.checkNative("screen_text", manyWords).allowed, "screen_text joined over 1000 refused");

    ShellAllowlist.NativeGate find = ShellAllowlist.checkNative("screen_find_tap",
            Arrays.asList("Add", "to", "cart"));
    expect(find.allowed && "Add to cart".equals(find.arg), "screen_find_tap label joined");
    expect(!ShellAllowlist.checkNative("screen_find_tap", List.of()).allowed, "screen_find_tap empty refused");

    // ---- Duo templates after the v1.31.0 plugin extraction ----
    // duo_panels_on is DELETED at both gates: the DUO-DE alpha
    // two-panel prop stays OFF (Jonathan's standing order) and no
    // host template may set it. duo_panels_get moved from a shell
    // template to a NATIVE op routed to the Duo Companion plugin,
    // which reads the prop read-only.
    expect(!ShellAllowlist.check("duo_panels_on", List.of()).allowed, "duo_panels_on refused at shell gate (deleted v1.31.0)");
    expect(!ShellAllowlist.checkNative("duo_panels_on", List.of()).allowed, "duo_panels_on refused at native gate (deleted v1.31.0)");
    expect(!ShellAllowlist.check("duo_panels_get", List.of()).allowed, "duo_panels_get refused at shell gate (native since v1.31.0)");
    expect(ShellAllowlist.isNativeTemplate("duo_panels_get"), "duo_panels_get is native (v1.31.0)");
    ShellAllowlist.NativeGate dpGet = ShellAllowlist.checkNative("duo_panels_get", List.of());
    expect(dpGet.allowed && "duo_panels_get".equals(dpGet.op), "duo_panels_get native gate");
    expect(!ShellAllowlist.checkNative("duo_panels_get", List.of("ro.build.id")).allowed, "duo_panels_get arg refused (no property smuggling)");
    expect(!ShellAllowlist.check("duo_shizuku_status", List.of()).allowed, "duo_shizuku_status refused at shell gate (native since v1.57.2)");
    expect(ShellAllowlist.isNativeTemplate("duo_shizuku_status"), "duo_shizuku_status is native (v1.57.2)");
    ShellAllowlist.NativeGate dsStatus = ShellAllowlist.checkNative("duo_shizuku_status", List.of());
    expect(dsStatus.allowed && "duo_shizuku_status".equals(dsStatus.op), "duo_shizuku_status native gate");
    expect(!ShellAllowlist.checkNative("duo_shizuku_status", List.of("extra")).allowed, "duo_shizuku_status arg refused (takes no args)");

    // ---- v1.29 Duo debug mode templates ----
    // Native (on-device) fixed ops: the template name is the whole
    // instruction, zero args, and they have NO shell form at all.
    // Since v1.31.0 they route to the Duo Companion plugin.
    expect(ShellAllowlist.isNativeTemplate("duo_debug_on"), "duo_debug_on is native (v1.29)");
    expect(ShellAllowlist.isNativeTemplate("duo_debug_off"), "duo_debug_off is native (v1.29)");
    expect(ShellAllowlist.isNativeTemplate("duo_debug_get"), "duo_debug_get is native (v1.29)");
    ShellAllowlist.NativeGate ddOn = ShellAllowlist.checkNative("duo_debug_on", List.of());
    expect(ddOn.allowed && "duo_debug_on".equals(ddOn.op), "duo_debug_on gate");
    ShellAllowlist.NativeGate ddOff = ShellAllowlist.checkNative("duo_debug_off", List.of());
    expect(ddOff.allowed && "duo_debug_off".equals(ddOff.op), "duo_debug_off gate");
    ShellAllowlist.NativeGate ddGet = ShellAllowlist.checkNative("duo_debug_get", List.of());
    expect(ddGet.allowed && "duo_debug_get".equals(ddGet.op), "duo_debug_get gate");
    expect(!ShellAllowlist.checkNative("duo_debug_on", List.of("true")).allowed, "duo_debug_on arg refused (fixed template)");
    expect(!ShellAllowlist.checkNative("duo_debug_off", List.of("now")).allowed, "duo_debug_off arg refused (fixed template)");
    expect(!ShellAllowlist.checkNative("duo_debug_get", List.of("duo_debug")).allowed, "duo_debug_get arg refused (no key smuggling)");
    expect(!ShellAllowlist.check("duo_debug_on", List.of()).allowed, "duo_debug_on has no shell form");
    expect(!ShellAllowlist.check("duo_debug_get", List.of()).allowed, "duo_debug_get has no shell form");
    expect(ShellAllowlist.isNativeTemplate("voicemail_export"), "voicemail_export is native (v1.30)");
    ShellAllowlist.NativeGate vmExp = ShellAllowlist.checkNative("voicemail_export", List.of());
    expect(vmExp.allowed && "voicemail_export".equals(vmExp.op), "voicemail_export gate");
    expect(!ShellAllowlist.checkNative("voicemail_export", List.of("x")).allowed, "voicemail_export arg refused (fixed template)");
    expect(!ShellAllowlist.check("voicemail_export", List.of()).allowed, "voicemail_export has no shell form");

    // ---- v1.56.0 Muse Timeline plugin templates ----
    // Native fixed ops routed by TimelineRouter to the Muse
    // Timeline plugin; timeline_* (export sync) and place_*
    // (recording/search) never alias, and none has a shell form.
    String[] tlFixed = {"timeline_status", "timeline_export", "timeline_upload",
            "timeline_sync", "place_status", "place_places", "place_current",
            "place_test_webhook", "place_export", "place_start", "place_stop",
            "app_status", "merged_status"};
    for (String op : tlFixed) {
        expect(ShellAllowlist.isNativeTemplate(op), op + " is native (v1.56.0)");
        ShellAllowlist.NativeGate tlG = ShellAllowlist.checkNative(op, List.of());
        expect(tlG.allowed && op.equals(tlG.op) && tlG.arg == null, op + " gate");
        expect(!ShellAllowlist.checkNative(op, List.of("x")).allowed, op + " arg refused (fixed template)");
        expect(!ShellAllowlist.check(op, List.of()).allowed, op + " has no shell form");
    }
    ShellAllowlist.NativeGate tlDay = ShellAllowlist.checkNative("place_day", List.of());
    expect(tlDay.allowed && tlDay.arg == null, "place_day no-arg gate");
    ShellAllowlist.NativeGate tlDayD = ShellAllowlist.checkNative("place_day", List.of("2026-12-16"));
    expect(tlDayD.allowed && "2026-12-16".equals(tlDayD.arg), "place_day date gate");
    expect(!ShellAllowlist.checkNative("place_day", List.of("16-12-2026")).allowed, "place_day bad date refused");
    expect(!ShellAllowlist.checkNative("place_day", List.of("2026-12-16", "x")).allowed, "place_day extra arg refused");
    ShellAllowlist.NativeGate tlRange = ShellAllowlist.checkNative("place_range",
            List.of("2026-12-01", "2026-12-16"));
    expect(tlRange.allowed && "2026-12-01 2026-12-16".equals(tlRange.arg), "place_range gate joins dates");
    expect(!ShellAllowlist.checkNative("place_range", List.of("2026-12-01")).allowed, "place_range one date refused");
    expect(!ShellAllowlist.checkNative("place_range", List.of("2026-12-01", "tomorrow")).allowed, "place_range bad date refused");
    ShellAllowlist.NativeGate tlSearch = ShellAllowlist.checkNative("place_search",
            Arrays.asList("Chelsea", "Market"));
    expect(tlSearch.allowed && "Chelsea Market".equals(tlSearch.arg), "place_search label joined");
    expect(!ShellAllowlist.checkNative("place_search", List.of()).allowed, "place_search empty refused");
    expect(!ShellAllowlist.checkNative("place_search", List.of("a`b")).allowed, "place_search backtick refused");
    ShellAllowlist.NativeGate tlAdd = ShellAllowlist.checkNative("place_add",
            Arrays.asList("Home@150"));
    expect(tlAdd.allowed && "Home@150".equals(tlAdd.arg), "place_add label+radius gate");
    ShellAllowlist.NativeGate tlAdd2 = ShellAllowlist.checkNative("place_add",
            Arrays.asList("Chelsea", "Market"));
    expect(tlAdd2.allowed && "Chelsea Market".equals(tlAdd2.arg), "place_add multiword label gate");
    expect(!ShellAllowlist.checkNative("place_add", List.of()).allowed, "place_add empty refused");
    expect(!ShellAllowlist.checkNative("place_add", List.of("Home;rm")).allowed, "place_add shell char refused");
    ShellAllowlist.NativeGate tlDel = ShellAllowlist.checkNative("place_delete", List.of("42"));
    expect(tlDel.allowed && "42".equals(tlDel.arg), "place_delete id gate");
    expect(!ShellAllowlist.checkNative("place_delete", List.of("Home")).allowed, "place_delete label refused");
    expect(!ShellAllowlist.checkNative("place_delete", List.of()).allowed, "place_delete empty refused");
    expect(!ShellAllowlist.isNativeTemplate("timeline_wipe"), "timeline_wipe is not a template");
    expect(!ShellAllowlist.checkNative("place_wipe", List.of()).allowed, "place_wipe refused (not in contract)");

    // ---- v1.27 nativized intent-shaped templates ----
    // The templates are native now (isNativeTemplate routes them),
    // gated by checkNative with the SAME validators as the shell
    // forms — which remain in check() as the BAL fallback.
    expect(ShellAllowlist.isNativeTemplate("app_launch"), "app_launch is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("nav_open"), "nav_open is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("media_play_pause"), "media_play_pause is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("media_volume"), "media_volume is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("media_volume_set"), "media_volume_set is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("media_volume_get"), "media_volume_get is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("screen_foreground"), "screen_foreground is native (v1.27)");
    expect(ShellAllowlist.isNativeTemplate("dnd_on"), "dnd_on native-first v1.27 (grant-gated at runtime)");
    expect(!ShellAllowlist.isNativeTemplate("battery"), "battery stays shell (diagnostics)");

    ShellAllowlist.NativeGate nApp = ShellAllowlist.checkNative("app_launch",
            List.of("com.google.android.apps.maps"));
    expect(nApp.allowed && "app_launch".equals(nApp.op)
            && "com.google.android.apps.maps".equals(nApp.arg), "native app_launch gate");
    expect(!ShellAllowlist.checkNative("app_launch", List.of("maps")).allowed, "native app_launch non-pkg refused");
    expect(!ShellAllowlist.checkNative("app_launch", List.of("com.x; rm -rf /")).allowed, "native app_launch injection refused");
    expect(!ShellAllowlist.checkNative("app_launch", List.of()).allowed, "native app_launch no-arg refused");

    ShellAllowlist.NativeGate nNav = ShellAllowlist.checkNative("nav_open", List.of("Astoria,Queens"));
    expect(nNav.allowed && "nav_open".equals(nNav.op)
            && "Astoria,Queens".equals(nNav.arg), "native nav_open gate");
    expect(!ShellAllowlist.checkNative("nav_open", List.of("New York")).allowed, "native nav_open space refused");
    expect(!ShellAllowlist.checkNative("nav_open", List.of("A&B")).allowed, "native nav_open amp refused");
    expect(!ShellAllowlist.checkNative("nav_open", List.of()).allowed, "native nav_open no-arg refused");

    expect(ShellAllowlist.checkNative("media_play_pause", List.of()).allowed, "native media_play_pause allowed");
    expect(!ShellAllowlist.checkNative("media_play_pause", List.of("x")).allowed, "native media_play_pause arg refused");
    expect("media_vol_raise".equals(ShellAllowlist.checkNative("media_volume", List.of("raise")).op), "native media_volume raise op");
    expect("media_vol_lower".equals(ShellAllowlist.checkNative("media_volume", List.of("lower")).op), "native media_volume lower op");
    expect(!ShellAllowlist.checkNative("media_volume", List.of("up")).allowed, "native media_volume bad dir refused");
    ShellAllowlist.NativeGate nVolSet = ShellAllowlist.checkNative("media_volume_set", List.of("7"));
    expect(nVolSet.allowed && "media_vol_set".equals(nVolSet.op) && "7".equals(nVolSet.arg), "native media_volume_set gate");
    expect(!ShellAllowlist.checkNative("media_volume_set", List.of("16")).allowed, "native media_volume_set 16 refused");
    expect(ShellAllowlist.checkNative("media_volume_get", List.of()).allowed, "native media_volume_get allowed");
    expect(ShellAllowlist.checkNative("screen_foreground", List.of()).allowed, "native screen_foreground allowed");
    expect(!ShellAllowlist.checkNative("screen_foreground", List.of("x")).allowed, "native screen_foreground arg refused");
    // v1.27 dnd: native-first (NotificationManager); the shell
    // form stays as the policy-access fallback.
    expect(ShellAllowlist.isNativeTemplate("dnd_on"), "dnd_on is native template");
    expect(ShellAllowlist.isNativeTemplate("dnd_off"), "dnd_off is native template");
    expect(ShellAllowlist.isNativeTemplate("nav_open"), "nav_open is native template");
    expect(ShellAllowlist.isNativeTemplate("app_launch"), "app_launch is native template");
    ShellAllowlist.NativeGate nDndOn = ShellAllowlist.checkNative("dnd_on", List.of());
    expect(nDndOn.allowed && "dnd_on".equals(nDndOn.op), "native dnd_on gate");
    ShellAllowlist.NativeGate nDndOff = ShellAllowlist.checkNative("dnd_off", List.of());
    expect(nDndOff.allowed && "dnd_off".equals(nDndOff.op), "native dnd_off gate");
    expect(!ShellAllowlist.checkNative("dnd_on", List.of("x")).allowed, "native dnd_on arg refused");
    expect(!ShellAllowlist.checkNative("dnd_off", List.of("x")).allowed, "native dnd_off arg refused");
    // The shell fallbacks still gate exactly as before.
    expect(ShellAllowlist.check("app_launch", List.of("com.google.android.apps.maps")).allowed, "shell fallback app_launch still gated");
    expect(ShellAllowlist.check("nav_open", List.of("Astoria")).allowed, "shell fallback nav_open still gated");
    expect(ShellAllowlist.check("screen_foreground", List.of()).allowed, "shell fallback screen_foreground still gated");

    // ---- v1.28: link_open (dedicated validator, chunked URL) ----
    // Slots are chunks of ONE https meeting URL, reassembled by
    // concatenation (the relay slices each arg at 256 chars, so a
    // >256-char URL must arrive split). The URL never becomes
    // shell text; the gate re-implements hygiene per chunk plus
    // the meeting-host allowlist.
    expect(ShellAllowlist.isNativeTemplate("link_open"), "link_open is native template");
    String zoomUrl = "https://zoom.us/j/91561286454?pwd=d444bk2267E66lq8lTHaG4Yabw1tvq.1";
    ShellAllowlist.NativeGate lZoom = ShellAllowlist.checkNative("link_open", List.of(zoomUrl));
    expect(lZoom.allowed && "link_open".equals(lZoom.op) && zoomUrl.equals(lZoom.arg),
            "link_open zoom proof url allowed (op+arg)");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://us02web.zoom.us/j/123456789?pwd=abc")).allowed,
            "link_open zoom subdomain allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://meet.google.com/abc-defg-hij")).allowed,
            "link_open meet allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://teams.microsoft.com/l/meetup-join/19%3ameeting")).allowed,
            "link_open teams microsoft allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://teams.live.com/l/invite/abc")).allowed,
            "link_open teams live allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://acme.webex.com/meet/jonathan")).allowed,
            "link_open webex subdomain allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://secure.gethealthie.com/appointments")).allowed,
            "link_open secure healthie allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://gethealthie.com/")).allowed,
            "link_open healthie root allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://clinic.doxy.me/room")).allowed,
            "link_open doxy subdomain allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://member.teladoc.com/visit")).allowed,
            "link_open teladoc subdomain allowed");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://amwell.com/visit")).allowed,
            "link_open amwell allowed");
    // Chunked reassembly: split at an arbitrary point, no separator.
    int cut = 37;
    ShellAllowlist.NativeGate lChunk = ShellAllowlist.checkNative("link_open",
            List.of(zoomUrl.substring(0, cut), zoomUrl.substring(cut)));
    expect(lChunk.allowed && zoomUrl.equals(lChunk.arg), "link_open 2-chunk reassembly");
    String longTeams = "https://teams.microsoft.com/l/meetup-join/19%3ameeting_"
            + "abcdefghijklmnopqrstuvwxyz0123456789".repeat(4);
    ShellAllowlist.NativeGate lChunk3 = ShellAllowlist.checkNative("link_open",
            List.of(longTeams.substring(0, 80), longTeams.substring(80, 160),
                    longTeams.substring(160)));
    expect(lChunk3.allowed && longTeams.equals(lChunk3.arg), "link_open 3-chunk reassembly");
    // Refusals.
    expect(!ShellAllowlist.checkNative("link_open", List.of()).allowed,
            "link_open no args refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us/", "a", "b", "c")).allowed,
            "link_open 4 chunks refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("http://zoom.us/j/123")).allowed,
            "link_open http refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("javascript://zoom.us/%0aalert(1)")).allowed,
            "link_open non-https scheme refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://example.com/j/123")).allowed,
            "link_open off-allowlist host refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us.evil.com/j/123")).allowed,
            "link_open lookalike suffix host refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://evilzoom.us/j/123")).allowed,
            "link_open lookalike prefix host refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://google.com/")).allowed,
            "link_open bare google refused (meet subdomain only)");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://user@zoom.us/j/123")).allowed,
            "link_open userinfo refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://user:pass@meet.google.com/abc")).allowed,
            "link_open userinfo+password refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us/j/12 3")).allowed,
            "link_open space refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us/j/123\";reboot")).allowed,
            "link_open quote injection refused");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us/j/123`reboot`")).allowed,
            "link_open backtick refused");
    expect(ShellAllowlist.checkNative("link_open",
            List.of("https://zoom.us")).allowed,
            "link_open bare allowlisted host allowed");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of("https://z")).allowed,
            "link_open too-short url refused");
    StringBuilder over = new StringBuilder("https://zoom.us/j/");
    while (over.length() <= 512) over.append("a");
    expect(!ShellAllowlist.checkNative("link_open",
            List.of(over.substring(0, 256), over.substring(256, 512),
                    over.substring(512))).allowed,
            "link_open over 512 total refused");
    expect(!ShellAllowlist.check("link_open", List.of(zoomUrl)).allowed,
            "link_open has no shell form");

    // ---- v1.37 local_pair_open gate ----
    expect(ShellAllowlist.isNativeTemplate("local_pair_open"), "local_pair_open is native template");
    ShellAllowlist.NativeGate lpOk = ShellAllowlist.checkNative("local_pair_open", List.of());
    expect(lpOk.allowed && "local_pair_open".equals(lpOk.op), "local_pair_open no-arg -> local_pair_open op");
    expect(!ShellAllowlist.checkNative("local_pair_open", List.of("x")).allowed, "local_pair_open arg refused");

    // ---- v1.38 camera gate ----
    expect(ShellAllowlist.isNativeTemplate("camera_snap"), "camera_snap is native template");
    expect(ShellAllowlist.isNativeTemplate("camera_status"), "camera_status is native template");
    ShellAllowlist.NativeGate csOk = ShellAllowlist.checkNative("camera_status", List.of());
    expect(csOk.allowed && "camera_status".equals(csOk.op), "camera_status no-arg -> camera_status op");
    expect(!ShellAllowlist.checkNative("camera_status", List.of("rear")).allowed,
            "camera_status arg refused");
    ShellAllowlist.NativeGate snapDef = ShellAllowlist.checkNative("camera_snap", List.of());
    expect(snapDef.allowed && "camera_snap".equals(snapDef.op) && "rear".equals(snapDef.arg),
            "camera_snap no-arg -> camera_snap op, rear default");
    ShellAllowlist.NativeGate snapFront = ShellAllowlist.checkNative("camera_snap", List.of("front"));
    expect(snapFront.allowed && "front".equals(snapFront.arg),
            "camera_snap front -> front arg");
    ShellAllowlist.NativeGate snapRear = ShellAllowlist.checkNative("camera_snap", List.of("rear"));
    expect(snapRear.allowed && "rear".equals(snapRear.arg),
            "camera_snap rear -> rear arg");
    expect(!ShellAllowlist.checkNative("camera_snap", List.of("side")).allowed,
            "camera_snap bad facing refused");
    expect(!ShellAllowlist.checkNative("camera_snap", List.of("FRONT")).allowed,
            "camera_snap uppercase facing refused");
    expect(!ShellAllowlist.checkNative("camera_snap", List.of("rear", "front")).allowed,
            "camera_snap two args refused");
    expect(!ShellAllowlist.checkNative("camera_snap", List.of("rear;reboot")).allowed,
            "camera_snap injection arg refused");
    expect(!ShellAllowlist.check("camera_snap", List.of()).allowed,
            "camera_snap has no shell form");
    expect(!ShellAllowlist.check("camera_status", List.of()).allowed,
            "camera_status has no shell form");

    // ---- v1.40 actuation: plan shape, step order, gate logic ----
    // The pure half of Actuation (planSteps / routineKeyForStep /
    // stepEffectObserved) runs on a plain JVM; the Android glue
    // (Store, RoutineFirer.fire) is covered by the typed gate code
    // paths and the live report read-back, same split as v1.38's
    // camera executor refusals.

    // v1.51.0: rawObservedMode — the ONLY observed-mode input a
    // verdict or fire verification may use for a real Mode. The
    // running census lists switch routines while their Mode is OFF
    // (2026-12-08 08:50 UTC: all four switch routines listed, raw
    // mode None), so census-substring resolution certified a Home
    // engagement that never happened (seq 307 "verified" 1.3 s after
    // firing; the phone sat modeless for two hours).
    expect("".equals(Reconciler.rawObservedMode("None")),
            "raw mode: None -> empty (no Mode engaged)");
    expect("".equals(Reconciler.rawObservedMode("")),
            "raw mode: empty -> empty");
    expect("".equals(Reconciler.rawObservedMode(null)),
            "raw mode: null -> empty");
    expect("Home".equals(Reconciler.rawObservedMode("Home")),
            "raw mode: Home -> Home");
    expect("Home".equals(Reconciler.rawObservedMode("At Home")),
            "raw mode: At Home canonicalizes -> Home");
    expect("Sleep".equals(Reconciler.rawObservedMode("Sleep")),
            "raw mode: Sleep -> Sleep");
    expect("Morning".equals(Reconciler.rawObservedMode("Morning")),
            "raw mode: Morning -> Morning");
    // The seq-307 signature under raw semantics: raw mode empty,
    // the Home switch routine idling in the census. The plan must
    // FIRE home (previously: resolved "Home" from the census, plan
    // empty, verdict in_sync — the false ack).
    expect(Actuation.planSteps("home", Reconciler.rawObservedMode("None"),
                    "Switch Home mode, At Home")
                    .equals(List.of("switch_off:home", "fire:home")),
            "act plan: raw None + switch idling -> off, verify, then fire (seq 307)");
    expect(!Actuation.stepEffectObserved("fire:home",
                    Reconciler.rawObservedMode("None"),
                    "Switch Home mode, At Home"),
            "act effect: fire:home NOT observed from census alone (seq 307 regression)");
    expect(Actuation.stepEffectObserved("fire:home",
                    Reconciler.rawObservedMode("Home"),
                    "Switch Home mode, At Home"),
            "act effect: fire:home observed when the RAW mode reads Home");

    // In-sync states plan nothing.
    expect(Actuation.planSteps("home", "Home", "At Home").isEmpty(),
            "act plan: home in sync -> no steps");
    expect(Actuation.planSteps("away", "Home", "Switch Away mode").isEmpty(),
            "act plan: away latched -> no steps");
    expect(Actuation.planSteps("", "Home", "").isEmpty(),
            "act plan: no desired -> no steps");

    // Plain drift: fire the target directly (matched Modes clear
    // each other) — night maps to the Sleep target.
    expect(Actuation.planSteps("night", "Home", "At Home")
                    .equals(List.of("fire:night")),
            "act plan: night drift from Home -> [fire:night]");
    expect(Actuation.planSteps("morning", "Sleep", "Switch Sleep mode")
                    .equals(List.of("switch_off:sleep", "fire:morning")),
            "act plan: morning drift from Sleep -> sleep off before fire");

    // Away target unlatched: the latch fire only.
    expect(Actuation.planSteps("away", "Home", "At Home")
                    .equals(List.of("fire:away")),
            "act plan: away unlatched -> [fire:away]");

    // Target engaged but Away latch co-running: latch clear is its
    // own single step, nothing else.
    expect(Actuation.planSteps("home", "Home", "At Home, Switch Away mode")
                    .equals(List.of("switch_off:away")),
            "act plan: home + away latch -> [switch_off:away] only");

    // Away-latch ordering: the latch clear precedes the target fire.
    expect(Actuation.planSteps("night", "Home", "At Home, Switch Away mode")
                    .equals(List.of("switch_off:away", "fire:night")),
            "act plan: away latch clears BEFORE target fire");

    // Drifted latch: mode reads active, its switch routine is NOT
    // running — toggle ON then OFF (in that order), then the target.
    expect(Actuation.planSteps("home", "Sleep", "")
                    .equals(List.of("latch_on:Sleep", "latch_off:Sleep", "fire:home")),
            "act plan: drifted Sleep latch -> ON, OFF, then fire home");
    // Engaged Sleep (switch running) is NOT a drifted latch.
    expect(Actuation.planSteps("home", "Sleep", "Switch Sleep mode")
                    .equals(List.of("switch_off:sleep", "fire:home")),
            "act plan: engaged Sleep -> switch off, no latch steps");
    // Full stack: drifted latch + away latch + target, in order.
    expect(Actuation.planSteps("morning", "Sleep", "Switch Away mode")
                    .equals(List.of("switch_off:away", "latch_on:Sleep",
                            "latch_off:Sleep", "fire:morning")),
            "act plan: away clear, latch clear, target, exact order");

    // Step -> routine key mapping (house vocabulary + latch modes).
    expect("sleep".equals(Actuation.routineKeyForStep("fire:night")),
            "act key: fire:night -> sleep");
    expect("home".equals(Actuation.routineKeyForStep("fire:home")),
            "act key: fire:home -> home");
    expect("morning".equals(Actuation.routineKeyForStep("fire:morning")),
            "act key: fire:morning -> morning");
    expect("away".equals(Actuation.routineKeyForStep("fire:away")),
            "act key: fire:away -> away");
    expect("away".equals(Actuation.routineKeyForStep("away_off")),
            "act key: away_off -> away (toggle)");
    expect("sleep".equals(Actuation.routineKeyForStep("latch_on:Sleep")),
            "act key: latch_on:Sleep -> sleep");
    expect("sleep".equals(Actuation.routineKeyForStep("latch_off:Sleep")),
            "act key: latch_off:Sleep -> sleep");
    expect("home".equals(Actuation.routineKeyForStep("latch_off:Home")),
            "act key: latch_off:Home -> home");
    expect(Actuation.routineKeyForStep("fire:bogus") == null,
            "act key: bogus house mode -> null (typed block)");
    expect(Actuation.routineKeyForStep("latch_on:Bogus") == null,
            "act key: bogus latch mode -> null (typed block)");
    expect(Actuation.routineKeyForStep("bogus") == null,
            "act key: unknown step -> null (typed block)");

    // Step effects against ground truth (the verify + the
    // never-re-fire gate share this predicate).
    expect(Actuation.stepEffectObserved("fire:night", "Sleep", "Switch Sleep mode"),
            "act effect: fire:night observed when Sleep engaged");
    expect(!Actuation.stepEffectObserved("fire:night", "Home", "At Home"),
            "act effect: fire:night NOT observed at Home");
    expect(Actuation.stepEffectObserved("fire:away", "Home", "Switch Away mode"),
            "act effect: fire:away observed when latch running");
    expect(!Actuation.stepEffectObserved("fire:away", "Home", "At Home"),
            "act effect: fire:away NOT observed without latch");
    expect(Actuation.stepEffectObserved("away_off", "Home", "At Home"),
            "act effect: away_off observed when latch gone");
    expect(!Actuation.stepEffectObserved("away_off", "Home", "Switch Away mode"),
            "act effect: away_off NOT observed while latch runs");
    expect(Actuation.stepEffectObserved("latch_on:Sleep", "Sleep", "Switch Sleep mode"),
            "act effect: latch_on observed when switch runs");
    expect(!Actuation.stepEffectObserved("latch_on:Sleep", "Sleep", ""),
            "act effect: latch_on NOT observed when switch absent");
    expect(Actuation.stepEffectObserved("latch_off:Sleep", "None", ""),
            "act effect: latch_off observed when switch gone and mode cleared");
    expect(!Actuation.stepEffectObserved("latch_off:Sleep", "Sleep", ""),
            "act effect: latch_off NOT observed while mode still reads active");
    expect(!Actuation.stepEffectObserved("latch_off:Sleep", "None", "Switch Sleep mode"),
            "act effect: latch_off NOT observed while switch still runs");

    // Plan signature: stable for identical plans, distinct when the
    // desired or the steps differ (per-seq idempotence bookkeeping).
    expect(Actuation.sigOf("night", List.of("away_off", "fire:night"))
                    .equals(Actuation.sigOf("night", List.of("away_off", "fire:night"))),
            "act sig: identical plans share a signature");
    expect(!Actuation.sigOf("night", List.of("fire:night"))
                    .equals(Actuation.sigOf("night", List.of("away_off", "fire:night"))),
            "act sig: different step lists differ");
    expect(!Actuation.sigOf("home", List.of("fire:home"))
                    .equals(Actuation.sigOf("night", List.of("fire:home"))),
            "act sig: different desired differs");

    // The reconciler's own observed-mode resolution the planner
    // consumes (field-2 routine-held signature, latch never a mode).
    expect("Sleep".equals(Reconciler.resolveObservedMode("None", "Switch Sleep mode")),
            "act resolve: running list names Sleep");
    expect("Home".equals(Reconciler.resolveObservedMode("None", "Switch Away mode, At Home")),
            "act resolve: away latch never resolves a mode");
    expect("Home".equals(Reconciler.resolveObservedMode("Home", "")),
            "act resolve: field 1 authority");

    // ---- v1.43: loopback ADB lane (network-independent) + takeover pill text ----
    // Endpoint parsing: only the port is consumed (the dial is
    // 127.0.0.1); a stored endpoint must yield its port or refuse.
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("192.168.1.153:40983") == 40983,
            "v1.43 endpointPort wifi host");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("127.0.0.1:5555") == 5555,
            "v1.43 endpointPort loopback host");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("") == -1,
            "v1.43 endpointPort empty refused");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("garbage") == -1,
            "v1.43 endpointPort garbage refused");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort(":1234") == -1,
            "v1.43 endpointPort hostless refused");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("192.168.1.153:") == -1,
            "v1.43 endpointPort trailing colon refused");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort("192.168.1.153:99999") == -1,
            "v1.43 endpointPort over-range refused");
    expect(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointPort(null) == -1,
            "v1.43 endpointPort null refused");
    expect("192.168.1.153".equals(com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.endpointHost("192.168.1.153:40983")),
            "v1.43 endpointHost");
    // Connect order: loopback always first and always present; the
    // stored host appears ONLY while it is the phone's current own
    // Wi-Fi address; empty wifi (cellular) changes nothing.
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(false, "192.168.1.153", "192.168.1.153"),
            new String[]{"127.0.0.1", "192.168.1.153"}),
            "v1.43 connectOrder on-network: loopback first");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(true, "192.168.1.153", "192.168.1.153"),
            new String[]{"192.168.1.153", "127.0.0.1"}),
            "v1.43 connectOrder altFirst swaps");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(false, "192.168.1.153", ""),
            new String[]{"127.0.0.1"}),
            "v1.43 connectOrder cellular: loopback only, lane alive");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(true, "192.168.1.153", ""),
            new String[]{"127.0.0.1"}),
            "v1.43 connectOrder cellular altFirst: loopback only");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(false, "10.12.0.205", "192.168.1.153"),
            new String[]{"127.0.0.1"}),
            "v1.43 connectOrder stale off-network host never dialed");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(false, "127.0.0.1", "192.168.1.153"),
            new String[]{"127.0.0.1"}),
            "v1.43 connectOrder loopback host dedupes");
    expect(java.util.Arrays.equals(
            com.jonathancruzate.metamusedeviceassistance.LoopbackAdb.connectOrder(false, "", ""),
            new String[]{"127.0.0.1"}),
            "v1.43 connectOrder empty everything: loopback only");
    // Takeover pill wording (pure): plain words, app label only on
    // the hands-on kinds, never on read/viewing.
    expect("Muse is tapping".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("tap", null, "")),
            "v1.55 pill tap");
    expect("Muse is tapping in Kindle".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("tap", null, "Kindle")),
            "v1.55 pill tap with app");
    expect("Muse is swiping in Kindle".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("swipe", null, "Kindle")),
            "v1.55 pill swipe with app");
    expect("Muse is typing".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("text", null, "")),
            "v1.55 pill text");
    expect("Muse is reading the screen".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("read", null, "Kindle")),
            "v1.55 pill read ignores app label");
    expect("Muse is viewing this screen".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("viewing", null, "")),
            "v1.55 pill viewing");
    expect("Muse went back".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("key", "back", "")),
            "v1.55 pill key back");
    expect("Muse opened notifications".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("key", "notifications", "")),
            "v1.55 pill key notifications");
    expect("Muse is driving this phone".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("key", "bogus", "")),
            "v1.55 pill key unknown falls back");
    expect("Muse is driving this phone".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText(null, null, null)),
            "v1.55 pill null kind falls back");
    // v1.55.0: the pill says just "Muse" (tooling name), never
    // "Stef": title, message title, channel name, chip text.
    expect("Muse".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.MSG_TITLE),
            "v1.55 pill message title is Muse");
    expect("Muse is driving this phone".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.TAKEOVER_TITLE),
            "v1.55 pill takeover title is Muse");
    expect("Muse is driving".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.CHANNEL_NAME),
            "v1.55 pill channel name is Muse");
    expect("Muse".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.SHORT_CRITICAL_TEXT),
            "v1.55 pill short critical text is Muse");
    expect(!com.jonathancruzate.metamusedeviceassistance.TakeoverUi.actionText("tap", null, "Kindle").contains("Stef")
            && !com.jonathancruzate.metamusedeviceassistance.TakeoverUi.MSG_TITLE.contains("Stef")
            && !com.jonathancruzate.metamusedeviceassistance.TakeoverUi.CHANNEL_NAME.contains("Stef"),
            "v1.55 pill wording never says Stef");
    // v1.55.0 channel migration choice: absent or >= DEFAULT wins,
    // degraded (user-locked LOW) candidates are skipped.
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.channelChoice(new int[]{-1, -1, -1, -1}) == 0,
            "v1.55 channel: fresh install picks takeover_v2");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.channelChoice(new int[]{2, -1, -1, -1}) == 1,
            "v1.55 channel: LOW-locked v2 skipped for fresh v3");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.channelChoice(new int[]{3, -1, -1, -1}) == 0,
            "v1.55 channel: healthy DEFAULT v2 kept");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.channelChoice(new int[]{0, 2, 1, 2}) == 1,
            "v1.55 channel: all degraded picks least-degraded");
    expect("low".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.importanceLabel(2))
            && "default".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.importanceLabel(3)),
            "v1.55 channel importance labels");
    // v1.55.0 repost dedupe + idle window.
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRepost("", 0, "Muse is reading the screen", 1000),
            "v1.55 repost: first post always");
    expect(!com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRepost("Muse is reading the screen", 1000, "Muse is reading the screen", 5000),
            "v1.55 repost: identical inside window deduped");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRepost("Muse is reading the screen", 1000, "Muse is tapping", 5000),
            "v1.55 repost: changed line always posts");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRepost("Muse is reading the screen", 1000, "Muse is reading the screen", 11000),
            "v1.55 repost: identical after window posts");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.IDLE_TIMEOUT_MS >= 120_000,
            "v1.55 idle timeout covers agent thinking gaps");

    // ---- v1.43: PiP return case classification (aura home-kick fix) ----
    // The RAW foreground decides: aura in front is the aura case
    // even when a returnable app was also found (split-screen pane).
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn("com.facebook.aura", null)
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_AURA,
            "v1.43 return case: aura foreground -> AURA (never HOME)");
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn("com.facebook.aura", "com.amazon.kindle")
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_AURA,
            "v1.43 return case: aura raw wins over returnable pane");
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn("com.amazon.kindle", "com.amazon.kindle")
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_APP,
            "v1.43 return case: other app -> APP");
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn("com.sec.android.app.launcher", null)
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_HOME,
            "v1.43 return case: launcher -> HOME (fallback kept)");
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn("com.jonathancruzate.metamusedeviceassistance", null)
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_HOME,
            "v1.43 return case: DA itself foreground -> HOME");
    expect(com.jonathancruzate.metamusedeviceassistance.VoiceState.classifyReturn(null, null)
            == com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_HOME,
            "v1.43 return case: unreadable foreground -> HOME");
    expect("aura".equals(com.jonathancruzate.metamusedeviceassistance.VoiceState.returnCaseName(
            com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_AURA)),
            "v1.43 return case name aura");
    expect("home".equals(com.jonathancruzate.metamusedeviceassistance.VoiceState.returnCaseName(
            com.jonathancruzate.metamusedeviceassistance.VoiceState.RETURN_HOME)),
            "v1.43 return case name home");

    // ---- v1.43.1: Live Updates promotion logic (pure) ----
    // The request gate: only where the permission exists (API 36+)
    // and only while ungranted.
    expect(!com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRequestPromotedPermission(35, false),
            "v1.43.1 promo request: sdk 35 never asks");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRequestPromotedPermission(36, false),
            "v1.43.1 promo request: sdk 36 ungranted asks");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRequestPromotedPermission(37, false),
            "v1.43.1 promo request: sdk 37 ungranted asks");
    expect(!com.jonathancruzate.metamusedeviceassistance.TakeoverUi.shouldRequestPromotedPermission(37, true),
            "v1.43.1 promo request: granted never asks");
    // The verdict matrix: support, grant, our styling, platform.
    expect("unsupported_sdk".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(35, false, null, false, false)),
            "v1.43.1 promo state: old sdk");
    expect("no_permission".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, false, Boolean.FALSE, true, true)),
            "v1.43.1 promo state: no permission (the v1.43.0 night)");
    expect("style_failed".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, true, Boolean.TRUE, false, true)),
            "v1.43.1 promo state: style step failed");
    expect("style_failed".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, true, Boolean.TRUE, true, false)),
            "v1.43.1 promo state: request step failed");
    expect("unknown".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, true, null, true, true)),
            "v1.43.1 promo state: can-post unreadable");
    expect("platform_refused".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, true, Boolean.FALSE, true, true)),
            "v1.43.1 promo state: platform refused");
    expect("promoted".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.promotionState(37, true, Boolean.TRUE, true, true)),
            "v1.43.1 promo state: promoted");
    // promoted_perm_grant: the shell lane may grant ONLY this app's
    // own Live Updates permission — argv is fully hardcoded.
    ShellAllowlist.Gate pg = ShellAllowlist.check("promoted_perm_grant", List.of());
    expect(pg.allowed && "pm grant com.jonathancruzate.metamusedeviceassistance android.permission.POST_PROMOTED_NOTIFICATIONS".equals(ShellAllowlist.describe(pg)),
            "v1.43.1 promoted_perm_grant argv");
    expect(!ShellAllowlist.check("promoted_perm_grant", List.of("com.evil")).allowed,
            "v1.43.1 promoted_perm_grant arg refused");

    // ---- v1.43.2: desired-mode display names (pure) ----
    // The status line renders BOTH fields display-cased: observed via
    // resolveObservedMode, desired via displayNameFor over the same
    // mapping (Reconciler.samsungModeFor). v1.43.1 printed the raw id:
    // "Mode: Home · Desired: home".
    expect("Home".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("home")),
            "v1.43.2 display name: home -> Home");
    expect("Sleep".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("night")),
            "v1.43.2 display name: night -> Sleep");
    expect("Morning".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("morning")),
            "v1.43.2 display name: morning -> Morning");
    expect("Away".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("away")),
            "v1.43.2 display name: away -> Away (latch still gets a name)");
    expect("?".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("?")),
            "v1.43.2 display name: ? placeholder passes through");
    expect("—".equals(com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("—")),
            "v1.43.2 display name: em-dash placeholder passes through");
    expect("Mode: Home · Desired: Home · in_sync".equals(
            "Mode: " + com.jonathancruzate.metamusedeviceassistance.Reconciler.resolveObservedMode("Home", "")
            + " · Desired: " + com.jonathancruzate.metamusedeviceassistance.Reconciler.displayNameFor("home")
            + " · in_sync"),
            "v1.43.2 status line: both fields display-cased");

    // ---- v1.44.0: Now Bar gate label (pure) ----
    // Settings.Secure enable_notification_nowbar_test: 1 is the
    // Developer-options "Live notifications for all apps" ON, 0 is
    // explicitly off, -1 is the unset sentinel (key never written —
    // the Fold8's state until 2026-12-04). Read-and-report only.
    expect("on".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.nowBarGateLabel(1)),
            "v1.44.0 nowbar gate: 1 -> on");
    expect("off".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.nowBarGateLabel(0)),
            "v1.44.0 nowbar gate: 0 -> off");
    expect("unset".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.nowBarGateLabel(-1)),
            "v1.44.0 nowbar gate: -1 -> unset");
    expect("unknown(7)".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.nowBarGateLabel(7)),
            "v1.44.0 nowbar gate: other values labelled raw");
    expect("enable_notification_nowbar_test".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.NOWBAR_GATE_KEY),
            "v1.44.0 nowbar gate: key literal");

    // ---- v1.45.0: pill message pure logic + gates ----
    // TTL clamp: hard floor 1, hard ceiling 240.
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(0) == 1,
            "v1.45 ttl clamp: 0 -> 1");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(-5) == 1,
            "v1.45 ttl clamp: negative -> 1");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(1) == 1,
            "v1.45 ttl clamp: 1 stays");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(30) == 30,
            "v1.45 ttl clamp: 30 stays");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(240) == 240,
            "v1.45 ttl clamp: 240 stays");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(241) == 240,
            "v1.45 ttl clamp: 241 -> 240");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampTtlMinutes(100000) == 240,
            "v1.45 ttl clamp: huge -> 240");
    // TTL parse: absent/unreadable is the 30-minute default; a
    // readable value runs through the clamp.
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes(null) == 30,
            "v1.45 ttl parse: null -> default 30");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("") == 30,
            "v1.45 ttl parse: empty -> default 30");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("45") == 45,
            "v1.45 ttl parse: 45 stays");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("1") == 1,
            "v1.45 ttl parse: 1 stays");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("0") == 1,
            "v1.45 ttl parse: 0 clamps to 1");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("999") == 240,
            "v1.45 ttl parse: 999 clamps to 240");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.parseTtlMinutes("abc") == 30,
            "v1.45 ttl parse: unreadable -> default 30");
    // Text clamp: 120-char budget, ellipsis inside it.
    expect("".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText(null)),
            "v1.45 text clamp: null -> empty");
    expect("hi".equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText("hi")),
            "v1.45 text clamp: short unchanged");
    expect("a".repeat(120).equals(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText("a".repeat(120))),
            "v1.45 text clamp: exactly 120 unchanged");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText("a".repeat(121)).length() == 120
            && com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText("a".repeat(121)).endsWith("..."),
            "v1.45 text clamp: 121 -> 120 with ellipsis");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.clampPillText("a".repeat(200)).length() == 120,
            "v1.45 text clamp: 200 -> 120");
    // Id separation: the message pill can never clobber (or be
    // clobbered by) the takeover pill.
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.NOTIF_ID == 7413,
            "v1.45 ids: takeover pill id 7413");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.MSG_NOTIF_ID == 7414,
            "v1.45 ids: message pill id 7414");
    expect(com.jonathancruzate.metamusedeviceassistance.TakeoverUi.MSG_NOTIF_ID
            != com.jonathancruzate.metamusedeviceassistance.TakeoverUi.NOTIF_ID,
            "v1.45 ids: message and takeover ids differ");
    // The gates: pill_post is a native template with a dedicated
    // free-text validator; the validated pair rides args.
    expect(ShellAllowlist.isNativeTemplate("pill_post"),
            "v1.45 gate: pill_post is native");
    expect(ShellAllowlist.isNativeTemplate("pill_clear"),
            "v1.45 gate: pill_clear is native");
    ShellAllowlist.NativeGate pillPost = ShellAllowlist.checkNative("pill_post", List.of("Dinner at 7"));
    expect(pillPost.allowed && "pill_post".equals(pillPost.op),
            "v1.45 gate: pill_post text-only allowed");
    expect("Dinner at 7".equals(pillPost.arg),
            "v1.45 gate: pill_post text rides arg");
    expect(pillPost.args != null && pillPost.args.length == 2 && "".equals(pillPost.args[1]),
            "v1.45 gate: pill_post no ttl slot -> empty ttl");
    ShellAllowlist.NativeGate pillPostTtl = ShellAllowlist.checkNative("pill_post", Arrays.asList("Dinner at 7", "45"));
    expect(pillPostTtl.allowed && pillPostTtl.args != null && "45".equals(pillPostTtl.args[1]),
            "v1.45 gate: pill_post ttl slot rides args");
    expect(!ShellAllowlist.checkNative("pill_post", List.of()).allowed,
            "v1.45 gate: pill_post no args refused");
    expect(!ShellAllowlist.checkNative("pill_post", Arrays.asList("a", "b", "c")).allowed,
            "v1.45 gate: pill_post 3 args refused");
    expect(!ShellAllowlist.checkNative("pill_post", Arrays.asList("a", "abc")).allowed,
            "v1.45 gate: pill_post non-numeric ttl refused");
    expect(!ShellAllowlist.checkNative("pill_post", Arrays.asList("a", "-5")).allowed,
            "v1.45 gate: pill_post negative ttl refused");
    expect(!ShellAllowlist.checkNative("pill_post", Arrays.asList("a", "")).allowed,
            "v1.45 gate: pill_post empty ttl refused");
    expect(!ShellAllowlist.checkNative("pill_post", List.of("")).allowed,
            "v1.45 gate: pill_post empty text refused");
    expect(!ShellAllowlist.checkNative("pill_post", List.of("say \"hi\"")).allowed,
            "v1.45 gate: pill_post quote in text refused");
    expect(!ShellAllowlist.checkNative("pill_post", List.of("tab\there")).allowed,
            "v1.45 gate: pill_post control char refused");
    expect(!ShellAllowlist.checkNative("pill_post", List.of("a".repeat(257))).allowed,
            "v1.45 gate: pill_post over-cap text refused");
    ShellAllowlist.NativeGate pillClear = ShellAllowlist.checkNative("pill_clear", List.of());
    expect(pillClear.allowed && "pill_clear".equals(pillClear.op),
            "v1.45 gate: pill_clear allowed");
    expect(!ShellAllowlist.checkNative("pill_clear", List.of("x")).allowed,
            "v1.45 gate: pill_clear arg refused");

    // ---- v1.46.0 -> v1.49.0: single-routine running states ----
    // The v1.46 DumpParser cases were removed with DumpParser
    // itself in v1.49.0 (the dump path is gone; census is the sole
    // ground truth). The reconciler-level consequences of the
    // single-routine states are kept, fed the literal running
    // strings the census now produces for those states.
    expect(Actuation.awayLatched("Switch Away mode"),
            "v1.49 reconciler: lone Switch Away -> awayLatched true");
    expect(!Actuation.awayLatched("At Home"),
            "v1.49 reconciler: lone At Home -> awayLatched false");
    expect("Home".equals(Reconciler.resolveObservedMode("None", "At Home")),
            "v1.49 reconciler: lone At Home resolves Home");
    expect("Home".equals(Reconciler.resolveObservedMode("None", "Switch Home mode")),
            "v1.49 reconciler: lone Switch Home mode resolves Home");
    expect("Sleep".equals(Reconciler.resolveObservedMode("None", "Switch Sleep mode")),
            "v1.49 reconciler: lone Switch Sleep mode resolves Sleep");
    expect("Morning".equals(Reconciler.resolveObservedMode("None", "Turn on Wake-up time")),
            "v1.49 reconciler: lone Turn on Wake-up time resolves Morning");
    // The latch-aware plan the manual recovery proved: home target
    // with the Away latch latched plans away_off BEFORE fire:home.
    expect(Actuation.planSteps("home", "Home", "Switch Away mode")
                    .equals(List.of("switch_off:away")),
            "v1.49 plan: home + lone Away latch -> [switch_off:away] only");
    expect(Actuation.planSteps("home", "None", "Switch Away mode")
                    .equals(List.of("switch_off:away", "fire:home")),
            "v1.49 plan: modeless + lone Away latch -> latch clears before target");
    // No dump path exists: a dump-shaped string is just a string —
    // nothing in the app parses it into ground truth (DumpParser
    // is deleted; the census entry filter rejects the customized
    // channel that carried dumps, proven in the v1.48 cases below).

    // ---- v1.46.0: bounded actuation recovery (pure) ----
    expect(Actuation.BLOCK_COOLDOWN_MS == 25 * 60 * 1000,
            "v1.46 recovery: cooldown is 25 min");
    expect(Actuation.RECOVERY_MAX == 3,
            "v1.46 recovery: per-seq cap is 3");
    expect(!Actuation.recoveryDue(1000000L, 1000000L + 24 * 60 * 1000, 0),
            "v1.46 recovery: not due before cooldown");
    expect(Actuation.recoveryDue(1000000L, 1000000L + 25 * 60 * 1000, 0),
            "v1.46 recovery: due at cooldown");
    expect(Actuation.recoveryDue(1000000L, 1000000L + 60 * 60 * 1000, 2),
            "v1.46 recovery: due on the last allowed attempt");
    expect(!Actuation.recoveryDue(1000000L, 1000000L + 60 * 60 * 1000, 3),
            "v1.46 recovery: cap reached -> never due");
    expect(!Actuation.recoveryDue(0L, 9999999999L, 0),
            "v1.46 recovery: no block recorded -> not due");
    expect(Actuation.recoveryExhausted(3) && !Actuation.recoveryExhausted(2),
            "v1.46 recovery: exhausted only at the cap");

    // ---- v1.47.0: Morning alias, truncated list, stale-gt verify ----
    // (1) Morning's linked switch routine is "Turn on Wake-up time":
    // runningNamesMode must know the wake-up alias (it did not, so
    // Morning active was ALWAYS a false drifted latch, seq 280).
    expect(Reconciler.runningNamesMode("Turn on Wake-up time", "Morning"),
            "v1.47 alias: Turn on Wake-up time names Morning");
    expect(Reconciler.runningNamesMode("Streaming video being played, Turn on Wake-up time", "Morning"),
            "v1.47 alias: wake-up in a list names Morning");
    expect(!Reconciler.runningNamesMode("At Home", "Morning"),
            "v1.47 alias: At Home does not name Morning");
    expect(Actuation.planSteps("home", "Morning", "Turn on Wake-up time")
                    .equals(List.of("switch_off:morning", "fire:home")),
            "v1.47 plan: Morning wake-up running -> switch off, no latch steps");
    expect(Actuation.stepEffectObserved("latch_on:Morning", "Morning", "Turn on Wake-up time"),
            "v1.47 effect: latch_on:Morning observed when wake-up runs");
    // (2) A truncated running list ("A, B, or N others") cannot
    // inventory the mapped switches: NO plan at all, fail closed
    // (v1.55.0; the seq 280 running list was exactly this shape).
    expect(Reconciler.runningListTruncated(
            "Streaming video being played, Bright video brightness, or 4 others"),
            "v1.47 trunc: ', or 4 others' is truncated");
    expect(Reconciler.runningListTruncated("At Home, Switch Away mode, or 1 other"),
            "v1.47 trunc: ', or 1 other' is truncated");
    expect(!Reconciler.runningListTruncated("At Home, Switch Sleep mode"),
            "v1.47 trunc: plain comma list is not truncated");
    expect(!Reconciler.runningListTruncated("Switch Sleep mode"),
            "v1.47 trunc: single routine is not truncated");
    expect(!Reconciler.runningListTruncated(""),
            "v1.47 trunc: empty list is not truncated");
    expect(!Reconciler.runningListTruncated(null),
            "v1.47 trunc: null list is not truncated");
    expect(Actuation.planSteps("home", "Morning",
            "Streaming video being played, Bright video brightness, or 4 others")
                    .isEmpty(),
            "v1.47 plan: truncated list + Morning active -> no plan, fail closed");
    expect(Actuation.planSteps("home", "Sleep",
            "Streaming video being played, Bright video brightness, or 4 others")
                    .isEmpty(),
            "v1.47 plan: truncated list + Sleep active -> no plan, fail closed");
    expect(!Actuation.stepEffectObserved("latch_off:Sleep", "None",
            "Streaming video being played, Bright video brightness, or 4 others"),
            "v1.47 effect: latch_off NOT observed on a truncated list");
    // (3) Regression guard: a NON-truncated list with a mode active
    // and its switch genuinely absent still produces latch steps.
    expect(Actuation.planSteps("home", "Morning",
            "Streaming video being played, Bright video brightness")
                    .equals(List.of("latch_on:Morning", "latch_off:Morning", "fire:home")),
            "v1.47 plan: non-truncated, Morning switch absent -> latch steps still produced");
    expect(Actuation.planSteps("home", "Sleep", "")
                    .equals(List.of("latch_on:Sleep", "latch_off:Sleep", "fire:home")),
            "v1.47 plan: empty list, Sleep switch absent -> latch steps still produced");
    // (4) Stale-gt verify rule: a cycle counts only when gtAt has
    // advanced past the ground truth stored at fire time.
    expect(!Actuation.verifyCounts(1000L, 1000L),
            "v1.47 verify: same gt as fire time does NOT count");
    expect(!Actuation.verifyCounts(999L, 1000L),
            "v1.47 verify: older gt does NOT count");
    expect(Actuation.verifyCounts(1001L, 1000L),
            "v1.47 verify: newer gt counts");
    expect(Actuation.verifyCounts(1000L, 0L),
            "v1.47 verify: any gt counts when no fire gt was stored");

    // ---- v1.48.0: census ground truth (CensusParser, pure) ----
    // The live Fold8 inventory (docs/census-inventory-2026-12-05.md):
    // one ongoing notification per running routine on
    // routine_channel_id, titles "<name> running"; the dump rides
    // routine_channel_id_customized and must never be a census entry.
    CensusParser.Notif nHome = new CensusParser.Notif(
            "routine_channel_id", "Switch Home mode running", true, false);
    CensusParser.Notif nSleep = new CensusParser.Notif(
            "routine_channel_id", "Switch Sleep mode running", true, false);
    CensusParser.Notif nSummary = new CensusParser.Notif(
            "routine_channel_id", "Streaming video being played and 4 others running", true, true);
    CensusParser.Notif nDump = new CensusParser.Notif(
            "routine_channel_id_customized", "Device Status", false, false);
    expect(CensusParser.isCensusEntry(nHome),
            "v1.48 census: ongoing routine-channel switch is a census entry");
    expect(!CensusParser.isCensusEntry(nSummary),
            "v1.48 census: group summary is NOT a census entry (no double count)");
    expect(!CensusParser.isCensusEntry(nDump),
            "v1.48 census: the dump (customized channel) is NOT a census entry");
    expect(!CensusParser.isCensusEntry(new CensusParser.Notif(
            "routine_channel_id", "Switch Home mode running", false, false)),
            "v1.48 census: non-ongoing notification is NOT a census entry");
    expect(!CensusParser.isCensusEntry(new CensusParser.Notif(
            "routine_channel_id", "Some alert", true, false)),
            "v1.48 census: title without ' running' is NOT a census entry");
    expect("Switch Home mode".equals(CensusParser.routineName("Switch Home mode running")),
            "v1.48 census: routineName strips the ' running' suffix");
    expect(CensusParser.routineName("Device Status") == null,
            "v1.48 census: routineName null for non-running titles");
    // The full inventory set: 5 individuals + summary + dump ->
    // exactly the 5 running routines, in shade order, deduped.
    List<CensusParser.Notif> shade = List.of(
            nSummary,
            new CensusParser.Notif("routine_channel_id", "Streaming video being played running", true, false),
            nHome,
            new CensusParser.Notif("routine_channel_id", "Bright video brightness running", true, false),
            nSleep,
            new CensusParser.Notif("routine_channel_id", "Performance profile running", true, false),
            nHome,
            nDump);
    expect(CensusParser.runningNames(shade).equals(List.of(
            "Streaming video being played", "Switch Home mode", "Bright video brightness",
            "Switch Sleep mode", "Performance profile")),
            "v1.48 census: full shade -> the complete 5-routine list, deduped, no summary/dump");
    String censusRunning = CensusParser.joinRunning(CensusParser.runningNames(shade));
    expect(!Reconciler.runningListTruncated(censusRunning),
            "v1.48 census: joined census list is never truncated (no 'or N others')");
    expect(Reconciler.runningNamesMode(censusRunning, "Home")
            && Reconciler.runningNamesMode(censusRunning, "Sleep"),
            "v1.48 census: concurrent switches both visible (Home and Sleep run together)");
    // Single routine census.
    expect(CensusParser.runningNames(List.of(nSleep)).equals(List.of("Switch Sleep mode")),
            "v1.48 census: single routine -> single-name list");
    // Away latch: present in the census, never resolves a mode.
    String awayCensus = CensusParser.joinRunning(CensusParser.runningNames(List.of(
            new CensusParser.Notif("routine_channel_id", "Switch Away mode running", true, false))));
    expect(Actuation.awayLatched(awayCensus),
            "v1.48 census: Switch Away in census -> awayLatched true");
    expect("None".equals(Reconciler.resolveObservedMode("None", awayCensus)),
            "v1.48 census: Away latch alone resolves NO mode (None)");
    // Mode from Settings.Global: the scalar the census mode is.
    expect("Home".equals(CensusParser.modeFromSettings("Home", true)),
            "v1.48 census: settings Home/enabled -> Home");
    expect("Home".equals(CensusParser.modeFromSettings("At Home", true)),
            "v1.48 census: settings 'At Home' canonicalizes to Home");
    expect("None".equals(CensusParser.modeFromSettings("Home", false)),
            "v1.48 census: settings name present but mode_enabled=0 -> None");
    expect("None".equals(CensusParser.modeFromSettings(null, true)),
            "v1.48 census: settings name absent -> None (a reading, not a guess)");
    expect("None".equals(CensusParser.modeFromSettings("  ", true)),
            "v1.48 census: settings name blank -> None");
    // Sleep: settings say Sleep, census names its switch -> the
    // in-sync shape (night target yields no steps).
    expect(Actuation.planSteps("night", CensusParser.modeFromSettings("Sleep", true),
            CensusParser.joinRunning(CensusParser.runningNames(List.of(nSleep)))).isEmpty(),
            "v1.48 census: Sleep mode + Switch Sleep in census -> in sync, no steps");
    // Morning via Wake-up: census carries the momentary routine
    // only while it runs; with it present, no latch steps.
    String morningCensus = CensusParser.joinRunning(CensusParser.runningNames(List.of(
            new CensusParser.Notif("routine_channel_id", "Turn on Wake-up time running", true, false))));
    expect(Actuation.planSteps("home", CensusParser.modeFromSettings("Morning", true), morningCensus)
                    .equals(List.of("switch_off:morning", "fire:home")),
            "v1.48 census: Morning + Wake-up in census -> switch off, no latch steps");
    // Drifted latch, census form: Settings name Morning (the mode
    // is really active) while the COMPLETE census has no Wake-up —
    // a genuine drifted latch, and the latch steps are correct
    // because the census cannot hide a running routine.
    expect(Actuation.planSteps("home", CensusParser.modeFromSettings("Morning", true),
            CensusParser.joinRunning(CensusParser.runningNames(List.of(nSleep))))
                    .equals(List.of("switch_off:sleep", "latch_on:Morning",
                            "latch_off:Morning", "fire:home")),
            "v1.48 census: Morning active, Sleep stacked, no Wake-up -> off + latch steps");
    // Empty census: no notifications at all -> empty running list.
    // (No census AT ALL is different — the listener publishes
    // nothing and ground truth stays unknown; that gate is the
    // publishPrimary Android glue, not this pure mapper.)
    expect(CensusParser.runningNames(List.of()).isEmpty()
            && "".equals(CensusParser.joinRunning(CensusParser.runningNames(List.of()))),
            "v1.48 census: empty shade -> empty running list");

    // ---- v1.55.0: switch exclusivity (SwitchExclusivity, pure) ----
    // Jonathan's order 2026-12-16: inventory the running mapped
    // routines and turn the other mode switches off when flipping
    // one. All mode switches exclusive; power and meeting excluded.
    Map<String, String> exclLinked = SwitchExclusivity.canonicalLinkedNames();
    String liveStack = "Performance profile, Auto rotate 2, Charging,"
            + " Switch Home mode, At Home, Switch Sleep mode,"
            + " Turn on Wake-up time";
    expect(SwitchExclusivity.inventory(liveStack, exclLinked)
                    .equals(List.of("sleep", "home", "morning")),
            "v1.55 inventory: live stack exact-matches sleep, home, morning");
    expect(SwitchExclusivity.others(liveStack, exclLinked, "home")
                    .equals(List.of("sleep", "morning")),
            "v1.55 inventory: others beside home are sleep and morning");
    // Exact match only: a substring lookalike never inventories.
    expect(SwitchExclusivity.inventory(
                    "Switch Home mode extra, My Switch Sleep mode", exclLinked)
                    .isEmpty(),
            "v1.55 inventory: substring lookalikes never match");
    // Exclusions: power, meeting, momentary, and unmapped routines
    // are never inventoried and never touched.
    String excludedRunning = "Switch Power saving standard,"
            + " Switch Power saving maximum, Meeting, Turn on Before bed,"
            + " Turn on Commute to Home, Turn on Commute to work, Charging,"
            + " Switch Theater mode";
    expect(SwitchExclusivity.inventory(excludedRunning, exclLinked)
                    .equals(List.of("theater")),
            "v1.55 inventory: power, meeting, momentary, unmapped excluded");
    expect(!SwitchExclusivity.isExclusive("power_standard")
                    && !SwitchExclusivity.isExclusive("power_max")
                    && !SwitchExclusivity.isExclusive("meeting")
                    && !SwitchExclusivity.isExclusive("before_bed")
                    && SwitchExclusivity.isExclusive("away")
                    && SwitchExclusivity.isExclusive("relax"),
            "v1.55 scope: exclusive set matches Jonathan's choice");
    // Explicit flip: target already running is an off only, even
    // with other switches stacked beside it.
    expect(SwitchExclusivity.explicitSteps("home", liveStack, exclLinked)
                    .equals(List.of("switch_off:home")),
            "v1.55 explicit: target running -> off only, nothing else");
    // Explicit flip: target off turns every other running
    // exclusive switch off first, in registry order, then on.
    expect(SwitchExclusivity.explicitSteps("theater", liveStack, exclLinked)
                    .equals(List.of("switch_off:sleep", "switch_off:home",
                            "switch_off:morning", "switch_on:theater")),
            "v1.55 explicit: others off in order before target on");
    expect(SwitchExclusivity.explicitSteps("away",
                    "Switch Home mode, Meeting, Switch Power saving maximum",
                    exclLinked)
                    .equals(List.of("switch_off:home", "switch_on:away")),
            "v1.55 explicit: away flip leaves meeting and power untouched");
    expect(SwitchExclusivity.explicitSteps("meeting", liveStack, exclLinked)
                    .isEmpty(),
            "v1.55 explicit: excluded key plans no exclusivity steps");
    // Morning alias: the linked name is the wake-up routine.
    expect(SwitchExclusivity.inventory("Turn on Wake-up time", exclLinked)
                    .equals(List.of("morning")),
            "v1.55 alias: Turn on Wake-up time inventories as morning");
    // Census gate: stale, missing, non-census, and truncated
    // ground truth all refuse; a fresh census passes.
    long exclNow = 2_000_000_000L;
    expect(SwitchExclusivity.censusRefusal(exclNow, exclNow, true,
                    "census", liveStack) == null,
            "v1.55 census: fresh census grounds a flip");
    expect("ground_truth_stale".equals(SwitchExclusivity.censusRefusal(
                    exclNow - 31 * 60 * 1000, exclNow, true, "census", liveStack)),
            "v1.55 census: stale census refuses");
    expect("ground_truth_missing".equals(SwitchExclusivity.censusRefusal(
                    0, exclNow, false, "", "")),
            "v1.55 census: missing ground truth refuses");
    expect("ground_truth_not_census".equals(SwitchExclusivity.censusRefusal(
                    exclNow, exclNow, true, "dump", liveStack)),
            "v1.55 census: non-census ground truth refuses");
    expect("ground_truth_truncated".equals(SwitchExclusivity.censusRefusal(
                    exclNow, exclNow, true, "census",
                    "Switch Home mode, Switch Sleep mode, or 2 others")),
            "v1.55 census: truncated census refuses");
    // Step effects: off verifies by absence, on verifies only as
    // the sole running exclusive switch with the raw Mode matching
    // where that mapping is known.
    expect(SwitchExclusivity.switchOffObserved("sleep",
                    "Switch Home mode", exclLinked)
                    && !SwitchExclusivity.switchOffObserved("sleep",
                            liveStack, exclLinked),
            "v1.55 effect: switch_off observed only when the switch left");
    expect(SwitchExclusivity.switchOnObserved("home", "Home",
                    "Switch Home mode, Charging", exclLinked)
                    && !SwitchExclusivity.switchOnObserved("home", "Home",
                            liveStack, exclLinked)
                    && !SwitchExclusivity.switchOnObserved("home", "Sleep",
                            "Switch Home mode", exclLinked),
            "v1.55 effect: switch_on needs sole switch plus raw Mode");
    expect(SwitchExclusivity.switchOnObserved("away", "Home",
                    "Switch Away mode, Meeting", exclLinked),
            "v1.55 effect: away verifies census-only, meeting ignored");
    // Ambiguous linked names and unlinked running switches refuse.
    Map<String, String> ambiguous = new LinkedHashMap<>(exclLinked);
    ambiguous.put("meeting", "Switch Home mode");
    expect("home".equals(SwitchExclusivity.ambiguousKey(ambiguous))
                    && SwitchExclusivity.ambiguousKey(exclLinked) == null,
            "v1.55 guard: shared linked name is ambiguous");
    Map<String, String> unlinked = new LinkedHashMap<>(exclLinked);
    unlinked.put("sleep", "");
    expect("sleep".equals(SwitchExclusivity.unlinkedRunningKey(
                    liveStack, unlinked))
                    && SwitchExclusivity.unlinkedRunningKey(
                            liveStack, exclLinked) == null,
            "v1.55 guard: running switch with unlinked key is named");
    // House actuation: the live stack under desired home cleans
    // the others off and never re-fires the engaged target, even
    // though the raw Mode already matches.
    expect(Actuation.planSteps("home", "Home", liveStack)
                    .equals(List.of("switch_off:sleep", "switch_off:morning")),
            "v1.55 house: stacked but raw-matching -> cleanup only");
    expect(Actuation.planSteps("away", "Home", liveStack)
                    .equals(List.of("switch_off:sleep", "switch_off:home",
                            "switch_off:morning", "fire:away")),
            "v1.55 house: away desired clears others before latch fire");
    expect(Actuation.planSteps("away", "Home",
                    "Switch Away mode, Switch Home mode")
                    .equals(List.of("switch_off:home")),
            "v1.55 house: away latched with stack -> others off only");
    expect(Actuation.planSteps("night", "Sleep",
                    "Switch Sleep mode, Turn on Wake-up time, Meeting")
                    .equals(List.of("switch_off:morning")),
            "v1.55 house: night engaged, wake-up stacked, meeting kept");
    expect("sleep".equals(Actuation.routineKeyForStep("switch_off:sleep"))
                    && Actuation.routineKeyForStep("switch_off:meeting") == null
                    && Actuation.routineKeyForStep("switch_off:power_max") == null,
            "v1.55 house: switch_off keys are exclusive-only");
    expect(Actuation.stepEffectObserved("switch_off:sleep", "Home",
                    "Switch Home mode")
                    && !Actuation.stepEffectObserved("switch_off:sleep",
                            "Home", liveStack),
            "v1.55 house: switch_off effect by exact census absence");

    // ---- v1.52.0 stale-endpoint auto-cycle gate (AdbBridge.cycleGate) ----
    // now=1_000_000_000; stale endpoint 1 h old, confirmed 10 min,
    // all guards green -> cycle may fire.
    long cycNow = 1_000_000_000L;
    long cycStaleAt = cycNow - 60 * 60_000L;
    long cycStaleSince = cycNow - 10 * 60_000L;
    expect("".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: stale+confirmed+all guards green -> fire");
    expect("endpoint_fresh".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, false,
            cycNow, cycNow - 60_000L, cycStaleSince, 0, 0)),
            "v1.52 cycle: fresh endpoint -> no cycle");
    expect("unconfirmed_stale".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, false,
            cycNow, cycStaleAt, cycNow - 60_000L, 0, 0)),
            "v1.52 cycle: stale < confirm window -> no cycle");
    expect("no_grant".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, false, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: grant missing fails closed");
    expect("disarmed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, false, true, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: self-heal disarmed -> no cycle");
    // v1.53: loopback state is no longer a gate input at all (it is
    // connected in the normal state and blocked every real cycle);
    // a fresh successful Wi-Fi probe is the listener proof instead.
    expect("probe_ok".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, true, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.53 cycle: stale advertisement but probe-ok listener -> no cycle");
    expect("shell_active".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, false, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: shell session recent -> no cycle");
    expect("update_installing".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, true,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: self_update installing -> no cycle");
    expect("endpoint_not_current_wifi".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, false, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: endpoint not on current Wi-Fi -> no cycle");
    expect("episode_cap".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 3, 0)),
            "v1.52 cycle: episode cap (3) -> no cycle");
    expect("backoff".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            true, true, true, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 1, cycNow + 60_000L)),
            "v1.52 cycle: backoff window -> no cycle");
    expect("not_on".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleGate(
            false, true, true, true, false, true, false,
            cycNow, cycStaleAt, cycStaleSince, 0, 0)),
            "v1.52 cycle: wireless off is the plain heal's job");
    expect(com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleBackoffMs(1) == 30 * 60_000L
            && com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleBackoffMs(2) == 60 * 60_000L
            && com.jonathancruzate.metamusedeviceassistance.AdbBridge.cycleBackoffMs(3) == 120 * 60_000L,
            "v1.52 cycle: backoff 30/60/120 min");


    // ---- v1.53.0 probe + explicit cycle gates ----
    // Probe trigger: repeated failures spanning the confirm window
    // fire even though endpoint freshness / loopback are not inputs.
    expect("".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: 3 fails spanning 4 min -> fire");
    expect("probe_unconfirmed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            2, cycNow - 10 * 60_000L, true, 0, 0)),
            "v1.53 probe: only 2 fails -> no cycle");
    expect("probe_unconfirmed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            5, cycNow - 60_000L, true, 0, 0)),
            "v1.53 probe: fast burst inside confirm window -> no cycle (roam-safe)");
    expect("probe_endpoint_changed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, false, 0, 0)),
            "v1.53 probe: failures against a previous endpoint -> no cycle");
    expect("no_grant".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, false, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: grant missing fails closed");
    expect("disarmed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, false, true, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: disarmed -> no cycle");
    expect("endpoint_not_current_wifi".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, false, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: off current Wi-Fi -> no cycle");
    expect("shell_active".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, false, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: shell session recent -> no cycle");
    expect("update_installing".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, true, cycNow,
            3, cycNow - 4 * 60_000L, true, 0, 0)),
            "v1.53 probe: self_update installing -> no cycle");
    expect("episode_cap".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 3, 0)),
            "v1.53 probe: episode cap (3) -> no cycle");
    expect("backoff".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeCycleGate(
            true, true, true, true, true, false, cycNow,
            3, cycNow - 4 * 60_000L, true, 1, cycNow + 60_000L)),
            "v1.53 probe: backoff window -> no cycle");
    // Explicit adb_cycle gate: bypasses freshness/loopback by
    // construction (not inputs); grant/armed/update/in-progress/
    // min-interval still refuse typed.
    expect("".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, false, "", cycNow, 0, 0)),
            "v1.53 explicit: all guards green -> fire");
    expect("".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, false, "", cycNow, cycNow - 11 * 60_000L, 0)),
            "v1.53 explicit: last cycle past min-interval -> fire");
    expect("min_interval".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, false, "", cycNow, cycNow - 60_000L, 0)),
            "v1.53 explicit: inside min-interval -> refused");
    expect("cycle_in_progress".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, false, "verify", cycNow, 0, 0)),
            "v1.53 explicit: cycle already in progress -> refused");
    expect("no_grant".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, false, false, "", cycNow, 0, 0)),
            "v1.53 explicit: grant missing fails closed");
    expect("disarmed".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, false, true, false, "", cycNow, 0, 0)),
            "v1.53 explicit: disarmed -> refused");
    expect("update_installing".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, true, "", cycNow, 0, 0)),
            "v1.53 explicit: self_update installing -> refused");
    expect("episode_cap".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            true, true, true, false, "", cycNow, 0, 3)),
            "v1.53 explicit: episode cap (3) -> refused");
    expect("not_on".equals(com.jonathancruzate.metamusedeviceassistance.AdbBridge.explicitCycleGate(
            false, true, true, false, "", cycNow, 0, 0)),
            "v1.53 explicit: wireless off is the plain heal's job");
    // Probe response classification: STLS/AUTH/CNXN with valid magic
    // are the only alive proofs.
    expect(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeDetailOk(
            com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeResponseDetail(
                    0x534c5453, 0x534c5453 ^ 0xffffffff)),
            "v1.53 probe: STLS + valid magic -> alive");
    expect(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeDetailOk(
            com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeResponseDetail(
                    0x48545541, 0x48545541 ^ 0xffffffff)),
            "v1.53 probe: AUTH + valid magic -> alive");
    expect(com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeDetailOk(
            com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeResponseDetail(
                    0x4e584e43, 0x4e584e43 ^ 0xffffffff)),
            "v1.53 probe: CNXN + valid magic -> alive");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeDetailOk(
            com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeResponseDetail(
                    0x534c5453, 0)),
            "v1.53 probe: bad magic -> not alive");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeDetailOk(
            com.jonathancruzate.metamusedeviceassistance.AdbBridge.probeResponseDetail(
                    0x4f4b4159, 0x4f4b4159 ^ 0xffffffff)),
            "v1.53 probe: unexpected command -> not alive");
    // updateInstalling reconciliation: the Store stage stays
    // "installing" after a self_update lands; only a still-running
    // from-code with no newer package update counts as installing.
    expect(com.jonathancruzate.metamusedeviceassistance.AdbBridge.updateInstalling(
            "installing", 76, 76, 1000, 2000),
            "v1.53 update: installing + same code + no update yet -> installing");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.updateInstalling(
            "installing", 77, 76, 1000, 2000),
            "v1.53 update: installing mirror but new code running -> landed");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.updateInstalling(
            "installing", 77, 77, 3000, 2000),
            "v1.53 update: same-version reinstall landed (lastUpdate newer)");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.updateInstalling(
            "installed", 77, 76, 3000, 2000),
            "v1.53 update: installed stage -> not installing");
    expect(!com.jonathancruzate.metamusedeviceassistance.AdbBridge.updateInstalling(
            "", 77, -1, 0, 0),
            "v1.53 update: no stage -> not installing");
    // Allowlist: adb_cycle is a zero-arg native template.
    expect(ShellAllowlist.isNativeTemplate("adb_cycle"),
            "v1.53 adb_cycle is native template");
    expect(ShellAllowlist.checkNative("adb_cycle", List.of()).allowed,
            "v1.53 adb_cycle zero args allowed");
    expect(!ShellAllowlist.checkNative("adb_cycle", List.of("now")).allowed,
            "v1.53 adb_cycle with arg refused");

    System.out.println(fails==0?"ALL_PASS":"FAILURES:"+fails);
  }
}
