# Building Modern TWRP `3.7.0_9-0` for SM-P601 (`lt033g`)

[← Back to README](../README.md) · [OS & TouchWiz ROM](OS_TOUCHWIZ_ROM.md) · [Kernel & Hardware](KERNEL_AND_HARDWARE.md) · [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md)

Hey there! This is the story (and completely reproducible recipe) of how my AI bro and I convinced a 2013 **Samsung Galaxy Note 10.1 2014 Edition 3G (`SM-P601` / `lt033g` / Exynos 5420 / Linux 3.4)** to run modern **TWRP `3.7.0_9-0`** (`twrp-9.0` branch) — built fresh from source via GitHub Actions and gently folded into an 8 MB partition like a piece of very stubborn origami.

Grab some coffee; we solved all the fun Linux 3.4 and tight-partition puzzles so you don't have to.

---

## 1. Why This Guide Exists
Half the old `lt033g` TWRP links on XDA and AndroidFileHost have quietly vanished into internet history. Rather than hunting through sketchy mirror sites, `.github/workflows/build-twrp.yml` builds `TWRP 3.7.0_9-0` cleanly from source and hands you:
- **`twrp-3.7.0_9-0-lt033g.img`** (raw image for TWRP / `dd` / Heimdall)
- **`twrp-3.7.0_9-0-lt033g.img.tar`** (Odin `AP`-slot flashable archive)
- **`SHA256SUMS.txt`**

## 2. One-Click Cloud Build (GitHub Actions)
No local 150 GB AOSP tree required:
1. Fork or clone this repository.
2. Head over to **Actions → `Build TWRP 3.7.0_9-0 (SM-P601 / lt033g)` → Run workflow** (`workflow_dispatch`).
3. Grab a snack for ~21 minutes, then download the `twrp-3.7.0_9-0-lt033g-<sha>` artifact when it turns green.

---

## 3. Squeezing Into 8 MB & Dodging Linux 3.4 Traps

### A. Fitting Inside the 8 MB (`8,388,608` B) `RECOVERY` Partition
`/dev/block/platform/dw_mmc.0/by-name/RECOVERY` (`mmcblk0p10`) is strictly **8,388,608 bytes**. A naive `twrp-9.0` build happily spits out a **19 MB** image (`5.3 MB` GZIP kernel + `13.7 MB` GZIP ramdisk), which definitely isn't going to fit without a good laugh and a shrink ray.

**How we got it down to `~7.8 MB`:**
1. **Start from `recovery_lt03_defconfig`** (instead of `lineageos_lt033g_defconfig`). Trying to hand-trim Exynos drivers out of the full OS defconfig quickly upsets board files like `arch/arm/mach-exynos/dev-fimc-is.c`.
2. **LZMA-compress both the kernel and ramdisk:**
   - Kernel: `CONFIG_KERNEL_LZMA=y`, `CONFIG_RD_LZMA=y`, `CONFIG_DECOMPRESS_LZMA=y` (`~2.8 MB` `zImage`).
   - Ramdisk: Repack `recovery/root` via `mkbootfs` + `lzma -9` (`~5.3 MB`).
3. **Kindly escort non-essential recovery bloat out the door:**
   - `TW_INCLUDE_CRYPTO := false`, `TW_INCLUDE_NTFS_3G := false`, `TARGET_USERIMAGES_USE_F2FS := false`, `TW_EXTRA_LANGUAGES := false`, `TW_EXCLUDE_SUPERSU := true`, `TW_EXCLUDE_TWRPAPP := true`.
   - Drop `sbin/libclang_rt.ubsan_standalone-arm-android.so` (2 MB), `sbin/charger` (1 MB), and `sbin/bash` (0.6 MB) right before `mkbootfs`.
4. **Say hi to Samsung's bootloader:** Append `SEANDROIDENFORCE` (16 bytes) to `recovery.img` before packing the `.img.tar`.

### B. Teaching Android 9 (`twrp-9.0`) Build Rules to Play Nice With a 2016 Device Tree
- **Skip `BOARD_CUSTOM_BOOTIMG_MK`:** The old 2016 `mkbootimg.mk` causes Ninja to complain about `boot.img missing` under `twrp-9.0`. Packing directly with `mkbootfs` + `lzma -9` + `mkbootimg` keeps everyone happy.
- **Relocated `tzdata`:** Copy `system/timezone/.../tzdata` to `bionic/libc/zoneinfo/tzdata` before running `mka recoveryimage` so the base `twrp-9.0` product makefiles find it right where they expect.

### C. Getting USB ADB + MTP Working on Linux 3.4 + Android 9 TWRP
Running Android 9 TWRP on a Linux 3.4 Exynos 5420 kernel gave us a fun three-layer puzzle for USB ADB and MTP:
1. **`CONFIG_USB_FUNCTIONFS=y`:** Android 9's `sbin/adbd` moved on from legacy `/dev/android_adb` and strictly wants `/dev/usb-ffs/adb` (`functionfs`), which starts off disabled in `recovery_lt03_defconfig`.
2. **`CONFIG_USB_ANDROID_SAMSUNG_MTP=y`:** Also turned off by default in `recovery_lt03_defconfig` — turning it on stops the `E:[MTP] Failed to start usb driver!` error on `/dev/mtp_usb`.
3. **SELinux `Permission denied` on `android_usb` at boot:** Android 9's `sepolicy` expects `configfs`, so `init` hits `Permission denied` when writing `/sys/class/android_usb/android0/*` and `f_acm/instances 0` before TWRP switches SELinux to permissive later in boot. Samsung's Exynos 5420 bootloader politely ignores `androidboot.selinux=permissive` in the bootimg header, so it has to live directly inside **`CONFIG_CMDLINE`** (`CONFIG_CMDLINE_EXTEND=y` + `CONFIG_SECURITY_SELINUX_BOOTPARAM=y`).

### D. Making the Recovery UI Feel Snappy at `2560×1600`
TWRP (`minuitwrp`) renders purely on the CPU framebuffer (no GPU acceleration here). So `twrp/init.recovery.universal5420.rc` nudges the interactive governor up from the sleepy `600 MHz` default to **`1.5 GHz`** (`boost 1`, `go_hispeed_load 50`, `io_is_busy 1`) — much nicer to poke around in.

---

## 4. Flashing & Rollback Safety
Before flashing anything new, grab a quick safety copy of your current `RECOVERY` partition — future you will appreciate it:
```bash
adb shell "su -c 'dd if=/dev/block/platform/dw_mmc.0/by-name/RECOVERY of=/sdcard/RECOVERY_backup.img bs=4096'"
adb pull /sdcard/RECOVERY_backup.img
```
- **Flash via Odin (Download Mode):** Drop `twrp-3.7.0_9-0-lt033g.img.tar` into the `AP` slot (uncheck *Auto Reboot* if you want to hop straight into TWRP with `Power + Home + Volume Up`).
- **Flash via Root ADB:** Push `twrp-3.7.0_9-0-lt033g.img`, check its SHA-256 against `SHA256SUMS.txt`, write it to `/dev/block/platform/dw_mmc.0/by-name/RECOVERY`, run `sync`, and then `adb reboot recovery`.

---

## 5. Post-Build Hardening & Hardware Verification (All Passing!)

Once the image actually booted on real hardware (`SM-P601`, `4300ae79beaa9041`), four more classic 2 AM bugs popped up to say hello — and got sorted out:

1. **Device Identity (`n1axx -> lt033g`):** Make sure `ro.product.device=lt033g`, `ro.build.product=lt033g`, and `ro.product.name=omni_lt033g` are set in both `default.prop` and `prop.default`, or `updater-script` device assertions will throw Error 7 at you.
2. **Root `adbd` (`uid=0`) on Linux 3.4 + Android 9 Ramdisk:**
   - Android 9's native `adbd` goes `offline` over Linux 3.4's `f_fs` v1 FunctionFS.
   - Android 7.1.2's static `adbd` chats with Linux 3.4 `f_fs` just fine, *but* drops to `uid=2000 (shell)` because it can't parse Android 9's split `/dev/__properties__` format — which leaves `twrp` CLI commands hanging.
   - **What worked:** Keep the Linux 3.4-friendly `adbd`, patch `0x8642` (`beq.w 0x876c` → `b.w 0x876c`, keeping root capabilities), and **NOP out** the `minijail_change_gid(2000)` / `minijail_change_uid(2000)` calls (`0x876c..0x877f` → `bf00`). *(Quick heads-up from trial and error: passing `0` to `minijail_change_uid`/`gid` won't fly because `libminijail` explicitly aborts on `uid==0`/`gid==0`, and jumping to `--root_seclabel=u:r:su:s0` won't work either since `su` isn't in `twrp-9.0` `sepolicy`.)*
   - Always give patched `adbd` a quick sanity check locally with `qemu-arm -strace` before flashing.
3. **LZMA Ramdisk Format:** Pack `ramdisk-recovery.cpio` with plain `lzma -9 -c` (standard pipe). Avoid overwriting the 8-byte uncompressed size field inside a Python `lzma.FORMAT_ALONE` stream — Linux 3.4 `unlzma` isn't a fan and will happily bootloop recovery.
4. **Permissions & Symlinks:** Run `chmod -R a+rX sbin system etc` and make sure `/system/bin/sh -> /sbin/sh` and `/system/bin/linker -> /sbin/linker` are in place.

### Verified Hardware Test Matrix (`twrp-3.7.0_9-0-lt033g.img`, `7.93 MB`, SHA-256 `87f73b7d...`)
- **USB ADB + Windows MTP:** `recovery` (`uid=0(root)`, `gid=0(root)`) and `WPD: SM-P601` working side by side.
- **`twrp` CLI & Partition Mounts:** `twrp mount system`, reading `/system/build.prop`, `twrp unmount system`, plus `/data`, `/cache`, and `/sdcard` — all green.
- **USB Transfer Integrity:** 5 MB `adb push` + `adb pull` came back with a bit-for-bit SHA-256 match.
- **Live Backup:** `twrp backup B` knocked out an `8 MB` Boot backup + SHA-2 digest in 2 seconds (`8 MB/s`).
- **Hands-Free OpenRecoveryScript (OTA Engine):** Picked up `/cache/recovery/openrecoveryscript` on boot, ran it, cleaned up the script, and auto-rebooted straight back into Android with zero screen taps.

### Honest Known Limitations
Because keeping it real matters:
- **UI Frame Rate (~10–15 FPS on swipes):** TWRP (`minuitwrp`) pushes `2560×1600` `RGBA_8888` (`16.4 MB/frame`) on CPU `fbdev` alone. The `1.5 GHz` interactive governor boost gives us the smoothest ride this 2013 framebuffer can manage.
- **Trimmed to Fit 8.00 MB:** `f2fs`, `NTFS-3G`, `bash`, `ubsan`, `charger` (the bootloader handles offline charging anyway), and Android 9 device encryption (`FDE/FBE`) are left out on purpose so the image fits comfortably.
- **Download Mode Flashing:** `heimdall` v2.1.0 over WSL2 `usbipd` stumbles on `SESSION_TOTAL_BYTES` with Exynos 5420, so root `adb` (`dd`) is the comfy choice for routine updates, and native Windows Odin3 / SamFwTool is your friend for emergency Download Mode recovery.
