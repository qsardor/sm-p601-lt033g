#!/usr/bin/env python3
"""Fetch verified Android 7.1 (API<=25, armeabi-v7a) FOSS & Fossify apps,
apply Stock TouchWiz 5.1.1 icons to the 6 Fossify apps, extract ARMv7 .so libs,
and generate device/samsung/lt033g/p601_apps.mk for AOSP PRODUCT_COPY_FILES.
Compatible with Python 3.6+ (Ubuntu 18.04 build container).
"""
import os
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from io import BytesIO
from pathlib import Path
from PIL import Image

FDROID_APPS = [
    ("FDroid",        "https://f-droid.org/repo/org.fdroid.fdroid_2000053.apk"),
    ("Fennec",        "https://f-droid.org/repo/org.mozilla.fennec_fdroid_1430300.apk"),
    ("VLC",           "https://f-droid.org/repo/org.videolan.vlc_13070205.apk"),
    ("MaterialFiles", "https://f-droid.org/repo/me.zhanghai.android.files_40.apk"),
    ("OpenCamera",    "https://f-droid.org/repo/net.sourceforge.opencamera_98.apk"),
    ("HeliBoard",     "https://f-droid.org/repo/helium314.keyboard_4201.apk"),
]

FOSSIFY_APPS = [
    ("FossifyGallery",  "https://github.com/FossifyOrg/Gallery/releases/download/1.2.1/gallery-9-foss-release.apk",            "gallery.png"),
    ("FossifyClock",    "https://github.com/FossifyOrg/Clock/releases/download/1.1.0/clock-2-foss-release.apk",                "clock.png"),
    ("FossifyCalendar", "https://github.com/FossifyOrg/Calendar/releases/download/1.0.3/calendar-4-foss-release.apk",          "calendar.png"),
    ("FossifyContacts", "https://github.com/FossifyOrg/Contacts/releases/download/1.0.1/contacts-2-foss-release.apk",          "contacts.png"),
    ("FossifyMessages", "https://github.com/FossifyOrg/Messages/releases/download/1.0.1/messages-2-foss-release.apk",          "messages.png"),
    ("FossifyRecorder", "https://github.com/FossifyOrg/Voice-Recorder/releases/download/1.0.0/voicerecorder-1-foss-release.apk", "recorder.png"),
]

# Exact verified R8 icon entry paths -> standard Android mipmap pixel sizes in all 6 Fossify APKs
FOSSIFY_ICON_SLOTS = {
    "res/d2.webp": 48,   # mdpi
    "res/MO.webp": 72,   # hdpi
    "res/qs.webp": 96,   # xhdpi
    "res/Sn.webp": 144,  # xxhdpi
    "res/sK.webp": 192,  # xxxhdpi
}


def download(url: str, dst: Path) -> None:
    print("Downloading {} -> {}".format(url, dst.name), flush=True)
    subprocess.check_call(["curl", "-fsSL", "--retry", "3", "-o", str(dst), url])


def prepare_icon(icon_path: Path, size: int) -> bytes:
    im = Image.open(str(icon_path)).convert("RGBA")
    alpha = im.split()[3]
    mask = alpha.point(lambda a: 255 if a >= 50 else 0)
    bbox = mask.getbbox()
    if bbox:
        im = im.crop(bbox)
    w, h = im.size
    target = int(round(size * 0.96))
    scale = min(float(target) / w, float(target) / h)
    nw, nh = max(1, int(round(w * scale))), max(1, int(round(h * scale)))
    im = im.resize((nw, nh), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(im, ((size - nw) // 2, (size - nh) // 2), im)
    buf = BytesIO()
    canvas.save(buf, format="WEBP", lossless=True)
    return buf.getvalue()


def ensure_keystore(ks_path: Path) -> None:
    if ks_path.exists():
        return
    subprocess.check_call([
        "keytool", "-genkeypair", "-noprompt",
        "-keystore", str(ks_path),
        "-storepass", "p601apps", "-keypass", "p601apps",
        "-alias", "p601apps", "-keyalg", "RSA", "-keysize", "2048",
        "-validity", "10000",
        "-dname", "CN=SM-P601 Apps, OU=Community, O=qsardor, L=Tashkent, S=Tashkent, C=UZ",
    ])


def patch_fossify_apk(src_apk: Path, icon_path: Path, dst_apk: Path, ks_path: Path) -> None:
    replacements = {path: prepare_icon(icon_path, sz) for path, sz in FOSSIFY_ICON_SLOTS.items()}
    tmp_unsigned = dst_apk.with_suffix(".unsigned.apk")
    tmp_signed = dst_apk.with_suffix(".signed.apk")
    replaced = 0
    with zipfile.ZipFile(str(src_apk), "r") as zin, zipfile.ZipFile(str(tmp_unsigned), "w") as zout:
        for item in zin.infolist():
            if item.filename.startswith("META-INF/"):
                continue
            if item.filename in replacements:
                zi = zipfile.ZipInfo(item.filename)
                zi.compress_type = item.compress_type
                zout.writestr(zi, replacements[item.filename])
                replaced += 1
            else:
                zout.writestr(item, zin.read(item.filename))
    assert replaced >= 4, "Expected >=4 icon slots replaced in {}, got {}".format(src_apk.name, replaced)

    # v1 JAR sign with jarsigner (works cleanly on Android 7.1 API 25) + zipalign
    shutil.copy2(str(tmp_unsigned), str(tmp_signed))
    subprocess.check_call([
        "jarsigner", "-sigalg", "SHA256withRSA", "-digestalg", "SHA-256",
        "-keystore", str(ks_path), "-storepass", "p601apps", "-keypass", "p601apps",
        str(tmp_signed), "p601apps",
    ])
    subprocess.check_call(["zipalign", "-f", "-p", "4", str(tmp_signed), str(dst_apk)])
    tmp_unsigned.unlink()
    tmp_signed.unlink()


def stage_apk_with_libs(app_name: str, apk_path: Path, stage_root: Path, copy_lines: list) -> None:
    app_dir = stage_root / app_name
    app_dir.mkdir(parents=True, exist_ok=True)
    final_apk = app_dir / "{}.apk".format(app_name)
    if apk_path.resolve() != final_apk.resolve():
        shutil.copy2(str(apk_path), str(final_apk))
    copy_lines.append(
        "    $(LOCAL_PATH)/p601_apps/{0}/{0}.apk:system/app/{0}/{0}.apk".format(app_name)
    )
    with zipfile.ZipFile(str(final_apk), "r") as z:
        arm_libs = [n for n in z.namelist() if n.startswith("lib/armeabi-v7a/") and n.endswith(".so")]
        if arm_libs:
            lib_dir = app_dir / "lib" / "arm"
            lib_dir.mkdir(parents=True, exist_ok=True)
            for lib in arm_libs:
                so_name = Path(lib).name
                (lib_dir / so_name).write_bytes(z.read(lib))
                copy_lines.append(
                    "    $(LOCAL_PATH)/p601_apps/{0}/lib/arm/{1}:system/app/{0}/lib/arm/{1}".format(app_name, so_name)
                )
    print("Staged {} (arm32 libs={})".format(app_name, len(arm_libs)), flush=True)


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: {} <device/samsung/lt033g>".format(sys.argv[0]))
        return 1
    dev_dir = Path(sys.argv[1]).resolve()
    icons_dir = dev_dir / "touchwiz511" / "icons"
    stage_root = dev_dir / "p601_apps"
    dl_dir = Path("/tmp/p601_apps_dl")
    shutil.rmtree(str(stage_root), ignore_errors=True)
    shutil.rmtree(str(dl_dir), ignore_errors=True)
    stage_root.mkdir(parents=True, exist_ok=True)
    dl_dir.mkdir(parents=True, exist_ok=True)

    ks_path = Path("/tmp/p601_apps.jks")
    ensure_keystore(ks_path)

    copy_lines = []

    for app_name, url in FDROID_APPS:
        apk = dl_dir / "{}.apk".format(app_name)
        download(url, apk)
        stage_apk_with_libs(app_name, apk, stage_root, copy_lines)

    for app_name, url, icon_file in FOSSIFY_APPS:
        raw_apk = dl_dir / "{}_raw.apk".format(app_name)
        patched_apk = dl_dir / "{}.apk".format(app_name)
        download(url, raw_apk)
        patch_fossify_apk(raw_apk, icons_dir / icon_file, patched_apk, ks_path)
        stage_apk_with_libs(app_name, patched_apk, stage_root, copy_lines)

    mk_path = dev_dir / "p601_apps.mk"
    mk_content = "# Auto-generated by tools/fetch_and_stage_apps.py\nPRODUCT_COPY_FILES += \\\n"
    mk_content += " \\\n".join(copy_lines) + "\n"
    mk_path.write_text(mk_content, encoding="utf-8")
    print("Wrote {} ({} entries)".format(mk_path, len(copy_lines)), flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
