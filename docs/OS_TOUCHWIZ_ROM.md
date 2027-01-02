# OS — Real TouchWiz 5.1.1 on Android 7.1.2 (`NJH47F.P601XXUFZL1`)

[← Back to README](../README.md) · [Kernel & Hardware](KERNEL_AND_HARDWARE.md) · [TWRP 3.7.0_9-0](TWRP_3.7_BUILD_GUIDE.md) · [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md) · [Deep-Dive Walkthrough](STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md)

---

## Why This Exists :)
Old tablets feel weirdly empty on bare AOSP — you lose all the charm that made the Note 10.1 fun in the first place. Instead of faking TouchWiz with a random icon pack, **`NJH47F.P601XXUFZL1`** bridges the **actual Stock `P601XXUDQA1` (Android 5.1.1)** native `.so` libraries, deodexed OAT bytecode, and `.qmg`/`.9.qmg` assets right onto Android 7.1.2 (LineageOS 14.1), paired with fresh 32-bit open-source apps baked into `/system`.

## Real Stock TouchWiz 5.1.1 Goodies
- **Water-Ripple Lockscreen (`RippleInk` OpenGL):** The real Stock `libsecveRippleInk.so` running at `48+ FPS` inside `SystemUI`. Also turned off double-tap-to-sleep so you can actually play with the ripples without locking the screen by accident.
- **Quick Settings & SystemUI:** Classic `#00A2C7` Teal-Cyan TouchWiz look, with Quick Settings tile height expanded (`88dp → 118dp`) and tighter vertical padding so tablet tile labels never clip.
- **TouchWiz Home (`TouchWizHome_K`) + Optional Trebuchet:** Unified TouchWiz-first ROM — `TouchWizHome_K` is the default launcher (deodexed against Stock `boot.oat`, with `234` `.qmg` → `.png` and `111` real `.9.png` nine-patches, and the bottom-left **My Files** folder button wired straight to **Material Files**). LineageOS's `Trebuchet` launcher is kept installed as an optional fallback if someone prefers it.
- **TouchWiz Air Command (`TouchWizAirCommand`) + S-Pen Hardware Trigger (`spen_aircmd`):** Uses all 9 real Stock `P601XXUDQA1` `airbutton_global_*.png` fan-wheel assets and Stock `airbutton_open/close.ogg` sounds (Action Memo, Smart Select, Screen Write with `READ_FRAME_BUFFER`, Pen Window, and QS Tile). A lightweight zero-CPU native daemon (`/system/bin/spen_aircmd`) watches `sec_e-pen` (`/dev/input/event10`) and launches Air Command when you press the S-Pen side button while hovering or pull the S-Pen out of the slot.
- **Wallpapers, Boot & Font:** Stock `WallpaperPicker` + `framework-res` wallpapers, 24 FPS `bootanimation.zip`, classic `PowerOn.wav`, and `SamsungSans`.

## Fresh `/system` Apps (Old 2016 AOSP Apps Replaced)
Old 2016 AOSP / LineageOS system apps (`LatinIME`, `Gallery2`, `DeskClock`, `Calendar`, `Contacts`, `messaging`, `Recorder`, `Email`, `Exchange2`, `Updater`/`CMUpdater`, `LockClock`, `PhotoTable`, `BasicDreams`, `Development`, `LiveWallpapersPicker`, `PicoTts`, `HTMLViewer`, `ExactCalculator`, `Jelly`, `Browser`, `Eleven`, `CMFileManager`, `Snap`, `Camera2`, plus dead 2016 weather providers) were replaced with modern open-source apps baked into `/system/app/` (with all runtime permissions granted):
- **TouchWiz-Themed Fossify & Camera Suite (Android 7.1 final compatible builds, wearing 8 real Stock TouchWiz 5.1.1 icons decoded from `.qmg`/`.astc` at standard `mdpi`–`xxxhdpi` densities):**
  - **Gallery:** `Fossify Gallery 1.2.1` (Stock `SecGallery2013` yellow flower icon)
  - **Clock:** `Fossify Clock 1.1.0` (Stock `SecTabletClockPackage` icon)
  - **Calendar:** `Fossify Calendar 1.0.3` (Stock `S Planner` `31` icon)
  - **Contacts:** `Fossify Contacts 1.0.1` (Stock `SecContacts` icon)
  - **Messages:** `Fossify Messages 1.0.1` (Stock `SecMms` icon, default SMS app)
  - **Voice Recorder:** `Fossify Voice Recorder 1.0.0` (Stock Samsung blue microphone icon)
  - **Calculator:** `Fossify Calculator 1.0.1` (final Android 7.1-compatible release, Stock TouchWiz `SecCalculator2_L` icon)
  - **Camera:** `Open Camera 1.57.1` (GPLv3, `resources.arsc` label patched to `"Camera"` + Stock `SamsungCamera2` icon — `Fossify Camera` requires Android 10+)
- **Browser, Media & Tools (original signatures preserved for F-Droid updates):**
  - **Browser:** `Fennec 143.0.3` (GeckoView 143, `armeabi-v7a`)
  - **App Store:** Original `F-Droid 2.0.3`
  - **Media & Files:** `VLC`, `Material Files`
  - **Audio DSP:** `JamesDSP` (`v4.01` native `libjamesdsp.so` + `v9.5` UI, GPLv3 — replaces `AudioFX`, works on Speaker, Headset, and Bluetooth)
  - **Keyboard:** `HeliBoard` (enabled as default IME; old AOSP `LatinIME` removed)
- **Terminal:** Original LineageOS `Terminal` paired with native Entware (`/opt`) — see [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md)
- **Built-in OTA Updates (`P601Updater`):** Lives in `/system/priv-app/P601Updater/` and stays hidden from the App Drawer — opens right from **Settings → About tablet → System Update**. Checks `ota/latest.json`, downloads updates straight from GitHub Releases, verifies SHA-256, hands off to TWRP via OpenRecoveryScript (`android.permission.RECOVERY`), and opens pre-filled GitHub Issues with device, kernel, and memory info.

## Little Fixes That Make Daily Use Nice
- **OS Release Name:** Changed build release type from `UNOFFICIAL` to `TouchWiz` (`14.1-20261231-TouchWiz-lt033g`).
- **Updated HTTPS & WebView:** System WebView is on Chromium `119.0.6045.134` (the final WebView release supporting Android 7.1), and `/system/etc/security/cacerts` is updated to the current 2026 Mozilla root CA bundle (`113` certificates). Security patch level remains honestly reported at `2021-06-05` (no spoofed `build.prop` dates).
- **IR Blaster Bootloop:** Fixed `/sys/class/sec/sec_ir/ir_send` permissions (`chown system radio`, `0660`) so `ConsumerIrService` stays happy.
- **Camera HAL:** Open-source `exynos5420` camera wrapper (`device/camera/`).
- **GPS & Modem:** Added `LineageOS/android_external_stlport` (`cm-14.1`) so `gpsd`, `rild`, and `cpboot-daemon` have `libstlport.so`.
- **Offline Charger:** Switched `service charger` to `/sbin/healthd -c` so unplugging while powered off shuts down cleanly.
- **SELinux-Friendly Boot Tuning:** Native `/system/etc/init/p601_tune.rc` (`on property:sys.boot_completed=1`, `seclabel u:r:sudaemon:s0`) runs `/system/bin/p601_tune.sh` in `Enforcing` mode with **0 AVC denials**.
- **32-Bit Snappiness:** ARMv7 AOT `speed` pre-compile (`cmd package compile -m speed -f`), `sm fstrim`, `0.75x` animation scales, and `persist.sys.root_access=3` (Apps + ADB root).

## Build Info (`build.prop`)
```properties
ro.build.display.id=NJH47F.P601XXUFZL1
ro.cm.releasetype=TouchWiz
ro.cm.display.version=14.1-20261231-TouchWiz-lt033g
ro.rom.build_id=NJH47F.P601XXUFZL1
ro.rom.source_url=https://github.com/qsardor/sm-p601-lt033g
ro.rom.issues_url=https://github.com/qsardor/sm-p601-lt033g/issues
ro.rom.docs_url=https://github.com/qsardor/sm-p601-lt033g/tree/main/docs
```

Curious how every piece was extracted and bridged? All the nerdy details live in [`STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md`](STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md).
