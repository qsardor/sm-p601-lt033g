#!/system/bin/sh
export PATH=/sbin:/system/sbin:/system/bin:/system/xbin

# 0. Native /opt (Entware) & /bin symlinks (if /data/opt exists)
if [ -d /data/opt ] && [ ! -e /opt ]; then
  mount -o remount,rw / 2>/dev/null
  ln -sfn /data/opt /opt 2>/dev/null
  ln -sfn /system/bin /bin 2>/dev/null
  mount -o remount,ro / 2>/dev/null
fi

# 1. Delayed hardware & ZRAM bringup (runs after boot_completed & DisplayManager settle)
(
  sleep 20

  # 1.5 GB native ZRAM swap (explicit /system/bin paths for init exec environment)
  if [ -b /dev/block/zram0 ] && ! grep -q zram0 /proc/swaps 2>/dev/null; then
    echo 1610612736 > /sys/block/zram0/disksize
    /system/bin/mkswap /dev/block/zram0 >/dev/null 2>&1
    /system/bin/swapon /dev/block/zram0 >/dev/null 2>&1
  fi

  # eMMC storage tuning
  [ -w /sys/block/mmcblk0/queue/scheduler ] && echo deadline > /sys/block/mmcblk0/queue/scheduler
  [ -w /sys/block/mmcblk0/queue/read_ahead_kb ] && echo 512 > /sys/block/mmcblk0/queue/read_ahead_kb
  [ -w /sys/block/mmcblk0/queue/iostats ] && echo 0 > /sys/block/mmcblk0/queue/iostats
  [ -w /sys/block/mmcblk0/queue/add_random ] && echo 0 > /sys/block/mmcblk0/queue/add_random

  # GPU Mali-T628 MP6: unlock 533 MHz highspeed @ 80% load
  [ -w /sys/devices/platform/mali.0/highspeed_clock ] && echo 533 > /sys/devices/platform/mali.0/highspeed_clock
  [ -w /sys/devices/platform/mali.0/highspeed_load ] && echo 80 > /sys/devices/platform/mali.0/highspeed_load

  # Input: enable finger touchscreen & touchkey boosters; keep unused S-Pen slot in power-save
  [ -w /sys/class/sec/tsp/tsp_booster_enabled ] && echo 1 > /sys/class/sec/tsp/tsp_booster_enabled
  [ -w /sys/class/sec/sec_touchkey/touchkey_booster_enabled ] && echo 1 > /sys/class/sec/sec_touchkey/touchkey_booster_enabled
  [ -w /sys/class/sec/sec_epen/wacom_booster_enabled ] && echo 0 > /sys/class/sec/sec_epen/wacom_booster_enabled
  [ -w /sys/class/sec/sec_epen/epen_saving_mode ] && echo 1 > /sys/class/sec/sec_epen/epen_saving_mode

  # Enable AOSP Freeform Floating Windows (TouchWiz Pop-Up View)
  settings put global enable_freeform_support 1 >/dev/null 2>&1

  # Display mDNIe: disable CABC after DisplayManager finishes init
  [ -w /sys/class/mdnie/mdnie/cabc ] && echo 0 > /sys/class/mdnie/mdnie/cabc
  sleep 15
  [ -w /sys/class/mdnie/mdnie/cabc ] && echo 0 > /sys/class/mdnie/mdnie/cabc
) &

# 2. VM & Writeback Smoothing (3 GB RAM + 1.5 GB ZRAM)
[ -w /proc/sys/vm/swappiness ] && echo 60 > /proc/sys/vm/swappiness
[ -w /proc/sys/vm/vfs_cache_pressure ] && echo 60 > /proc/sys/vm/vfs_cache_pressure
[ -w /proc/sys/vm/dirty_ratio ] && echo 15 > /proc/sys/vm/dirty_ratio
[ -w /proc/sys/vm/dirty_background_ratio ] && echo 5 > /proc/sys/vm/dirty_background_ratio

# 3. Network TCP CC
[ -w /proc/sys/net/ipv4/tcp_congestion_control ] && echo westwood > /proc/sys/net/ipv4/tcp_congestion_control

# 4. First-boot defaults: HeliBoard keyboard, Fossify Messages SMS, and runtime permissions for preinstalled FOSS apps
if [ ! -f /data/local/.p601_apps_init_v1 ]; then
  (
    sleep 25
    if pm path helium314.keyboard >/dev/null 2>&1; then
      ime enable helium314.keyboard/.latin.LatinIME >/dev/null 2>&1
      ime set helium314.keyboard/.latin.LatinIME >/dev/null 2>&1
    fi
    if pm path org.fossify.messages >/dev/null 2>&1; then
      settings put secure sms_default_application org.fossify.messages >/dev/null 2>&1
    fi
    for pkg in org.fossify.gallery org.fossify.clock org.fossify.calendar org.fossify.contacts org.fossify.messages org.fossify.voicerecorder me.zhanghai.android.files net.sourceforge.opencamera org.videolan.vlc org.mozilla.fennec_fdroid helium314.keyboard com.qsardor.p601updater com.qsardor.aircommand; do
      if pm path "$pkg" >/dev/null 2>&1; then
        for p in $(dumpsys package "$pkg" | sed -n '/requested permissions:/,/install permissions:/p' | grep 'android\.permission\.' | sed 's/:.*//; s/ //g' | sort -u); do
          pm grant "$pkg" "$p" >/dev/null 2>&1
        done
      fi
    done
    touch /data/local/.p601_apps_init_v1
  ) &
fi

exit 0
