# SM-P601 (Note 10.1 2014 3G) — Stock TouchWiz 5.1.1 Porting Walkthrough & Facepalms Saved

[← Back to README](../README.md) · [OS & TouchWiz ROM](OS_TOUCHWIZ_ROM.md) · [Kernel & Hardware](KERNEL_AND_HARDWARE.md) · [TWRP 3.7.0_9-0](TWRP_3.7_BUILD_GUIDE.md) · [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md)

Hey there! These are all my 2 AM field notes from grafting real Stock TouchWiz 5.1.1 goodies onto LineageOS 14.1 on a 2013 Samsung tablet — plus the facepalms I ran into so you (or your favorite AI agent) can cruise right past them.

**Device:** Samsung Galaxy Note 10.1 2014 Edition 3G (`SM-P601` / `lt033g`, Exynos 5420 Octa, 32 GB)  
**Base ROM:** LineageOS 14.1 (Android 7.1.2), Run `#52576468286` (`192e6e0c`)  
**Stock Source:** Official `P601XXUDQA1` (Android 5.1.1) `system.img`  
**Unified ROM Build:** Single TouchWiz-first ROM (`NJH47F.P601XXUFZL1`) with LineageOS's Trebuchet launcher kept installed as an optional fallback.

---

## 1. How We Ported Real Stock TouchWiz 5.1.1 onto LineageOS 14.1

### A. Real Stock Lockscreen Water Ripple (`RippleInkEffect` + `libsecveRippleInk.so`)
1. Mounted official Stock `P601XXUDQA1` `system.img` read-only via `simg2img` + `mount -o loop,ro`.
2. Checked `libsecveRippleInk.so`, `libsecveSrkCommon.so`, and `libsecveWaterColor.so` with `readelf -d` — turns out they link **only standard Android NDK libs + `libstlport.so`** (which is already sitting right there in LineageOS 14.1 `/system/lib/`). Instant win: they run natively on Android 7.1.2 with zero ABI shims.
3. Carved Samsung's real `secvisualeffect.dex` (`293 KB`) out of `secvisualeffect.odex` (`dex\n035\0` header + uint32 size at `offset + 32`), grabbed the exact 30-class `RippleInk` / `GLTextureView` transitive closure (**0 `twframework` dependencies**!), and pulled Samsung's genuine `reflectionmap.webp`, `simple_ripple_down.ogg`, and `simple_ripple_up.ogg` from Stock `SystemUI.apk`.
4. Wrote just a thin lifecycle/touch bridge (`TouchWizRippleView.java`) inside `SystemUI.apk`, tucked `RippleInkEffect` at index `0` behind the lockscreen clock/shortcuts, wired `setKeyguardShowing()` to hide/clear cleanly on unlock, and registered `ACTION_WALLPAPER_CHANGED` so swapping your wallpaper updates the lockscreen automatically. Smooth **48+ FPS** at `2560×1600`.

### B. Stock-Matched Quick Settings (`SystemUI.apk`)
1. Decoded Stock `P601XXUDQA1` `SystemUI.apk` (`colors.xml`, `values-sw800dp-v13/dimens.xml`) straight from the source instead of eyeballing colors and hoping for the best.
2. Matched LineageOS Quick Settings to Stock's exact palette and geometry:
   - Panel & header (`QuickStatusBarHeader` + `QSContainer` + `QSPanel`): **`#FF00A2C7`** (`notification_header_bg_tw`)
   - Round circles: **`56dp × 56dp`** deep translucent ocean-teal **`#99005675`** (`34dp` in the collapsed 1-row `QuickQSPanel` header so icons stay happy and unclipped)
   - Icon tint: **`#FFDAF400`** bright lime when ON, **`#99FAFAFA`** when OFF, with crisp `#FFFFFFFF` white labels.
3. Patched `QSIconView.onLayout()` (swapped hardcoded `top = 0` for `top = (height - iconHeight) / 2`) and `QSIconView.onMeasure()` (`Math.max(height, getMinimumHeight())`) so every icon sits dead-center inside its circle.

### C. Real Stock TouchWiz 5.1.1 Tablet Launcher (`TouchWizHome_K`)
1. **Proper Deodexing:** Carved all 29 DEXs from Stock `boot.oat` and ran `baksmali x -a 22 -d /tmp/stock_boot_dex -b <boot_dex_list>` on `TouchWizHome_K.odex.xz` — resolved 100% of quickened opcodes (`0` `#disallowed odex opcode` errors, zero ART `VerifyError`).
2. **Native On-Device `QMG -> PNG` + Exact `.9.png` Reconstruction:** Compiled a tiny `-nostdlib` ARMv7 bionic helper (`qmg2png`) that calls Stock `libskia.so`'s `SkImageDecoder::DecodeFile(..., kN32_SkColorType=4, 1)` + `SkImageEncoder::EncodeFile(..., kPNG_Type=5, 100)` right on the tablet. It chewed through **234/234** `.qmg` files with zero failures, and reconstructed all **111 `.9.qmg`** nine-patches into genuine `.9.png` files using their raw embedded `npTc` stretch/padding chunks.
3. **Native Graphics + Thin Shim:** Pushed Stock `libdrawglfunction.so` (100% NDK), patched `HardwareCanvas` → `DisplayListCanvas` and `callDrawGLFunction` → `callDrawGLFunction2`, bundled a tiny audited Samsung shim (`FloatingFeature`, `CscFeature`, `DVFSHelper`, `SThemeManager`, `PrivateModeManager`, `GestureManager`, `MRListener`, `PersonaManager`, `HoverPopupWindow`, `SineInOut70/80/90`, `TWCompat`), and installed it to `/system/priv-app/TouchWizHome_K/`.

### D. Real Stock TouchWiz 5.1.1 Calculator (`SecCalculator2_L`) & Wallpapers
- **Calculator:** Deodexed `SecCalculator2_L.odex.xz`, decoded all 63 `.qmg` assets (2 `.9.png`), kept `res/raw/*.ogg` uncompressed (`ZIP_STORED`), patched `SMultiWindow`, `samsungFlags`, `WritingBuddy`, `setNewActionPopupMenu`, and `isAccessoryKeyboardState`, and dropped it in place of `ExactCalculator` in `/system/priv-app/SecCalculator2_L/`.
- **Wallpapers:** Replaced all 11 slots in `WallpaperPicker.apk` (AOSP `testkey`) and all 4 `default_wallpaper.png` density buckets (`nodpi`, `sw600dp`, `sw720dp`, `xhdpi`) in `framework-res.apk` (AOSP `platform` key) with real Stock `P601XXUDQA1` wallpapers.

### E. Factory-Reset-Proof Modern App Replacements, Debloat & 32-Bit Tuning (`/system`)
- **Retired 13 sleepy 2016 LineageOS apps:** `Updater`, `Email`, `Exchange2`, `LockClock`, `WeatherManagerService`, `WeatherProvider`, `BasicDreams`, `PhotoTable`, `EasterEgg`, `Camera2`, `Jelly`, `ExactCalculator`, `Eleven`.
- **Baked verified `armeabi-v7a` Android 7.1.2-compatible apps straight into `/system` (live-tested with zero crashes):**
  - **Fennec `143.0.3`** (`/system/app/Fennec/`) — GeckoView 143 engine (no WebView dependency)
  - **Original F-Droid `2.0.3`** (`/system/app/FDroid/`) — stepped in for Aurora Store / Droid-ify after an `auroraoss.com` HTTP 502 outage
  - **VLC** (`/system/app/VLC/`), **Material Files** (`/system/app/MaterialFiles/`), **HeliBoard** (`/system/app/HeliBoard/`), **OpenCamera** (`/system/priv-app/OpenCamera/`)
- **32-Bit Hardware Tuning:**
  - **1.5 GB ZRAM swap** on `/dev/block/zram0` via the SELinux-clean `/system/etc/init/p601_tune.rc` + `/system/bin/p601_tune.sh` combo.
  - **ARMv7 AOT pre-compilation** (`cmd package compile -m speed -f`) across core `/system` apps, **StevenBlack unified `hosts`** (`85,524` blocked ad/tracker domains in `/system/etc/hosts`), `sm fstrim`, and snappy `0.75x` animation scales.
  - Turned off LineageOS `double_tap_sleep_gesture` / `double_tap_sleep_anywhere` so frantically poking the lockscreen water ripple doesn't put your tablet right back to sleep.

### F. Building Modern TWRP `3.7.0_9-0` (`twrp-9.0`) for Linux 3.4 + 8 MB Recovery Partition
- **Manifest & Container:** `minimal-manifest-twrp/platform_manifest_twrp_omni` (`-b twrp-9.0`) inside `ubuntu:18.04` (Python 2.7 + OpenJDK 8 + `lzma`), automated in `.github/workflows/build-twrp.yml`.
- **Squeezing into the tiny 8 MB (`8,388,608` B) `RECOVERY` Partition:**
  1. Built from the pre-trimmed **`recovery_lt03_defconfig`** (not `lineageos_lt033g_defconfig`) with `CONFIG_KERNEL_LZMA=y`, `CONFIG_RD_LZMA=y`, and `CONFIG_DECOMPRESS_LZMA=y`.
  2. Trimmed optional recovery extras (`TW_INCLUDE_CRYPTO := false`, `TW_INCLUDE_NTFS_3G := false`, `TARGET_USERIMAGES_USE_F2FS := false`, `TW_EXTRA_LANGUAGES := false`), stripped `libclang_rt.ubsan_standalone-arm-android.so` (2 MB), `sbin/charger` (1 MB), and `sbin/bash` (0.6 MB), then repacked `ramdisk-recovery.cpio` with `lzma -9` and appended Samsung's `SEANDROIDENFORCE` footer.
- **Getting USB ADB + MTP Working on Linux 3.4 + Android 9 TWRP:**
  1. Turned on **`CONFIG_USB_FUNCTIONFS=y`** (Android 9 `adbd` dropped legacy `/dev/android_adb` support and expects `/dev/usb-ffs/adb`) and **`CONFIG_USB_ANDROID_SAMSUNG_MTP=y`** (`/dev/mtp_usb`) in `recovery_lt03_defconfig`.
  2. Enabled **`CONFIG_SECURITY_SELINUX_BOOTPARAM=y`** and baked **`androidboot.selinux=permissive`** straight into **`CONFIG_CMDLINE`** (`CONFIG_CMDLINE_EXTEND=y`). Samsung's Exynos 5420 bootloader politely ignores `androidboot.selinux=permissive` in the bootimg header; compiling it into `CONFIG_CMDLINE` keeps Android 9's `sepolicy` from blocking `init`'s `android_usb` and `f_acm/instances 0` writes at boot.
  3. Kept TWRP's default `init.recovery.usb.rc` (skip setting `TW_EXCLUDE_DEFAULT_USB_INIT := true`), and nudged `init.recovery.universal5420.rc` up to `1.5 GHz` (`boost 1`, `go_hispeed_load 50`) so the framebuffer feels nice and zippy on the `2560×1600` panel.

### G. Post-Port Live Hardware Fixes & System Updater (`NJH47F.P601XXUFZL1`)
- **TouchWizHome_K Folder Icon (`HomeView$4.onClick`) Fix:** Stock `TouchWizHome_K` hardcoded `com.sec.android.app.myfiles/com.sec.android.app.myfiles.MainActivity` on the bottom-left home folder shortcut, throwing `IllegalArgumentException: Unknown component` whenever you tapped it. Rerouted `HomeView$4.smali` and `HomeView.smali` to **Material Files** (`me.zhanghai.android.files/.filelist.FileListActivity`) — tested live, zero crashes.
- **SELinux-Enforcing 1.5 GB ZRAM & Hardware Tuning on Boot:** Running ZRAM (`mkswap`/`swapon /dev/block/zram0`) and `tcp_congestion_control` from `/system/etc/init.d/` quietly fizzled out under SELinux `Enforcing` (`u:r:sysinit:s0` gets denied access to `ram_device` and `proc_net`). Moving the script to `/system/bin/p601_tune.sh` with a native Android 7.1 init service `/system/etc/init/p601_tune.rc` (`on property:sys.boot_completed=1`, `seclabel u:r:sudaemon:s0`) fixed it cleanly. Verified on a fresh boot: `1,535 MB` ZRAM, `deadline`, `2.0 GHz`, `533 MHz` Mali, `westwood`, `CABC=0`, and **zero SELinux AVC denials**.
- **`P601Updater` (Settings → About tablet → System Update):** Built an API 25 Java app (`packages/P601Updater/`, installed to `/system/priv-app/P601Updater/P601Updater.apk`) that checks `ota/latest.json`, verifies SHA-256, writes `/cache/recovery/openrecoveryscript` for recovery installation via `PowerManager.reboot("recovery")` (`android.permission.RECOVERY`), and opens pre-filled GitHub Issues with device, kernel, and memory diagnostics. End-to-end download, SHA-256 check, TWRP flash, and auto-reboot to Android verified on real hardware.

### H. Native Linux Terminal Environment (Entware `armv7sf-k3.2` at `/opt` — Zero `chroot`, Zero `proot`, Zero Termux)
Android's built-in Terminal (`com.android.terminal`) only ships barebones `mksh` and no package manager. Instead of reaching for `chroot`, `proot`, or Termux (and leaving `/system/bin/sh` untouched because Android boot really needs it), we run **Entware (`armv7sf-k3.2`, glibc 2.27)** natively on Linux 3.4:
1. **Persistent Symlinks Without Touching `boot.img`:** At boot, `/system/bin/p601_tune.sh` (launched by `/system/etc/init/p601_tune.rc`) briefly remounts `/` rw to create `/opt -> /data/opt` and `/bin -> /system/bin`, then flips `/` right back to ro.
2. **glibc DNS & User Resolution:** Added `nameserver 1.1.1.1` / `8.8.8.8` to `/system/etc/resolv.conf` (glibc `libresolv` doesn't talk to Android's `netd` DNS) and minimal `root`/`shell` entries in `/opt/etc/passwd` + `/opt/etc/group` so OpenSSH behaves nicely.
3. **Bootstrap & Package Manager (`opkg`):** Fetched static `/opt/bin/opkg` + `opkg.conf` from `http://bin.entware.net/armv7sf-k3.2/installer/`, wrapped Android's `/system/bin/curl` in a temporary `/opt/bin/wget` shim (since LineageOS's `/system/xbin/wget` script trips over `opkg`'s flags), ran `opkg update && opkg install entware-opt`, then swapped the shim for real GNU `wget-ssl` plus `ca-certificates`, `curl`, `git-http`, `openssh-client`, `python3-light`, `tmux`, `jq`, `file`, and `tree` (2026 builds: `Python 3.14.7`, `git 2.50.1`, `curl 8.23.0` + `OpenSSL 3.5.9`).
4. **SELinux `Enforcing` Compatibility for Non-Root Terminal:** Ran `chcon -R u:object_r:system_file:s0 /data/opt` so Android's built-in `Terminal.apk` (`u:r:untrusted_app`) can run `/opt/bin/*` directly without needing `su`, while `su` (`persist.sys.root_access=3`) unlocks full root (`uid=0`) inside Terminal whenever you want it.
5. **Shell Profile (`/system/etc/mkshrc`) & `p601-info`:** Automatically prepends `/opt/bin:/opt/sbin` to `PATH`, exports `SSL_CERT_FILE` / `GIT_SSL_CAINFO` / `TERMINFO` / `HOME=/sdcard`, adds a handy `pkg()` wrapper (`opkg` + automatic SELinux relabeling), and includes `p601-info` for a quick hardware/ZRAM/package status snapshot.

---

## 2. What NOT to Do Next Time (Facepalms to Skip)

1. **Skip vibecoding or faking OEM effects from scratch** when the real Stock `.so` libraries, `.odex` bytecode, and assets are sitting right there. Mounting Stock `system.img` first and bridging the genuine code + assets saves hours and looks way better.
2. **Don't sit through 2-hour full ROM rebuilds for UI/SystemUI experiments.** The 10-second `baksmali` → `smali` → `zipalign` → `apksigner` live hot-patch loop is your best friend.
3. **Save yourself from guessing Stock UI colors, sizes, or layouts.** Decode Stock `SystemUI.apk` / target APKs and read their actual `colors.xml`, `dimens.xml`, and `layout/` files before writing a single patch.
4. **Don't convert `.9.qmg` nine-patches into plain `.png` files.** Extracting the embedded `npTc` chunk and writing genuine `.9.png` files with 1px black stretch/padding borders lets `aapt` compile real `NinePatchDrawable`s.
5. **Avoid plain `baksmali d` on Lollipop OAT v45 `.odex` files without deodexing against `boot.oat`.** Quickened opcodes (`invoke-virtual-quick`) turn into `#disallowed odex opcode` and trigger Android 7.1 ART `VerifyError`. Using `baksmali x -a 22 -d <boot_dex_dir> -b <boot_dex_list>` avoids that headache completely.
6. **Skip `stop && start` on Exynos 5420** after replacing `framework-res.apk` — a clean `adb reboot` lets `surfaceflinger`/HWC re-initialize cleanly.
7. **Always check `minSdkVersion <= 25` and `armeabi-v7a` ABI** before baking any external APK into `/system`, extract `lib/armeabi-v7a/*.so` into `lib/arm/`, and keep `res/raw/*.ogg` + `resources.arsc` uncompressed (`ZIP_STORED`).
8. **Don't assume Android 9 TWRP (`twrp-9.0`) USB works on Linux 3.4 out of the box.** Double-check `CONFIG_USB_FUNCTIONFS=y`, `CONFIG_USB_ANDROID_SAMSUNG_MTP=y`, and `androidboot.selinux=permissive` compiled into `CONFIG_CMDLINE` (not just the bootimg header), and check `/sdcard/dmesg.log` + `/sdcard/recovery.log` instead of guessing.
9. **Don't count on `/system/etc/init.d/` for ZRAM or `/proc/sys/net` tuning under SELinux `Enforcing`.** Use a native `/system/etc/init/*.rc` service triggered on `sys.boot_completed=1`.
10. **Give patched ARM recovery binaries a quick test with `qemu-arm -strace` in WSL2 before flashing** to save yourself extra hardware reboots (like catching `libminijail`'s `uid==0` abort check before it ever touches the tablet).
11. **Android 7.1 Conscrypt `cacerts` MUST start with `-----BEGIN CERTIFICATE-----` on line 1:** Running `openssl x509 -inform PEM -text -fingerprint` puts the human-readable `Certificate:` header *before* the PEM block. Android 7.1's `OpenSSLX509CertificateFactory` peeks at the first 27 bytes; if it doesn't see `-----BEGIN CERTIFICATE-----`, it tries to parse the file as binary DER and throws `OPENSSL_internal:WRONG_TAG`, rejecting every root CA and breaking HTTPS in F-Droid and System Updater! Always write the PEM block first, followed by `openssl x509 -noout -text -fingerprint`, and verify every cert in `tools/verify_rom_tree.py`.
12. **Use file-based OTA (`BLOCK_BASED_OTA := false`) on Exynos 5420:** LineageOS 14.1's default block-based OTA uses `make_ext4fs -J` (0-journal), which triggers `EXT4-fs error: deleted inode referenced` on Exynos 5420 eMMC. Setting `BLOCK_BASED_OTA := false` in `device/BoardConfig.mk` makes TWRP format `/system` cleanly with a real ext4 journal (`EXT4_ERRORS=0`).
13. **Never write `UV_mV_table` or overclock in `p601_tune.sh`:** Writing `UV_mV_table` or 2.0 GHz overclock on Exynos 5420 deadlocks the `cfinteractive` / `thread_hotplug_` cpufreq governor in `D` state, freezing Settings → Battery (`time_in_state`) and eventually the whole OS. Stick to stock voltage/frequency tables and enforce a `UV_mV_table` ban in `tools/verify_rom_tree.py`.
14. **Watch out for `.gitignore` silently hiding prebuilts (and missing `.so` deps):** A `*.zip` rule in `.gitignore` silently hid `device/touchwiz511/prebuilt/bootanimation.zip` from CI, and `libsecveRippleInk.so` crashes `SystemUI` without `libsecveSrkCommon.so`. Whitelist prebuilt archives explicitly and enforce `git ls-files` + SHA-256 checks in `tools/verify_rom_tree.py pre-build`.
15. **GitHub Actions `ccache` ownership & compiler-check traps:** Create and `chown runner:runner /mnt/los14_ccache` *before* `actions/cache@v5` restores (prevents `tar` exit code 2), and export `CCACHE_COMPILERCHECK=content` + `CCACHE_SLOPPINESS=time_macros,include_file_mtime,file_macro` (otherwise container rebuild timestamps drop hit rate to `0.5%`). With both set on the 4 vCPU / 16 GB runner, hit rate jumped to `66.9%` and build time dropped from `2h 34m` to `< 46m`.
16. **Don't chain `twrp wipe` right after `twrp install` over ADB:** TWRP's GUI thread stays locked and prints `"Another threaded action is already running"`. Wipe directly via `adb shell "rm -rf /data/dalvik-cache/* /cache/dalvik-cache/* /cache/recovery/*"` and `adb reboot`.
17. **Double-check `minSdk` for Fossify apps & line-start matching in `audio_effects.conf`:** `Fossify Camera` requires Android 10+ (`minSdk=29`) and `Fossify Calculator` bumped to Android 8+ after `v1.0.1` (`minSdk=23`). If patching `audio_effects.conf` for DSPs like JamesDSP, match `\nlibraries {\n` and `\neffects {\n` at start-of-line so you don't accidentally patch the `#    libraries {` example in the top comment block.
18. **Always run a full live hardware & app QA sweep before committing a 40-minute ROM build:** Checking every app (F-Droid repo fetch, Updater HTTPS, Camera HAL, OpenHAL sensors, Air Command capture, Calculator math, Settings → About tablet) live on the tablet first catches bugs in minutes instead of burning CI hours.
19. **Diff CI-built TWRP ramdisks against your hardware-verified build:** When building `twrp-9.0` for `n1axx`/`lt033g` in CI, `omni_n1axx` leaves `ro.product.device=n1axx` (causing Error 7 on `lt033g` ROM zips), uses generic `18D1:D001` USB IDs instead of Samsung `04e8:6860` + `f_acm/instances 0`, and ships Android 9 `adbd` (`libminijail` / SECCOMP issues on Linux 3.4). `build-twrp.yml` now explicitly rewrites `n1axx` → `lt033g` in `prop.default`, installs `twrp/init.recovery.usb.rc`, and bundles the Linux-3.4-safe AOSP Android 25 static `twrp/prebuilt/adbd`.
