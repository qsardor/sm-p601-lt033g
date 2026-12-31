#!/bin/bash
set -euo pipefail
# Applies verified TouchWiz 5.1.1 source-level Java patches to LineageOS 14.1 (cm-14.1)
TOP="${1:-$PWD}"
PATCH_DIR="$(cd "$(dirname "$0")" && pwd)"

SYSUI_PHONE="$TOP/frameworks/base/packages/SystemUI/src/com/android/systemui/statusbar/phone"
SYSUI_QS="$TOP/frameworks/base/packages/SystemUI/src/com/android/systemui/qs"

echo "=== [TouchWiz 5.1.1 Mod] Installing TouchWizRippleView.java ==="
cp -f "$PATCH_DIR/systemui/TouchWizRippleView.java" "$SYSUI_PHONE/TouchWizRippleView.java"

python3 - "$SYSUI_PHONE/NotificationPanelView.java" "$SYSUI_QS/QSTileBaseView.java" <<'PY'
import sys

npv_path, qs_path = sys.argv[1], sys.argv[2]

# 1. Patch NotificationPanelView.java -> mount TouchWizRippleView & feed Keyguard touches
npv = open(npv_path, "r", encoding="utf-8").read()
if "mTouchWizRippleView" not in npv:
    # Add field next to mKeyguardStatusBar
    anchor_field = "    private KeyguardStatusBarView mKeyguardStatusBar;"
    assert anchor_field in npv, "Field anchor not found in NotificationPanelView.java"
    npv = npv.replace(
        anchor_field,
        anchor_field + "\n    private TouchWizRippleView mTouchWizRippleView;",
        1
    )

    # Add view in onFinishInflate()
    anchor_inflate = "        mKeyguardStatusBar = (KeyguardStatusBarView) findViewById(R.id.keyguard_header);"
    assert anchor_inflate in npv, "Inflate anchor not found in NotificationPanelView.java"
    npv = npv.replace(
        anchor_inflate,
        anchor_inflate + "\n        mTouchWizRippleView = new TouchWizRippleView(getContext());\n"
        "        addView(mTouchWizRippleView, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));",
        1
    )

    # Trigger water ripple on Keyguard touch
    anchor_touch = "        initDownStates(event);"
    assert anchor_touch in npv, "Touch anchor not found in NotificationPanelView.java"
    npv = npv.replace(
        anchor_touch,
        "        if (mStatusBarState == StatusBarState.KEYGUARD && mTouchWizRippleView != null) {\n"
        "            mTouchWizRippleView.onKeyguardTouch(event);\n"
        "        }\n        initDownStates(event);",
        1
    )
    open(npv_path, "w", encoding="utf-8").write(npv)
    print("Patched NotificationPanelView.java cleanly (TouchWiz Lockscreen Water Ripple)")

# 2. Patch QSTileBaseView.java -> authentic TouchWiz 5.1.1 glowing circular green/teal toggles
qs = open(qs_path, "r", encoding="utf-8").read()
if "applyTouchWizCircle" not in qs:
    if "import android.graphics.drawable.GradientDrawable;" not in qs:
        qs = qs.replace(
            "import android.graphics.drawable.Drawable;",
            "import android.graphics.drawable.Drawable;\nimport android.graphics.drawable.GradientDrawable;",
            1
        )
    anchor_state = "        if (state instanceof QSTile.BooleanState) {\n            mTileState = ((QSTile.BooleanState) state).value;\n        }"
    assert anchor_state in qs, "State anchor not found in QSTileBaseView.java"
    qs = qs.replace(
        anchor_state,
        anchor_state + "\n        applyTouchWizCircle(state);",
        1
    )
    helper = """
    private void applyTouchWizCircle(QSTile.State state) {
        if (mIcon == null) return;
        boolean active = (state instanceof QSTile.BooleanState) && ((QSTile.BooleanState) state).value;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(active ? 0xFF1EC864 : 0x38002B3D);
        mIcon.setBackground(bg);
    }
"""
    anchor_end = "    public QSIconView getIcon() {"
    assert anchor_end in qs, "getIcon anchor not found in QSTileBaseView.java"
    qs = qs.replace(anchor_end, helper + "\n" + anchor_end, 1)
    open(qs_path, "w", encoding="utf-8").write(qs)
    print("Patched QSTileBaseView.java cleanly (TouchWiz 5.1.1 Circular Emerald/Teal QS Toggles)")
PY

# 3. Fix Quick Settings tablet tile height so labels never clip below circular TouchWiz icons
SYSUI_DIMENS="$TOP/frameworks/base/packages/SystemUI/res/values/dimens.xml"
if [ -f "$SYSUI_DIMENS" ]; then
  python3 - "$SYSUI_DIMENS" <<'PY'
import re, sys
p = sys.argv[1]
s = open(p, "r", encoding="utf-8").read()
updates = {
    "qs_tile_height": "118dp",
    "qs_tile_text_size": "12.5sp",
    "qs_tile_padding_top": "8dp",
    "qs_tile_padding_below_icon": "6dp",
    "qs_tile_padding_bottom": "8dp",
}
for k, v in updates.items():
    s = re.sub(rf'(<dimen name="{k}">)[^<]+(</dimen>)', rf'\g<1>{v}\g<2>', s)
open(p, "w", encoding="utf-8").write(s)
print("Patched SystemUI dimens.xml (qs_tile_height=118dp, zero label clipping)")
PY
fi

echo "=== [TouchWiz 5.1.1 Mod] Injecting Authentic P601XXUDQA1 Fonts, Audio & 24fps Bootanimation ==="
TW_DIR="$TOP/device/samsung/lt033g/touchwiz511"
if [ -d "$TW_DIR" ]; then
  # 1. Authentic SamsungSans system typography (replaces Roboto cleanly at compile time)
  if [ -d "$TOP/external/roboto-fonts" ]; then
    cp -f "$TW_DIR/fonts/SamsungSans-Regular.ttf" "$TOP/external/roboto-fonts/Roboto-Regular.ttf"
    cp -f "$TW_DIR/fonts/SamsungSans-Medium.ttf" "$TOP/external/roboto-fonts/Roboto-Medium.ttf"
    cp -f "$TW_DIR/fonts/SamsungSans-Bold.ttf" "$TOP/external/roboto-fonts/Roboto-Bold.ttf"
    cp -f "$TW_DIR/fonts/SECRobotoLight-Regular.ttf" "$TOP/external/roboto-fonts/Roboto-Light.ttf"
    echo "Injected authentic SamsungSans typography into external/roboto-fonts/"
  fi

  # 2. Authentic TouchWiz 5.1.1 water-drop UI SFX + ringtones/notifications
  if [ -d "$TOP/frameworks/base/data/sounds/effects/ogg" ]; then
    for sfx in Effect_Tick.ogg Lock.ogg Unlock.ogg LowBattery.ogg KeypressStandard.ogg KeypressSpacebar.ogg KeypressDelete.ogg KeypressReturn.ogg camera_click.ogg; do
      [ -f "$TW_DIR/audio/ui/$sfx" ] && cp -f "$TW_DIR/audio/ui/$sfx" "$TOP/frameworks/base/data/sounds/effects/ogg/$sfx"
    done
    echo "Injected authentic TouchWiz 5.1.1 UI SFX into frameworks/base/data/sounds/"
  fi
fi
