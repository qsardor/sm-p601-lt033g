<div align="center">

# Samsung Galaxy Note 10.1 2014 Edition 3G (`SM-P601` / `lt033g`)

<img src="docs/sm-p601.jpg" alt="Samsung Galaxy Note 10.1 2014 Edition SM-P601" width="520" />

**`NJH47F.P601XXUFZL1` · `TouchWiz` Unified ROM on Android 7.1.2 · Linux `3.4.113-ShEV-Modern` · TWRP `3.7.0_9-0` · Native Linux Terminal · Built-in OTA Updates**

</div>

<br />

> **Work in progress:** This project is still under active development. The repository is public right now so we can test built-in OTA updates via GitHub Releases end-to-end. Full source-built releases will land once all live patches are merged into the build pipeline.

Found a 2013 **Galaxy Note 10.1 (`SM-P601` / Exynos 5420)** sitting around and thought: *what if we actually make this thing fun to use again?* :)

So me and my AI bro spent a few 2 AM sessions bringing it back to life — building a single unified **TouchWiz-first ROM** (with LineageOS's `Trebuchet` launcher kept as an optional fallback) that bridges the **real Stock TouchWiz 5.1.1** experience (yes, even the water-ripple lockscreen!) onto Android 7.1.2, replaces dusty 2016 AOSP apps with fresh FOSS apps while keeping authentic Stock TouchWiz icons intact, adds built-in **OTA System Updates** right inside **Settings → About tablet → System Update**, tunes the Linux 3.4 kernel with 1.5 GB ZRAM and an open-source Sensor HAL, squeezes modern **TWRP `3.7.0_9-0`** under the 8 MB recovery limit, and turns the built-in terminal into a native Linux environment (`Python 3.14`, `git 2.50`, `opkg`).

> **Repo & Issues:** [`github.com/qsardor/sm-p601-lt033g`](https://github.com/qsardor/sm-p601-lt033g) · [Found a bug? Open an issue](https://github.com/qsardor/sm-p601-lt033g/issues)

---

## Why I Built This (and Yes, AI Helped)

Let me explain why I rebuilt LineageOS around TouchWiz in the first place. I've never liked bare LineageOS's design — it feels soulless and cold, like moving into a brand-new house with empty walls and zero personality. Worse, you end up losing half the cool things your tablet could actually do on Stock ROM. Why should I lose all of that when I can just build it back?

On top of that, this is the most stable, most thoroughly debugged ROM I've ever run on this tablet — tested from every angle.

Yep, it's vibe-coded and written with AI. Got a problem with that? :) If you're an AI hater ready to shout *"AI SLOP"*... go ahead and try building a stable ROM for a 2013 Exynos tablet by yourself. I'm not going to lose my sanity chasing the impossible. Let's be honest: if making a solid ROM were easy, why isn't there a clean, stable one sitting on XDA?

The code works. The ROM works. You don't have to chase dead XDA links anymore. And I'm not dropping this and vanishing — I'll keep updating it as long as I have this tablet, with full step-by-step tutorials so anyone can build or tweak it too. Found a bug? Drop it in [Issues](https://github.com/qsardor/sm-p601-lt033g/issues) and I'll fix it fast — I'm literally using the exact same device.

---

## Contents

| Section | Page | What's inside |
| :--- | :--- | :--- |
| **1. OS & TouchWiz ROM** | [`docs/OS_TOUCHWIZ_ROM.md`](docs/OS_TOUCHWIZ_ROM.md) | Real Stock TouchWiz 5.1.1 ports (`RippleInk`, `SystemUI`, `TouchWizHome_K`, `SecCalculator2_L`), fresh FOSS apps, and `NJH47F.P601XXUFZL1` polish |
| **2. Kernel & Hardware** | [`docs/KERNEL_AND_HARDWARE.md`](docs/KERNEL_AND_HARDWARE.md) | `3.4.113-ShEV-Modern`, cool `2.0 GHz` undervolt, Mali `533 MHz`, `1.5 GB` ZRAM, cool chips we found on the board (`iCE40`, `SiI8240`), and our open-source Sensor HAL |
| **3. TWRP `3.7.0_9-0`** | [`docs/TWRP_3.7_BUILD_GUIDE.md`](docs/TWRP_3.7_BUILD_GUIDE.md) | Squeezing `twrp-9.0` under 8 MB on Linux 3.4, root ADB + Windows MTP, `lt033g` fix, and hands-free OpenRecoveryScript flashing |
| **4. Extras & Terminal** | [`docs/EXTRAS_TERMINAL_AND_TOOLS.md`](docs/EXTRAS_TERMINAL_AND_TOOLS.md) | Native Linux terminal (`Entware` + `opkg` at `/opt`), `p601-info`, built-in `P601Updater` (OTA via GitHub Releases), and system-wide `hosts` adblock |
| **5. Deep-Dive Walkthrough** | [`docs/STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md`](docs/STOCK_TOUCHWIZ_PORTING_WALKTHROUGH.md) | Full step-by-step recipe (OAT deodexing, QMG/9-patch decoding, smali shims, and every facepalm we survived along the way) |

---

## Hardware Passport

| Spec | What's on the board |
| :--- | :--- |
| **SoC** | Samsung Exynos 5420 Octa (`4x Cortex-A15` + `4x Cortex-A7`, 28nm, 32-bit `armv7l`, 4-core IKCS) |
| **GPU** | ARM Mali-T628 MP6 (`r0p1`, OpenGL ES 3.1, `100–533 MHz` DVFS) |
| **Display** | 10.1" `2560×1600` Super Clear PLS LCD (`lp8556` backlight, `lsl122dl01` TCON, `mDNIe` engine) |
| **Memory & Storage** | 3 GB LPDDR3 (`800 MHz` MIF) + `1.5 GB` native ZRAM swap · 32 GB eMMC |
| **Digitizers** | **Atmel maXTouch `mXT1664S`** (touch) + **Wacom `G5SP` EMR** (S-Pen) |
| **Audio** | **Wolfson `WM5102`** (`AdonisUniv Sound Card`) with hardware 5-band `EQ1` & `HPOUT1` headphone amp |
| **Sensors** | Bosch `BMA255` Accel · Bosch `BMG160` Gyro · Asahi Kasei `AK8963C` Mag · Capella `CM3323` RGBW · Semtech `SX9500` Grip |
| **Bonus Silicon** | Broadcom `BCM4335` Wi-Fi/BT · Intel `XMM6262` 3G · Broadcom GPS · **Lattice `iCE40` FPGA** (IR/Barcode) · **Silicon Image `SiI8240`** (MHL 2.0) |

---

## What's Where in the Repo
- `kernel/` — `3.4.113-ShEV-Modern` kernel (1.5 GB ZRAM, `deadline`, `westwood` + `fq_codel`, `/proc/config.gz`).
- `device/` — `device_samsung_lt033g`, clean-room `device/sensors/`, open `device/camera/`, and tuned `mixer_paths_0.xml`.
- `vendor/` — Minimal remaining Exynos 5420 blobs & firmwares (`sensors.universal5420.so` & `libak8963c.so` retired).
- `twrp/` — `lt033g` device tree for **TWRP `3.7.0_9-0`** (`twrp-9.0`, `7.93 MB`, root ADB + MTP).
- `packages/P601Updater/` — Built-in System Update app (Settings integration, GitHub Releases OTA, TWRP handoff, and pre-filled GitHub issue links).
- `ota/` — Static `latest.json` update manifest hosted directly in the repo.
- `patches/` — TouchWiz 5.1.1 SystemUI bridge sources and scripts.
- `docs/` — Separate readable pages for OS, Kernel, TWRP, Extras, and the full porting walkthrough.
- `tools/` — `build_kernel.sh`, `repack_boot.py` (`SEANDROIDENFORCE`), and boot tuning scripts.
- `.github/workflows/` — Cloud CI (`build-rom-los14.yml`, `build-kernel.yml`, `build-twrp.yml` — Node 24 `@v7`).

---

## Building It Yourself
- **Full ROM (GitHub Actions):** Run `Build LineageOS 14.1 ROM (SM-P601 / lt033g)` via `workflow_dispatch`.
- **TWRP `3.7.0_9-0` (GitHub Actions):** Run `Build TWRP 3.7.0_9-0 (SM-P601 / lt033g)` via `workflow_dispatch` (gives you `.img`, Odin `.img.tar`, and `SHA256SUMS.txt`).
- **Kernel Only (Local / WSL2):**
  ```bash
  ./tools/build_kernel.sh
  ```

<br />

*If this gave your old Note 10.1 a second life or saved you a weekend of debugging, drop a star — or break it and open an issue :)*
