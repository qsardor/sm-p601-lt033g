#!/usr/bin/env python3
"""Fail-fast pre-build and post-build verification gate for SM-P601 (lt033g) TouchWiz ROM.

Prevents multi-hour cloud builds from accidentally compiling stale, incomplete,
or wrong-version trees (such as leftover fake Java ripple patches, vanilla
LineageOS SystemUI/bootanimation, missing root CAs, or unstripped 2016 AOSP apps).

Compatible with Python 3.6+ (Ubuntu 18.04 build container and modern hosts).

Usage:
  python3 tools/verify_rom_tree.py pre-build <repo_root>
  python3 tools/verify_rom_tree.py post-build <out_system_dir> <prebuilt_dir> [dist_dir]
"""
import hashlib
import os
import subprocess
import sys

# Exact verified Stock TouchWiz 5.1.1 (P601XXUDQA1 / live-hardware-verified) prebuilt artifacts.
# Update these hashes intentionally whenever a prebuilt binary is upgraded and re-verified on hardware.
EXPECTED_PREBUILTS = {
    "SystemUI.apk":         ("a8b3918bbfa3bf1c", 12000000),
    "framework-res.apk":    ("a1663e32efe98db0", 25000000),
    "WallpaperPicker.apk":  ("916b9bbf6b7ca784", 12000000),
    "bootanimation.zip":    ("1c8a7f66588b5320",  2000000),
    "libsecveRippleInk.so": ("04be1afe5ea8ae66",    70000),
    "libsecveSrkCommon.so": ("4d7e102a6e2a4f7d",   300000),
    "libdrawglfunction.so": ("40c4e0dd0fd871af",    15000),
    "TouchWizHome_K.apk":   ("e5154956d0708845",  5000000),
    "PowerOn.wav":          ("59b9309ccfaf5634",   900000),
    "PowerOn.ogg":          ("cbbb9eea88720eb8",    70000),
    "mkshrc":               ("11d28ae64e09892f",     1000),
    "resolv.conf":          ("5dd8be84bb6005c3",       20),
}

# Target paths inside out/target/product/lt033g/system/ for each prebuilt
SYSTEM_PREBUILT_MAP = {
    "SystemUI.apk":         "priv-app/SystemUI/SystemUI.apk",
    "framework-res.apk":    "framework/framework-res.apk",
    "WallpaperPicker.apk":  "app/WallpaperPicker/WallpaperPicker.apk",
    "bootanimation.zip":    "media/bootanimation.zip",
    "libsecveRippleInk.so": "lib/libsecveRippleInk.so",
    "libsecveSrkCommon.so": "lib/libsecveSrkCommon.so",
    "libdrawglfunction.so": "lib/libdrawglfunction.so",
    "TouchWizHome_K.apk":   "priv-app/TouchWizHome_K/TouchWizHome_K.apk",
    "PowerOn.wav":          "media/audio/ui/PowerOn.wav",
    "PowerOn.ogg":          "media/audio/ui/PowerOn.ogg",
    "mkshrc":               "etc/mkshrc",
    "resolv.conf":          "etc/resolv.conf",
}

REQUIRED_ICONS = [
    "gallery.png",
    "clock.png",
    "calendar.png",
    "contacts.png",
    "messages.png",
    "recorder.png",
    "camera.png",
    "calculator.png",
]

REQUIRED_MODERN_APPS = [
    "FDroid",
    "Fennec",
    "VLC",
    "MaterialFiles",
    "OpenCamera",
    "HeliBoard",
    "FossifyGallery",
    "FossifyClock",
    "FossifyCalendar",
    "FossifyContacts",
    "FossifyMessages",
    "FossifyRecorder",
    "FossifyCalculator",
    "JamesDSPManager",
]

FORBIDDEN_LEGACY_APPS = [
    "LatinIME",
    "Gallery2",
    "DeskClock",
    "Calendar",
    "Contacts",
    "messaging",
    "Recorder",
    "Development",
    "LiveWallpapersPicker",
    "PicoTts",
    "HTMLViewer",
    "ExactCalculator",
    "Jelly",
    "Browser",
    "Eleven",
    "CMFileManager",
    "Snap",
    "Camera2",
    "Email",
    "Exchange2",
    "Updater",
    "LockClock",
    "PhotoTable",
    "BasicDreams",
    "SecCalculator2_L",
    "AudioFX",
    "AirCommandOpen",
]

FORBIDDEN_REPO_FILENAMES = [
    "TouchWizRippleView.java",
]


def sha256_prefix(path, length=16):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            chunk = f.read(1024 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()[:length]


def fail(errors):
    print("\n[VERIFY FAIL] {} check(s) failed:".format(len(errors)), flush=True)
    for err in errors:
        print("  - {}".format(err), flush=True)
    sys.exit(1)


def verify_pre_build(repo_root):
    errors = []
    print("=== [Pre-Build Verification Gate] Checking {} ===".format(repo_root), flush=True)

    # 1. Ensure forbidden/fake files do not exist anywhere in patches/ or device/
    for scan_dir in ("patches", "device"):
        base = os.path.join(repo_root, scan_dir)
        if not os.path.isdir(base):
            errors.append("Missing required directory: {}".format(scan_dir))
            continue
        for root, _, files in os.walk(base):
            for fn in files:
                if fn in FORBIDDEN_REPO_FILENAMES:
                    errors.append("Forbidden legacy/fake file found: {}".format(os.path.join(root, fn)))

    # 2. Ensure apply_touchwiz_patches.sh does not reference fake TouchWizRippleView
    patch_script = os.path.join(repo_root, "patches", "touchwiz511", "apply_touchwiz_patches.sh")
    if not os.path.isfile(patch_script):
        errors.append("Missing patch script: patches/touchwiz511/apply_touchwiz_patches.sh")
    else:
        with open(patch_script, "r", encoding="utf-8", errors="ignore") as f:
            txt = f.read()
        if "TouchWizRippleView" in txt:
            errors.append("patches/touchwiz511/apply_touchwiz_patches.sh still references TouchWizRippleView")

    # 2b. Ensure old vibe-coded AirCommandOpen is completely gone
    if os.path.isdir(os.path.join(repo_root, "device", "aircommand")):
        errors.append("Forbidden directory still exists: device/aircommand")
    device_mk = os.path.join(repo_root, "device", "device.mk")
    if os.path.isfile(device_mk):
        with open(device_mk, "r", encoding="utf-8", errors="ignore") as f:
            if "AirCommandOpen" in f.read():
                errors.append("device/device.mk still references AirCommandOpen")

    # 2c. Ensure p601_tune.sh does not write deadlocking UV_mV_table and does not exit before first-boot init
    tune_sh = os.path.join(repo_root, "device", "rootdir", "bin", "p601_tune.sh")
    if os.path.isfile(tune_sh):
        with open(tune_sh, "r", encoding="utf-8", errors="ignore") as f:
            tune_txt = f.read()
        if "UV_mV_table" in tune_txt:
            errors.append("device/rootdir/bin/p601_tune.sh still writes UV_mV_table (causes cpufreq deadlock on Settings)")
        exit_idx = tune_txt.find("\nexit 0")
        init_idx = tune_txt.find(".p601_apps_init_v1")
        if exit_idx != -1 and init_idx != -1 and exit_idx < init_idx:
            errors.append("device/rootdir/bin/p601_tune.sh has 'exit 0' before first-boot init block")

    # 3. Verify all 12 real Stock TouchWiz prebuilt files exist with verified SHA-256 and size
    prebuilt_dir = os.path.join(repo_root, "device", "touchwiz511", "prebuilt")
    for name, (expected_hash, min_size) in EXPECTED_PREBUILTS.items():
        p = os.path.join(prebuilt_dir, name)
        if not os.path.isfile(p):
            errors.append("Missing required TouchWiz prebuilt: device/touchwiz511/prebuilt/{}".format(name))
            continue
        size = os.path.getsize(p)
        actual_hash = sha256_prefix(p)
        if size < min_size:
            errors.append("Prebuilt {} is too small ({} B < {} B)".format(name, size, min_size))
        if actual_hash != expected_hash:
            errors.append(
                "Prebuilt {} SHA-256 mismatch (got {}, expected {})".format(name, actual_hash, expected_hash)
            )

    # 4. Verify all 6 Stock TouchWiz icon PNGs exist
    icons_dir = os.path.join(repo_root, "device", "touchwiz511", "icons")
    for icon in REQUIRED_ICONS:
        p = os.path.join(icons_dir, icon)
        if not os.path.isfile(p) or os.path.getsize(p) < 500:
            errors.append("Missing or corrupt Stock TouchWiz icon: device/touchwiz511/icons/{}".format(icon))

    # 5. Verify lineage.mk has expected BUILD_DISPLAY_ID and BoardConfig.mk uses file-based OTA
    lineage_mk = os.path.join(repo_root, "device", "lineage.mk")
    if not os.path.isfile(lineage_mk):
        errors.append("Missing device/lineage.mk")
    else:
        with open(lineage_mk, "r", encoding="utf-8", errors="ignore") as f:
            mk_txt = f.read()
        if "BUILD_DISPLAY_ID=NJH47F.P601XXUFZL1" not in mk_txt:
            errors.append("device/lineage.mk missing BUILD_DISPLAY_ID=NJH47F.P601XXUFZL1")

    board_mk = os.path.join(repo_root, "device", "BoardConfig.mk")
    if os.path.isfile(board_mk):
        with open(board_mk, "r", encoding="utf-8", errors="ignore") as f:
            if "BLOCK_BASED_OTA := false" not in f.read():
                errors.append("device/BoardConfig.mk missing BLOCK_BASED_OTA := false (prevents ext4 deleted-inode errors)")

    # 6. Verify required repo tooling & packages
    required_repo_files = [
        "packages/P601Updater/Android.mk",
        "packages/TouchWizAirCommand/Android.mk",
        "packages/TouchWizAirCommand/spen_trigger/Android.mk",
        "packages/TouchWizAirCommand/spen_trigger/spen_aircmd.c",
        "device/rootdir/bin/p601_tune.sh",
        "device/rootdir/etc/init/p601_tune.rc",
        "tools/update_cacerts.py",
        "tools/fetch_and_stage_apps.py",
    ]
    for rel in required_repo_files:
        if not os.path.isfile(os.path.join(repo_root, rel)):
            errors.append("Missing required repo file: {}".format(rel))

    # 7. If running inside a git checkout, ensure every required prebuilt/icon/tool is actually git-tracked
    #    (catches .gitignore traps like *.zip silently hiding bootanimation.zip!)
    if os.path.isdir(os.path.join(repo_root, ".git")):
        tracked_must_exist = (
            ["device/touchwiz511/prebuilt/{}".format(n) for n in EXPECTED_PREBUILTS]
            + ["device/touchwiz511/icons/{}".format(i) for i in REQUIRED_ICONS]
            + required_repo_files
        )
        try:
            out = subprocess.check_output(
                ["git", "-C", repo_root, "ls-files"] + tracked_must_exist,
                stderr=subprocess.STDOUT,
            ).decode("utf-8", errors="ignore")
            tracked_set = set(line.strip().replace("\\", "/") for line in out.splitlines() if line.strip())
            for rel in tracked_must_exist:
                if rel not in tracked_set:
                    errors.append("File exists locally but is NOT tracked by git (check .gitignore!): {}".format(rel))
        except Exception as e:
            errors.append("Could not verify git tracking via git ls-files: {}".format(e))

    if errors:
        fail(errors)

    print(
        "[VERIFY PASS] Pre-build gate passed: {0}/{0} TouchWiz prebuilts verified, "
        "{1}/{1} icons present, 0 fake patches, NJH47F.P601XXUFZL1 confirmed.".format(
            len(EXPECTED_PREBUILTS), len(REQUIRED_ICONS)
        ),
        flush=True,
    )


def verify_post_build(out_system, prebuilt_dir, dist_dir=None):
    errors = []
    print("=== [Post-Build Verification Gate] Checking {} ===".format(out_system), flush=True)

    # 1. Verify every TouchWiz prebuilt in out/system matches the verified prebuilt SHA-256
    for name, rel_sys in SYSTEM_PREBUILT_MAP.items():
        expected_hash, min_size = EXPECTED_PREBUILTS[name]
        sys_path = os.path.join(out_system, rel_sys)
        if not os.path.isfile(sys_path):
            errors.append("Missing in built /system: {}".format(rel_sys))
            continue
        size = os.path.getsize(sys_path)
        actual_hash = sha256_prefix(sys_path)
        if size < min_size:
            errors.append("Built /system/{} too small ({} B < {} B)".format(rel_sys, size, min_size))
        if actual_hash != expected_hash:
            errors.append(
                "Built /system/{} SHA-256 mismatch (got {}, expected {}) — vanilla LineageOS overwrite?".format(
                    rel_sys, actual_hash, expected_hash
                )
            )
        # Also cross-check against prebuilt_dir file if provided
        if prebuilt_dir:
            pre_path = os.path.join(prebuilt_dir, name)
            if os.path.isfile(pre_path) and sha256_prefix(pre_path) != actual_hash:
                errors.append("Built /system/{} differs from prebuilt/{}".format(rel_sys, name))

    # 2. Verify P601Updater & tuning scripts
    updater_candidates = [
        os.path.join(out_system, "app", "P601Updater", "P601Updater.apk"),
        os.path.join(out_system, "priv-app", "P601Updater", "P601Updater.apk"),
    ]
    if not any(os.path.isfile(p) for p in updater_candidates):
        errors.append("Missing P601Updater.apk in /system/app or /system/priv-app")

    aircmd_apk = os.path.join(out_system, "priv-app", "TouchWizAirCommand", "TouchWizAirCommand.apk")
    if not os.path.isfile(aircmd_apk):
        errors.append("Missing TouchWizAirCommand.apk in /system/priv-app/TouchWizAirCommand/")

    for rel in ("etc/init/p601_tune.rc", "bin/p601_tune.sh", "bin/spen_aircmd", "lib/soundfx/libjamesdsp.so"):
        if not os.path.isfile(os.path.join(out_system, rel)):
            errors.append("Missing in built /system: {}".format(rel))

    # 3. Verify 2026 Mozilla root CA bundle (>= 80 certs, every file starts with PEM header)
    cacerts_dir = os.path.join(out_system, "etc", "security", "cacerts")
    if not os.path.isdir(cacerts_dir):
        errors.append("Missing /system/etc/security/cacerts directory")
    else:
        cert_files = [f for f in os.listdir(cacerts_dir) if os.path.isfile(os.path.join(cacerts_dir, f))]
        cert_count = len(cert_files)
        if cert_count < 80:
            errors.append("Root CA bundle too small: {} certs (< 80)".format(cert_count))
        else:
            bad_certs = []
            for cf in cert_files:
                with open(os.path.join(cacerts_dir, cf), "rb") as fp:
                    head = fp.read(27)
                if head != b"-----BEGIN CERTIFICATE-----":
                    bad_certs.append(cf)
            if bad_certs:
                errors.append(
                    "{} root CA file(s) do not start with -----BEGIN CERTIFICATE----- (Conscrypt WRONG_TAG bug): {}".format(
                        len(bad_certs), ", ".join(bad_certs[:5])
                    )
                )
            else:
                print("  [OK] Root CA certs: {} (all valid PEM-first)".format(cert_count), flush=True)

    # 4. Verify build.prop OS name & Display ID
    build_prop = os.path.join(out_system, "build.prop")
    if not os.path.isfile(build_prop):
        errors.append("Missing /system/build.prop")
    else:
        with open(build_prop, "r", encoding="utf-8", errors="ignore") as f:
            prop_txt = f.read()
        if "ro.build.display.id=NJH47F.P601XXUFZL1" not in prop_txt:
            errors.append("build.prop missing ro.build.display.id=NJH47F.P601XXUFZL1")
        if "TouchWiz" not in prop_txt:
            errors.append("build.prop missing TouchWiz release name")
        if "UNOFFICIAL" in prop_txt:
            errors.append("build.prop still contains UNOFFICIAL instead of TouchWiz")

    # 5. Verify all 12 modern FOSS / Fossify apps exist
    for app in REQUIRED_MODERN_APPS:
        apk = os.path.join(out_system, "app", app, "{}.apk".format(app))
        if not os.path.isfile(apk) or os.path.getsize(apk) < 100000:
            errors.append("Missing or corrupt modern app: /system/app/{0}/{0}.apk".format(app))

    # 6. Verify 0 stripped 2016 AOSP apps remain
    for old_app in FORBIDDEN_LEGACY_APPS:
        for bucket in ("app", "priv-app"):
            old_dir = os.path.join(out_system, bucket, old_app)
            if os.path.isdir(old_dir):
                errors.append("Stripped legacy AOSP app still present: /system/{}/{}".format(bucket, old_app))

    # 7. Optional: verify final ZIP filename in dist_dir
    if dist_dir and os.path.isdir(dist_dir):
        zips = [f for f in os.listdir(dist_dir) if f.endswith(".zip")]
        if not zips:
            errors.append("No ROM .zip found in {}".format(dist_dir))
        else:
            for z in zips:
                if "-TouchWiz-lt033g.zip" not in z:
                    errors.append("ROM zip filename does not contain '-TouchWiz-lt033g.zip': {}".format(z))
                if "UNOFFICIAL" in z:
                    errors.append("ROM zip filename still contains UNOFFICIAL: {}".format(z))

    if errors:
        fail(errors)

    print(
        "[VERIFY PASS] Post-build gate passed: all {0}/{0} TouchWiz prebuilts intact, "
        "{1}/{1} modern FOSS/Fossify apps present, 0 legacy AOSP apps, TouchWiz build.prop verified.".format(
            len(EXPECTED_PREBUILTS), len(REQUIRED_MODERN_APPS)
        ),
        flush=True,
    )


def main():
    if len(sys.argv) < 3:
        print("Usage: verify_rom_tree.py <pre-build|post-build> <target_path> [prebuilt_dir] [dist_dir]")
        sys.exit(2)
    mode = sys.argv[1]
    if mode == "pre-build":
        verify_pre_build(sys.argv[2])
    elif mode == "post-build":
        prebuilt_dir = sys.argv[3] if len(sys.argv) >= 4 else None
        dist_dir = sys.argv[4] if len(sys.argv) >= 5 else None
        verify_post_build(sys.argv[2], prebuilt_dir, dist_dir)
    else:
        print("Unknown mode: {}".format(mode))
        sys.exit(2)


if __name__ == "__main__":
    main()
