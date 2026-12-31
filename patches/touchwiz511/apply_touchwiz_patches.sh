#!/bin/bash
set -euo pipefail
# Injects authentic Stock P601XXUDQA1 SamsungSans fonts and TouchWiz 5.1.1 UI SFX at compile time.
# Real Stock libsecveRippleInk.so, SystemUI.apk, framework-res.apk, WallpaperPicker.apk,
# TouchWizHome_K.apk, SecCalculator2_L.apk, and 24fps Samsung bootanimation.zip are staged from
# device/samsung/lt033g/touchwiz511/prebuilt/ (no fake Java ripple substitutes).
TOP="${1:-$PWD}"

echo "=== [TouchWiz 5.1.1] Injecting Authentic P601XXUDQA1 Fonts & UI Audio ==="
TW_DIR="$TOP/device/samsung/lt033g/touchwiz511"
if [ -d "$TW_DIR" ]; then
  if [ -d "$TOP/external/roboto-fonts" ]; then
    cp -f "$TW_DIR/fonts/SamsungSans-Regular.ttf" "$TOP/external/roboto-fonts/Roboto-Regular.ttf"
    cp -f "$TW_DIR/fonts/SamsungSans-Medium.ttf" "$TOP/external/roboto-fonts/Roboto-Medium.ttf"
    cp -f "$TW_DIR/fonts/SamsungSans-Bold.ttf" "$TOP/external/roboto-fonts/Roboto-Bold.ttf"
    cp -f "$TW_DIR/fonts/SECRobotoLight-Regular.ttf" "$TOP/external/roboto-fonts/Roboto-Light.ttf"
    echo "Injected authentic SamsungSans typography into external/roboto-fonts/"
  fi

  if [ -d "$TOP/frameworks/base/data/sounds/effects/ogg" ]; then
    for sfx in Effect_Tick.ogg Lock.ogg Unlock.ogg LowBattery.ogg KeypressStandard.ogg KeypressSpacebar.ogg KeypressDelete.ogg KeypressReturn.ogg camera_click.ogg; do
      [ -f "$TW_DIR/audio/ui/$sfx" ] && cp -f "$TW_DIR/audio/ui/$sfx" "$TOP/frameworks/base/data/sounds/effects/ogg/$sfx"
    done
    echo "Injected authentic TouchWiz 5.1.1 UI SFX into frameworks/base/data/sounds/"
  fi
fi
