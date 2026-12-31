# OS — Real TouchWiz 5.1.1 on Android 7.1.2 (`NJH47F.P601XXUFZL1`)

[← Back to README](../README.md) · [Kernel & Hardware](KERNEL_AND_HARDWARE.md) · [TWRP 3.7.0_9-0](TWRP_3.7_BUILD_GUIDE.md) · [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md) · [Deep-Dive Walkthrough](STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md)

---

## Why This Exists :)
Old tablets feel weirdly empty on bare AOSP — you lose all the charm that made the Note 10.1 fun in the first place. Instead of faking TouchWiz with a random icon pack, **`NJH47F.P601XXUFZL1`** bridges the **actual Stock `P601XXUDQA1` (Android 5.1.1)** native `.so` libraries, deodexed OAT bytecode, and `.qmg`/`.9.qmg` assets right onto Android 7.1.2 (LineageOS 14.1), paired with fresh 32-bit open-source apps baked into `/system`.

## Real Stock TouchWiz 5.1.1 Goodies
- **Water-Ripple Lockscreen (`RippleInk` OpenGL):** The real Stock `libsecveRippleInk.so` running at `48+ FPS` inside `SystemUI`. Also turned off double-tap-to-sleep so you can actually play with the ripples without locking the screen by accident.
- **Quick Settings & SystemUI:** Classic `#00A2C7` Teal-Cyan TouchWiz look and feel.
- **TouchWiz Home (`TouchWizHome_K`):** Deodexed against Stock `boot.oat`, with `234` `.qmg` → `.png` and `111` real `.9.png` nine-patches. Also wired the bottom-left **My Files** folder button straight to **Material Files** so it opens smoothly instead of crashing.
- **TouchWiz Calculator (`SecCalculator2_L`):** Real Stock Lollipop tablet calculator, deodexed and working smoothly.
- **Wallpapers, Boot & Font:** Stock `WallpaperPicker` + `framework-res` wallpapers, 24 FPS `bootanimation.zip`, classic `PowerOn.wav`, and `SamsungSans`.

## Fresh `/system` Apps (13 Dusty 2016 Apps Cleaned Out)
- **Browser:** `Fennec 143.0.3` (GeckoView 143, `armeabi-v7a`)
- **App Store:** Original `F-Droid 2.0.3` (with `libandroidx.graphics.path.so`)
- **Media & Files:** `VLC`, `Material Files`, `OpenCamera`
- **Keyboard:** `HeliBoard`
- **Terminal:** Original LineageOS `Terminal` supercharged with native Entware (`/opt`) — see [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md)
- **Updater & Bug Reporter:** `P601Updater` (`/system/priv-app/P601Updater/`) — checks a tiny static `ota/latest.json` (no API key), verifies SHA-256, lets TWRP auto-flash hands-free, and opens a pre-filled GitHub issue if something breaks.

## Little Fixes That Make Daily Use Nice
- **IR Blaster Bootloop:** Fixed `/sys/class/sec/sec_ir/ir_send` permissions (`chown system radio`, `0660`) so `ConsumerIrService` stays happy.
- **Camera HAL:** Open-source `exynos5420` camera wrapper (`device/camera/`).
- **GPS & Modem:** Added `LineageOS/android_external_stlport` (`cm-14.1`) so `gpsd`, `rild`, and `cpboot-daemon` have `libstlport.so`.
- **Offline Charger:** Switched `service charger` to `/sbin/healthd -c` so unplugging while powered off shuts down cleanly.
- **SELinux-Friendly Boot Tuning:** Native `/system/etc/init/p601_tune.rc` (`on property:sys.boot_completed=1`, `seclabel u:r:sudaemon:s0`) runs `/system/bin/p601_tune.sh` in `Enforcing` mode with **0 AVC denials**.
- **32-Bit Snappiness:** ARMv7 AOT `speed` pre-compile (`cmd package compile -m speed -f`), `sm fstrim`, `0.75x` animation scales, and `persist.sys.root_access=3` (Apps + ADB root).

## Build Info (`build.prop`)
```properties
ro.build.display.id=NJH47F.P601XXUFZL1
ro.rom.build_id=NJH47F.P601XXUFZL1
ro.rom.source_url=https://github.com/qsardor/sm-p601-lt033g
ro.rom.issues_url=https://github.com/qsardor/sm-p601-lt033g/issues
ro.rom.docs_url=https://github.com/qsardor/sm-p601-lt033g/tree/main/docs
```

Curious how every piece was extracted and bridged? All the nerdy details live in [`STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md`](STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md).
