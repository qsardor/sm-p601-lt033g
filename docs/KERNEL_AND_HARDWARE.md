# Kernel (`3.4.113-ShEV-Modern`) & Hardware Fun

[← Back to README](../README.md) · [OS & TouchWiz ROM](OS_TOUCHWIZ_ROM.md) · [TWRP 3.7.0_9-0](TWRP_3.7_BUILD_GUIDE.md) · [Extras & Terminal](EXTRAS_TERMINAL_AND_TOOLS.md)

---

## Kernel Highlights (`kernel/`)
- **Base:** Modernized `3.4.113-ShEV-Modern` (`cm-14.1` Exynos 5420)
- **Memory:** Native ARMv7 **1.5 GB ZRAM** (`mm/zsmalloc`, `/dev/block/zram0` = `1,535 MB`), started automatically on boot via `/system/etc/init/p601_tune.rc` → `/system/bin/p601_tune.sh` under SELinux `Enforcing` (0 AVC denials)
- **I/O & Network:** `deadline` scheduler (`read_ahead_kb=512`), `westwood` TCP + `fq_codel`, `/proc/config.gz` enabled, debug bloat trimmed (`-353 KB` `zImage`)

---

## Unlocking the Fun Stuff on Exynos 5420

### 1. Why Stock Stopped at `1.9 GHz` — and Our Cool `2.0 GHz` Undervolt
Peeking at `/sys/devices/system/cpu/cpu0/cpufreq/UV_mV_table` on live silicon tells the whole story:

| Frequency | Stock Voltage | Tuned (`p601_tune.sh`) | Note |
| :--- | :--- | :--- | :--- |
| `2.1 GHz` | `1362 mV` | `1337 mV` | Sitting in the kernel table |
| **`2.0 GHz`** | **`1362 mV`** (`+125 mV` jump) | **`1312 mV` (`-50 mV`)** | **Active max — stays around `34°C` under load** |
| `1.9 GHz` | `1237 mV` | `1212 mV` (`-25 mV`) | Stock ceiling |
| `1.8 GHz` – `100 MHz` | Stock ASV | `-25 mV` across lower steps | Runs nice and cool |

Since dynamic power scales with $P \propto V^2 \cdot f$, Samsung's `+125 mV` jump at `2.0 GHz` added ~25–30% more heat for ~5% more clock. Pairing `2.0 GHz` with `-50 mV` (`1312 mV`) and bumping `interactive/hispeed_freq` from `600 MHz` (Cortex-A7) to **`1.2 GHz`** (wakes up Cortex-A15 right when you touch the screen) keeps everything feeling crisp at `34–35°C`.

### 2. GPU, Display, Audio & Touch Tweaks
- **Mali-T628 MP6 GPU:** Bumped `highspeed_clock` from `480 MHz @ 95%` load to **`533 MHz @ 80%` load** (`100–533 MHz` DVFS).
- **Display `mDNIe`:** Switched off Content Adaptive Backlight Control (`mdnie/cabc = 0`) so the `2560×1600` screen stops randomly pumping brightness and contrast.
- **Wolfson `WM5102` Speakers:** Gently raised `Speaker Digital Volume` (`127 → 130`) in `mixer_paths_0.xml`. Hardware 5-band EQ (`EQ1`) and `HPOUT1` headphone gain (`0–191`) are also right there via `tinymix`.
- **Touch & S-Pen:** Turned on `tsp_booster_enabled = 1` and `touchkey_booster_enabled = 1`; kept `epen_saving_mode = 1` / `wacom_booster_enabled = 0` so an empty pen slot saves battery while passive Galaxy Note S-Pens still work automatically.

### 3. Cool Chips We Found on the Board (Live I2C Audit)
- **Lattice `iCE40` FPGA (`22-006c: ice4`):** A tiny on-board FPGA that powers both the universal **IR Blaster** (`/sys/class/sec/sec_ir`) and **Optical Barcode Beaming** (`/sys/class/sec/sec_barcode_emul`).
- **Silicon Image `SiI8240` (`10-0039..64`):** Hardware **MHL 2.0** 1080p HDMI video + audio out over micro-USB.
- **Capella `CM3323` (`3-0010`):** True 4-channel RGBW ambient light + Kelvin (CCT) sensor.
- **Semtech `SX9500` (`4-0028`):** Frame-integrated body/grip proximity sensor.
- **Built-In Charge Cap (`/sys/class/power_supply/battery/store_mode`):** Hardware demo/kiosk charge limit so you can leave it plugged in on a desk without puffing the battery.

---

## Clean-Room Open-Source Sensor HAL (`device/sensors/`)
Replaced Samsung's closed `sensors.universal5420.so` (29 KB) and `libak8963c.so` with a fresh, zero-warning C++11 **Android Sensor HAL 1.3** (`SENSORS_DEVICE_API_VERSION_1_3`), calibrated live on SM-P601 hardware:
- **`BMA255` Accel (`event4`):** `REL_X/Y/Z`, identity axis, `9.80665 / 1024 m/s²/LSB` (matches stock 1:1).
- **`BMG160` Gyro (`event5`):** Reads `REL_RX/RY/RZ`, `16.4 LSB/(°/s)` → `rad/s`.
- **`AK8963C` Mag + Uncal (`event6`):** 16-bit `0.15 µT/LSB`, reads factory Fuse ROM ASA from `/sys/class/sensors/magnetic_sensor/asa`, plus open-source hard-iron bias tracking.
- **`CM3323` Light (`event7`) & `SX9500` Grip (`event8`):** On-change `REL_MISC` + wake-pipe `META_DATA_FLUSH_COMPLETE`.

### Open-Source Scorecard

| Component | Status | Notes |
| :--- | :--- | :--- |
| `sensors.universal5420.so` | **Open-Source (Clean-Room)** | Built from `device/sensors/sensors.cpp`; no `libak8963c.so` needed |
| `lights`, `power`, `consumerir`, `hwcomposer`, `memtrack`, `macloader`, `wifiloader` | **Open-Source** | Built from source in LineageOS / `hardware/samsung` |
| `camera.universal5420.so` | **Partial** | Open wrapper in `device/camera/`; `libexynoscamera.so` + ISP firmware closed |
| `audio.primary.universal5420.so` | **Partial** | Open HAL + `WM5102` driver; SRP DSP firmware (`srp_*.bin`) & `liblvve*` closed |
| `gps.universal5420.so` / `libGLES_mali.so` / `cbd` + `libsec-ril.so` | **Closed** | Broadcom `gpsd`, Mali 3.4 `mali_kbase` (Panfrost needs mainline DRM), XMM6262 RIL |

---

## Building the Kernel Locally (WSL2 / Linux)
```bash
./tools/build_kernel.sh
```
Or just hit **Build Kernel** in GitHub Actions (`workflow_dispatch`).
