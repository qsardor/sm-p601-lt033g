# Extras — Native Linux Terminal, 0-API Updater & Adblock

[← Back to README](../README.md) · [OS & TouchWiz ROM](OS_TOUCHWIZ_ROM.md) · [Kernel & Hardware](KERNEL_AND_HARDWARE.md) · [TWRP 3.7.0_9-0](TWRP_3.7_BUILD_GUIDE.md)

---

## 1. Making the Built-In Terminal Actually Fun (Native Entware at `/opt`)
Out of the box, Android's built-in terminal can barely do anything. Rather than spinning up Termux or a `chroot`/`proot` container (and keeping `/system/bin/sh` untouched so Android boots happily), SM-P601 runs **Entware (`armv7sf-k3.2`, glibc 2.27)** as real native ARMv7 Linux binaries right inside the built-in **`Terminal`** app and `adb shell`.

### How It Works Under the Hood
- **Boot Symlinks (Zero `boot.img` Edits):** `/system/bin/p601_tune.sh` creates `/opt -> /data/opt` and `/bin -> /system/bin` automatically at boot.
- **Real Package Manager (`opkg` / `pkg`):** 2,000+ prebuilt ARMv7 packages compiled for Linux 3.2/3.4 kernels, with its own glibc 2.27 neatly tucked inside `/opt/lib` so it never steps on Android's toes.
- **Works Non-Root AND Root (SELinux `Enforcing`):** `/data/opt` is labeled `u:object_r:system_file:s0` so normal Terminal sessions run `/opt/bin/*` directly — and typing `su` (`persist.sys.root_access=3`) drops you right into `root@p601 #` whenever you want full power.
- **Pre-Installed Toys (Live-Verified):**
  - `Python 3.14.7`, `git 2.50.1`, `curl 8.23.0` (`OpenSSL 3.5.9` + HTTP/2 + `ca-certificates`), `wget-ssl 1.25.0`, `openssh-client 10.6_p1`, `tmux 3.8`, `jq 1.8.2`, `file 5.45`, `tree 2.3.1`
  - Plus `/system/xbin/` staples: `bash`, `nano`, `vim`, `htop`, `rsync`, `sqlite3`, `strace`, `tcpdump`, `7z`, `zip`, `unzip`

### Handy Shortcuts (`/system/etc/mkshrc`)
| Command | What it does |
| :--- | :--- |
| `p601-info` | Instant dashboard showing build ID, kernel, SELinux, RAM + ZRAM, clocks, and Entware package count |
| `pkg update` / `pkg install <name>` | Runs `/opt/bin/opkg` (via `su` if non-root) and auto-relabels `/data/opt` so new tools work immediately under SELinux `Enforcing` |
| `su` | Drops straight into `root@p601 #` with `/opt/bin` already in `PATH` |

---

## 2. 0-API `P601Updater` & Hands-Free TWRP OTA (`packages/P601Updater/`)
`P601Updater` (`/system/priv-app/P601Updater/P601Updater.apk`) is a lightweight pure-Java API 25 app — **no server, no API key, no rate limits**:
- **Static JSON Check:** Reads `https://raw.githubusercontent.com/qsardor/sm-p601-lt033g/main/ota/latest.json` directly.
- **Hands-Free Self-Flash:** Downloads the release ZIP, verifies its SHA-256 hash, writes `/cache/recovery/openrecoveryscript`, and reboots into TWRP `3.7.0_9-0` — which flashes the ZIP, wipes cache, and boots right back into Android while you grab coffee.
- **1-Tap Bug Report:** Opens a pre-filled GitHub Issue with Build ID (`NJH47F.P601XXUFZL1`), Android version, kernel string, and RAM/ZRAM stats.

---

## 3. System-Wide Ad & Tracker Blocking
- **StevenBlack Unified `hosts`:** `85,524` blocked ad/tracker domains (`92,361` lines) right in `/system/etc/hosts` — zero background VPN battery drain.
